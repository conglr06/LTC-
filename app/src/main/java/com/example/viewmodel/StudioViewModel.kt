package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.KeymapJsonCodec
import com.example.data.KeymapRepository
import com.example.input.KeyCodeMapper
import com.example.model.AppDestination
import com.example.model.CanvasAspect
import com.example.model.ControlNode
import com.example.model.ControlType
import com.example.model.GameApp
import com.example.model.KeymapScheme
import com.example.model.MacroRecord
import com.example.model.MacroStep
import com.example.model.MacroStepType
import com.example.model.SchemeBackdrop
import com.example.model.SimColorRole
import com.example.model.SimulationEvent
import com.example.model.SwipeDirection
import com.example.model.TouchRipple
import com.example.service.KeyMapRuntimeBus
import com.example.service.ShizukuInputEngine
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

data class KeyCaptureRequest(
    val nodeId: String,
    val field: KeyBindField
)

enum class KeyBindField(val titleVi: String) {
    PRIMARY("Phím chính"),
    SECONDARY("Phím phụ"),
    UP("Lên (Up)"),
    DOWN("Xuống (Down)"),
    LEFT("Trái (Left)"),
    RIGHT("Phải (Right)"),
    MODIFIER("Phím tăng tốc"),
    FIRE("Phím bắn (Fire)"),
    CANCEL("Phím hủy chiêu"),
    GAMEPAD("Nút tay cầm")
}

data class StudioUiState(
    val isLoading: Boolean = true,
    val currentDestination: AppDestination = AppDestination.GAMES,
    val games: List<GameApp> = emptyList(),
    val schemes: List<KeymapScheme> = emptyList(),
    val activeSchemeId: String? = null,
    val draftScheme: KeymapScheme? = null,
    val hasUnsavedChanges: Boolean = false,
    val selectedNodeId: String? = null,
    val showInspector: Boolean = false,
    val showToolbox: Boolean = false,
    val showGuideLegend: Boolean = false,
    val showGrid: Boolean = true,
    val snapToGrid: Boolean = true,
    val darkTheme: Boolean = true,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val keyCaptureRequest: KeyCaptureRequest? = null,
    val activePressedKeys: Set<String> = emptySet(),
    val aimLocked: Boolean = false,
    val aimOffsetX: Float = 0f,
    val aimOffsetY: Float = 0f,
    val tiltPreviewDeg: Float = 0f,
    val simEvents: List<SimulationEvent> = emptyList(),
    val activeRipples: List<TouchRipple> = emptyList(),
    val macros: List<MacroRecord> = emptyList(),
    val runningMacroId: String? = null,
    val isRecordingMacro: Boolean = false,
    val recordedSteps: List<MacroStep> = emptyList(),
    val recordingStartedAtMs: Long = 0L,
    val lastRecordedAtMs: Long = 0L,
    val pendingExportJson: String? = null,
    val showPasteImportDialog: Boolean = false,
    val showJsonPreview: String? = null
) {
    val selectedNode: ControlNode?
        get() = draftScheme?.controls?.find { it.id == selectedNodeId }
}

class StudioViewModel(private val repository: KeymapRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val undoStack = ArrayDeque<List<ControlNode>>()
    private val redoStack = ArrayDeque<List<ControlNode>>()
    private val eventIdGen = AtomicLong(1L)
    private var macroJob: Job? = null
    private var scriptJob: Job? = null

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
        }
        viewModelScope.launch {
            repository.schemes.collect { list ->
                _uiState.update { state ->
                    val currentActive = list.find { it.id == state.activeSchemeId }
                        ?: list.firstOrNull { it.isActive }
                        ?: list.firstOrNull()
                    val shouldReplaceDraft = state.draftScheme == null ||
                        (!state.hasUnsavedChanges && state.draftScheme.id != currentActive?.id) ||
                        list.none { it.id == state.draftScheme.id }
                    val newDraft = if (shouldReplaceDraft) currentActive else state.draftScheme
                    KeyMapRuntimeBus.setActiveScheme(newDraft)
                    state.copy(
                        isLoading = false,
                        schemes = list,
                        activeSchemeId = currentActive?.id,
                        draftScheme = newDraft,
                        hasUnsavedChanges = if (shouldReplaceDraft) false else state.hasUnsavedChanges
                    )
                }
            }
        }
        viewModelScope.launch {
            repository.macros.collect { list ->
                KeyMapRuntimeBus.setMacros(list)
                _uiState.update { it.copy(macros = list) }
            }
        }
        viewModelScope.launch {
            repository.games.collect { list ->
                _uiState.update { it.copy(games = list) }
            }
        }
    }

    fun addGame(packageName: String, displayName: String, createBlankScheme: Boolean = true) {
        viewModelScope.launch {
            val schemeId = if (createBlankScheme) {
                val newScheme = KeymapScheme(
                    id = UUID.randomUUID().toString(),
                    name = displayName,
                    gameGenre = "Tùy chỉnh",
                    description = "Sơ đồ phím riêng cho $displayName — bấm + Thêm nút để tự map từng phím.",
                    backdrop = SchemeBackdrop.GRID_DARK,
                    isActive = true,
                    updatedAt = System.currentTimeMillis(),
                    controls = emptyList()
                )
                repository.saveScheme(newScheme)
                repository.setActiveScheme(newScheme.id)
                newScheme.id
            } else {
                _uiState.value.activeSchemeId
            }
            val game = GameApp(
                packageName = packageName,
                displayName = displayName,
                linkedSchemeId = schemeId,
                lastLaunchedAt = 0L,
                addedAt = System.currentTimeMillis()
            )
            repository.saveGame(game)
            emitMsg("Đã thêm \"$displayName\" vào thư viện")
        }
    }

    fun linkSchemeToGame(packageName: String, schemeId: String) {
        val game = _uiState.value.games.find { it.packageName == packageName } ?: return
        viewModelScope.launch {
            repository.saveGame(game.copy(linkedSchemeId = schemeId))
            emitMsg("Đã gắn sơ đồ cho ${game.displayName}")
        }
    }

    fun markGameLaunched(packageName: String) {
        val game = _uiState.value.games.find { it.packageName == packageName } ?: return
        viewModelScope.launch {
            repository.saveGame(game.copy(lastLaunchedAt = System.currentTimeMillis()))
            val linked = game.linkedSchemeId?.let { id -> repository.getSchemeById(id) }
            if (linked != null) {
                repository.setActiveScheme(linked.id)
                KeyMapRuntimeBus.setActiveScheme(linked)
            }
        }
    }

    fun removeGame(packageName: String) {
        viewModelScope.launch {
            repository.deleteGame(packageName)
            emitMsg("Đã gỡ game khỏi danh sách")
        }
    }

    fun createBlankSchemeForMapping(name: String) {
        val clean = name.trim().ifBlank { "Sơ đồ trống mới" }
        val scheme = KeymapScheme(
            id = UUID.randomUUID().toString(),
            name = clean,
            gameGenre = "Tùy chỉnh",
            description = "Sơ đồ trống — tự thêm từng nút bấm để map phím.",
            backdrop = SchemeBackdrop.GRID_DARK,
            isActive = true,
            updatedAt = System.currentTimeMillis(),
            controls = emptyList()
        )
        viewModelScope.launch {
            repository.saveScheme(scheme)
            repository.setActiveScheme(scheme.id)
            undoStack.clear()
            redoStack.clear()
            KeyMapRuntimeBus.setActiveScheme(scheme)
            _uiState.update {
                it.copy(
                    activeSchemeId = scheme.id,
                    draftScheme = scheme,
                    hasUnsavedChanges = false,
                    currentDestination = AppDestination.EDITOR
                )
            }
            emitMsg("Đã tạo sơ đồ trống \"$clean\"")
        }
    }

    fun navigateTo(dest: AppDestination) {
        _uiState.update { it.copy(currentDestination = dest, showToolbox = false) }
    }

    fun toggleDarkTheme() {
        _uiState.update { it.copy(darkTheme = !it.darkTheme) }
    }

    fun toggleGrid() {
        _uiState.update { it.copy(showGrid = !it.showGrid) }
    }

    fun toggleSnapToGrid() {
        _uiState.update { it.copy(snapToGrid = !it.snapToGrid) }
    }

    fun toggleToolbox(show: Boolean? = null) {
        _uiState.update { it.copy(showToolbox = show ?: !it.showToolbox, showInspector = false) }
    }

    fun toggleInspector(show: Boolean) {
        _uiState.update {
            it.copy(
                showInspector = show && it.selectedNodeId != null,
                showToolbox = false
            )
        }
    }

    fun toggleGuideLegend(show: Boolean? = null) {
        _uiState.update { it.copy(showGuideLegend = show ?: !it.showGuideLegend) }
    }

    fun selectNode(nodeId: String?, openInspector: Boolean = false) {
        _uiState.update {
            it.copy(
                selectedNodeId = nodeId,
                showInspector = openInspector && nodeId != null,
                showToolbox = if (openInspector) false else it.showToolbox
            )
        }
    }

    fun updateOverlayOpacity(opacity: Float) {
        val clamped = opacity.coerceIn(0.05f, 1f)
        _uiState.update { state ->
            val updated = state.draftScheme?.copy(overlayOpacity = clamped)
            state.copy(draftScheme = updated, hasUnsavedChanges = true)
        }
    }

    fun toggleOverlayControls() {
        _uiState.update { state ->
            val current = state.draftScheme ?: return@update state
            state.copy(
                draftScheme = current.copy(showOverlayControls = !current.showOverlayControls),
                hasUnsavedChanges = true
            )
        }
    }

    fun cycleAspectRatio() {
        _uiState.update { state ->
            val current = state.draftScheme ?: return@update state
            val values = CanvasAspect.entries
            val next = values[(values.indexOf(current.aspect) + 1) % values.size]
            state.copy(
                draftScheme = current.copy(aspect = next),
                hasUnsavedChanges = true
            )
        }
        emitMsg("Đã đổi tỷ lệ khung: ${_uiState.value.draftScheme?.aspect?.labelVi ?: ""}")
    }

    fun setBackdrop(backdrop: SchemeBackdrop, customUri: String? = null) {
        _uiState.update { state ->
            val current = state.draftScheme ?: return@update state
            val updated = current.copy(
                backdrop = backdrop,
                customBackdropUri = customUri ?: if (backdrop == SchemeBackdrop.CUSTOM_URI) current.customBackdropUri else null
            )
            state.copy(draftScheme = updated, hasUnsavedChanges = true)
        }
        saveDraftScheme(silent = true)
    }

    fun addControl(type: ControlType) {
        val draft = _uiState.value.draftScheme ?: return
        pushUndo(draft.controls)
        val countSame = draft.controls.count { it.type == type }
        val offset = (countSame % 5) * 4f
        val newNode = ControlNode(
            id = UUID.randomUUID().toString(),
            type = type,
            label = if (countSame == 0) type.shortTitle else "${type.shortTitle} ${countSame + 1}",
            x = (50f + offset).coerceIn(10f, 90f),
            y = (50f + offset).coerceIn(12f, 88f),
            radius = type.defaultRadius,
            primaryKey = when (type) {
                ControlType.TAP -> listOf("E", "R", "F", "C", "V", "1", "2", "3").getOrElse(countSame) { "T" }
                ControlType.MOBA_SKILL -> listOf("Q", "W", "E", "R").getOrElse(countSame) { "U" }
                else -> type.defaultKey
            }
        )
        _uiState.update { state ->
            val current = state.draftScheme ?: return@update state
            state.copy(
                draftScheme = current.copy(controls = current.controls + newNode),
                selectedNodeId = newNode.id,
                showToolbox = false,
                hasUnsavedChanges = true,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
        emitMsg("Đã thêm ${type.titleVi}")
    }

    fun beginDragSnapshot() {
        val draft = _uiState.value.draftScheme ?: return
        pushUndo(draft.controls)
    }

    fun moveNode(nodeId: String, newX: Float, newY: Float) {
        _uiState.update { state ->
            val current = state.draftScheme ?: return@update state
            val snap = state.snapToGrid
            val snappedX = snapCoordinate(newX.coerceIn(3f, 97f), snap)
            val snappedY = snapCoordinate(newY.coerceIn(4f, 96f), snap)
            val updatedControls = current.controls.map { node ->
                if (node.id == nodeId) node.copy(x = snappedX, y = snappedY) else node
            }
            state.copy(
                draftScheme = current.copy(controls = updatedControls),
                hasUnsavedChanges = true,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    private fun snapCoordinate(value: Float, snap: Boolean): Float {
        if (!snap) return value
        val gridStep = 2.5f
        val nearestCenter = if (kotlin.math.abs(value - 50f) < 1.8f) 50f else null
        return nearestCenter ?: (kotlin.math.round(value / gridStep) * gridStep)
    }

    fun updateNode(updatedNode: ControlNode, recordUndo: Boolean = false) {
        _uiState.update { state ->
            val current = state.draftScheme ?: return@update state
            if (recordUndo) pushUndo(current.controls)
            val list = current.controls.map { if (it.id == updatedNode.id) updatedNode else it }
            state.copy(
                draftScheme = current.copy(controls = list),
                hasUnsavedChanges = true,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    fun duplicateNode(nodeId: String) {
        val draft = _uiState.value.draftScheme ?: return
        val original = draft.controls.find { it.id == nodeId } ?: return
        pushUndo(draft.controls)
        val clone = original.copy(
            id = UUID.randomUUID().toString(),
            label = "${original.label} (bản sao)",
            x = (original.x + 6f).coerceIn(5f, 95f),
            y = (original.y + 6f).coerceIn(6f, 94f)
        )
        _uiState.update {
            it.copy(
                draftScheme = draft.copy(controls = draft.controls + clone),
                selectedNodeId = clone.id,
                hasUnsavedChanges = true,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
        emitMsg("Đã nhân bản phím")
    }

    fun deleteNode(nodeId: String) {
        val draft = _uiState.value.draftScheme ?: return
        pushUndo(draft.controls)
        _uiState.update {
            it.copy(
                draftScheme = draft.copy(controls = draft.controls.filterNot { c -> c.id == nodeId }),
                selectedNodeId = null,
                showInspector = false,
                hasUnsavedChanges = true,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
        emitMsg("Đã xóa nút điều khiển")
    }

    fun undo() {
        val draft = _uiState.value.draftScheme ?: return
        val prev = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(draft.controls)
        _uiState.update {
            it.copy(
                draftScheme = draft.copy(controls = prev),
                hasUnsavedChanges = true,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    fun redo() {
        val draft = _uiState.value.draftScheme ?: return
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(draft.controls)
        _uiState.update {
            it.copy(
                draftScheme = draft.copy(controls = next),
                hasUnsavedChanges = true,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    fun saveDraftScheme(silent: Boolean = false) {
        val draft = _uiState.value.draftScheme ?: return
        val stamped = draft.copy(updatedAt = System.currentTimeMillis())
        KeyMapRuntimeBus.setActiveScheme(stamped)
        viewModelScope.launch {
            repository.saveScheme(stamped)
            _uiState.update {
                it.copy(draftScheme = stamped, hasUnsavedChanges = false)
            }
            if (!silent) emitMsg("Đã lưu sơ đồ \"${stamped.name}\"")
        }
    }

    fun activateScheme(schemeId: String) {
        val target = _uiState.value.schemes.find { it.id == schemeId } ?: return
        undoStack.clear()
        redoStack.clear()
        KeyMapRuntimeBus.setActiveScheme(target.copy(isActive = true))
        viewModelScope.launch {
            repository.setActiveScheme(schemeId)
            _uiState.update {
                it.copy(
                    activeSchemeId = schemeId,
                    draftScheme = target.copy(isActive = true),
                    selectedNodeId = null,
                    showInspector = false,
                    hasUnsavedChanges = false,
                    canUndo = false,
                    canRedo = false,
                    aimLocked = false,
                    aimOffsetX = 0f,
                    aimOffsetY = 0f
                )
            }
            emitMsg("Đang dùng: ${target.name}")
        }
    }

    fun createScheme(name: String, genre: String, backdrop: SchemeBackdrop, description: String) {
        val cleanName = name.trim().ifBlank { "Sơ đồ mới" }
        val newScheme = KeymapScheme(
            id = UUID.randomUUID().toString(),
            name = cleanName,
            gameGenre = genre.ifBlank { "Tùy chỉnh" },
            description = description.ifBlank { "Sơ đồ điều khiển tùy chỉnh BlueStacks 5" },
            backdrop = backdrop,
            isActive = true,
            updatedAt = System.currentTimeMillis(),
            controls = listOf(
                ControlNode(
                    id = UUID.randomUUID().toString(),
                    type = ControlType.DPAD,
                    label = "Di chuyển",
                    x = 18f, y = 70f
                ),
                ControlNode(
                    id = UUID.randomUUID().toString(),
                    type = ControlType.TAP,
                    label = "Hành động",
                    x = 84f, y = 72f,
                    primaryKey = "SPACE"
                )
            )
        )
        viewModelScope.launch {
            repository.saveScheme(newScheme)
            repository.setActiveScheme(newScheme.id)
            undoStack.clear()
            redoStack.clear()
            _uiState.update {
                it.copy(
                    activeSchemeId = newScheme.id,
                    draftScheme = newScheme,
                    selectedNodeId = null,
                    hasUnsavedChanges = false,
                    currentDestination = AppDestination.EDITOR
                )
            }
            emitMsg("Đã tạo \"$cleanName\"")
        }
    }

    fun renameScheme(schemeId: String, newName: String) {
        val clean = newName.trim()
        if (clean.isBlank()) return
        val target = _uiState.value.schemes.find { it.id == schemeId } ?: return
        val updated = target.copy(name = clean, updatedAt = System.currentTimeMillis())
        viewModelScope.launch {
            repository.saveScheme(updated)
            if (_uiState.value.draftScheme?.id == schemeId) {
                _uiState.update { it.copy(draftScheme = it.draftScheme?.copy(name = clean)) }
            }
            emitMsg("Đã đổi tên thành \"$clean\"")
        }
    }

    fun duplicateScheme(schemeId: String) {
        val target = _uiState.value.schemes.find { it.id == schemeId } ?: return
        val copy = target.copy(
            id = UUID.randomUUID().toString(),
            name = "${target.name} (bản sao)",
            isActive = false,
            updatedAt = System.currentTimeMillis(),
            controls = target.controls.map { it.copy(id = UUID.randomUUID().toString()) }
        )
        viewModelScope.launch {
            repository.saveScheme(copy)
            emitMsg("Đã nhân bản sơ đồ")
        }
    }

    fun deleteScheme(schemeId: String) {
        val list = _uiState.value.schemes
        if (list.size <= 1) {
            emitMsg("Cần giữ lại ít nhất 1 sơ đồ điều khiển")
            return
        }
        viewModelScope.launch {
            repository.deleteScheme(schemeId)
            val fallback = list.firstOrNull { it.id != schemeId }
            if (fallback != null && _uiState.value.activeSchemeId == schemeId) {
                repository.setActiveScheme(fallback.id)
                _uiState.update { it.copy(activeSchemeId = fallback.id, draftScheme = fallback, hasUnsavedChanges = false) }
            }
            emitMsg("Đã xóa sơ đồ")
        }
    }

    // ---- Key Binding Capture ----

    fun requestKeyCapture(nodeId: String, field: KeyBindField) {
        _uiState.update { it.copy(keyCaptureRequest = KeyCaptureRequest(nodeId, field)) }
    }

    fun cancelKeyCapture() {
        _uiState.update { it.copy(keyCaptureRequest = null) }
    }

    fun applyCapturedKey(keyLabel: String) {
        val req = _uiState.value.keyCaptureRequest ?: return
        val node = _uiState.value.draftScheme?.controls?.find { it.id == req.nodeId } ?: return
        val updated = when (req.field) {
            KeyBindField.PRIMARY -> node.copy(primaryKey = keyLabel)
            KeyBindField.SECONDARY -> node.copy(secondaryKey = keyLabel)
            KeyBindField.UP -> node.copy(keyUp = keyLabel)
            KeyBindField.DOWN -> node.copy(keyDown = keyLabel)
            KeyBindField.LEFT -> node.copy(keyLeft = keyLabel)
            KeyBindField.RIGHT -> node.copy(keyRight = keyLabel)
            KeyBindField.MODIFIER -> node.copy(modifierKey = keyLabel)
            KeyBindField.FIRE -> node.copy(fireKey = keyLabel)
            KeyBindField.CANCEL -> node.copy(cancelKey = keyLabel)
            KeyBindField.GAMEPAD -> node.copy(gamepadButton = keyLabel)
        }
        updateNode(updated, recordUndo = true)
        _uiState.update { it.copy(keyCaptureRequest = null) }
        emitMsg("Đã gán phím [$keyLabel] cho ${node.label}")
    }

    /** Handles real Android KeyEvent from connected Bluetooth/USB keyboard or gamepad. */
    fun handleHardwareKeyDown(keyCode: Int): Boolean {
        val label = KeyCodeMapper.toKeyLabel(keyCode) ?: return false
        val state = _uiState.value
        if (state.keyCaptureRequest != null) {
            applyCapturedKey(label)
            return true
        }
        return false
    }

    fun handleHardwareKeyUp(keyCode: Int): Boolean {
        val label = KeyCodeMapper.toKeyLabel(keyCode) ?: return false
        _uiState.update { it.copy(activePressedKeys = it.activePressedKeys - label) }
        return false
    }

    // ---- Playtest Simulation Engine ----

    fun triggerKeyDown(keyLabel: String, source: String = "Mô phỏng") {
        val scheme = _uiState.value.draftScheme ?: return
        _uiState.update { it.copy(activePressedKeys = it.activePressedKeys + keyLabel) }

        // Check macro trigger keys first
        val matchingMacro = _uiState.value.macros.find {
            it.triggerKey.equals(keyLabel, ignoreCase = true)
        }
        if (matchingMacro != null && _uiState.value.runningMacroId != matchingMacro.id) {
            playMacro(matchingMacro)
        }

        val hits = scheme.controls.filter { node ->
            node.primaryKey.equals(keyLabel, ignoreCase = true) ||
                node.secondaryKey.equals(keyLabel, ignoreCase = true) ||
                node.fireKey.equals(keyLabel, ignoreCase = true) ||
                node.gamepadButton.equals(keyLabel, ignoreCase = true) ||
                (node.type == ControlType.DPAD && keyLabel.uppercase() in listOf(
                    node.keyUp.uppercase(), node.keyDown.uppercase(),
                    node.keyLeft.uppercase(), node.keyRight.uppercase(),
                    node.modifierKey.uppercase()
                )) ||
                (node.type == ControlType.TILT && keyLabel.uppercase() in listOf(
                    node.keyLeft.uppercase(), node.keyRight.uppercase()
                ))
        }

        hits.forEach { triggerControlSimulation(it, keyLabel, source) }
    }

    fun triggerKeyUp(keyLabel: String) {
        _uiState.update {
            it.copy(
                activePressedKeys = it.activePressedKeys - keyLabel,
                tiltPreviewDeg = if (keyLabel in listOf("A", "D", "LEFT", "RIGHT")) 0f else it.tiltPreviewDeg
            )
        }
    }

    fun triggerControlSimulation(node: ControlNode, inputKey: String = node.primaryKey, source: String = "Chạm HUD") {
        when (node.type) {
            ControlType.AIM_PAN_SHOOT -> {
                if (inputKey.equals(node.primaryKey, ignoreCase = true)) {
                    val locked = !_uiState.value.aimLocked
                    _uiState.update { it.copy(aimLocked = locked) }
                    logSimEvent(
                        source, node.label,
                        if (locked) "Khóa tâm FPS (${node.primaryKey})" else "Mở khóa chuột (${node.primaryKey})",
                        node.x, node.y, color = SimColorRole.AMBER
                    )
                } else {
                    logSimEvent(
                        source, node.label,
                        "Bắn (${node.fireKey}) tại ${formatXY(node.x, node.y)}",
                        node.x, node.y, color = SimColorRole.CRIMSON
                    )
                }
            }
            ControlType.REPEATED_TAP -> {
                val count = node.repeatCount.coerceIn(2, 12)
                logSimEvent(
                    source, node.label,
                    "Auto-Tap x$count (${node.tapsPerSec.toInt()}/s)",
                    node.x, node.y, color = SimColorRole.CYAN
                )
            }
            ControlType.SWIPE -> {
                val (ex, ey) = when (node.swipeDirection) {
                    SwipeDirection.UP -> node.x to (node.y - node.swipeDistance).coerceIn(3f, 97f)
                    SwipeDirection.DOWN -> node.x to (node.y + node.swipeDistance).coerceIn(3f, 97f)
                    SwipeDirection.LEFT -> (node.x - node.swipeDistance).coerceIn(3f, 97f) to node.y
                    SwipeDirection.RIGHT -> (node.x + node.swipeDistance).coerceIn(3f, 97f) to node.y
                }
                logSimEvent(
                    source, node.label,
                    "Vuốt ${node.swipeDirection.labelVi} (${node.swipeDistance.toInt()}%)",
                    node.x, node.y, ex, ey, SimColorRole.EMERALD
                )
            }
            ControlType.MOBA_SKILL -> {
                val ex = (node.x + 12f).coerceIn(4f, 96f)
                val ey = (node.y - 14f).coerceIn(4f, 96f)
                logSimEvent(
                    source, node.label,
                    "Skill [${node.mobaCastMode.labelVi}] • Hủy: ${node.cancelKey}",
                    node.x, node.y, ex, ey, SimColorRole.EMERALD
                )
            }
            ControlType.TILT -> {
                val deg = when {
                    inputKey.equals(node.keyLeft, ignoreCase = true) -> -node.tiltAngle
                    inputKey.equals(node.keyRight, ignoreCase = true) -> node.tiltAngle
                    else -> 0f
                }
                _uiState.update { it.copy(tiltPreviewDeg = deg) }
                logSimEvent(
                    source, node.label,
                    "Nghiêng cảm biến ${deg.toInt()}°",
                    node.x, node.y, color = SimColorRole.AMBER
                )
            }
            ControlType.SCRIPT -> {
                runScriptCommands(node, source)
            }
            ControlType.ZOOM -> {
                val label = if (inputKey == node.secondaryKey) "Thu nhỏ" else "Phóng to"
                logSimEvent(source, node.label, "$label biên độ ${node.zoomAmplitude.toInt()}%", node.x, node.y, color = SimColorRole.EMERALD)
            }
            ControlType.ROTATE -> {
                logSimEvent(source, node.label, "Xoay góc 2 ngón (R=${(node.radius * 100).toInt()}%)", node.x, node.y, color = SimColorRole.EMERALD)
            }
            ControlType.DPAD, ControlType.MOBA_DPAD -> {
                logSimEvent(source, node.label, "Vector di chuyển [$inputKey]", node.x, node.y, color = SimColorRole.CYAN)
            }
            else -> {
                logSimEvent(source, node.label, "Chạm [$inputKey] ${formatXY(node.x, node.y)}", node.x, node.y, color = SimColorRole.CYAN)
            }
        }
    }

    fun panAimPreview(dxPercent: Float, dyPercent: Float) {
        val aimNode = _uiState.value.draftScheme?.controls?.find { it.type == ControlType.AIM_PAN_SHOOT }
        val sx = aimNode?.sensitivityX ?: 1f
        val sy = aimNode?.sensitivityY ?: 1f
        _uiState.update {
            it.copy(
                aimOffsetX = (it.aimOffsetX + dxPercent * sx).coerceIn(-38f, 38f),
                aimOffsetY = (it.aimOffsetY + dyPercent * sy).coerceIn(-32f, 32f)
            )
        }
    }

    fun resetAimPreview() {
        _uiState.update { it.copy(aimOffsetX = 0f, aimOffsetY = 0f, aimLocked = false) }
    }

    fun clearSimEvents() {
        _uiState.update { it.copy(simEvents = emptyList(), activeRipples = emptyList()) }
    }

    private fun runScriptCommands(node: ControlNode, source: String) {
        scriptJob?.cancel()
        scriptJob = viewModelScope.launch {
            val lines = node.scriptBody.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
            logSimEvent(source, node.label, "Bắt đầu Script (${lines.size} lệnh)", node.x, node.y, color = SimColorRole.VIOLET)
            for (line in lines) {
                val parts = line.split(Regex("\\s+"))
                when (parts[0].lowercase()) {
                    "tap" -> {
                        val tx = parts.getOrNull(1)?.toFloatOrNull()?.coerceIn(2f, 98f) ?: node.x
                        val ty = parts.getOrNull(2)?.toFloatOrNull()?.coerceIn(2f, 98f) ?: node.y
                        logSimEvent("Script", node.label, "tap ${tx.toInt()} ${ty.toInt()}", tx, ty, color = SimColorRole.VIOLET)
                    }
                    "wait" -> {
                        val ms = parts.getOrNull(1)?.toLongOrNull()?.coerceIn(10L, 2500L) ?: 100L
                        logSimEvent("Script", node.label, "wait ${ms}ms", node.x, node.y, color = SimColorRole.AMBER)
                        delay(ms)
                    }
                    "swipe" -> {
                        val x1 = parts.getOrNull(1)?.toFloatOrNull()?.coerceIn(2f, 98f) ?: 30f
                        val y1 = parts.getOrNull(2)?.toFloatOrNull()?.coerceIn(2f, 98f) ?: 50f
                        val x2 = parts.getOrNull(3)?.toFloatOrNull()?.coerceIn(2f, 98f) ?: 70f
                        val y2 = parts.getOrNull(4)?.toFloatOrNull()?.coerceIn(2f, 98f) ?: 50f
                        logSimEvent("Script", node.label, "swipe (${x1.toInt()},${y1.toInt()})→(${x2.toInt()},${y2.toInt()})", x1, y1, x2, y2, SimColorRole.EMERALD)
                    }
                    else -> {
                        logSimEvent("Script", node.label, line, node.x, node.y, color = SimColorRole.VIOLET)
                    }
                }
            }
        }
    }

    private fun logSimEvent(
        source: String,
        label: String,
        detail: String,
        x: Float,
        y: Float,
        endX: Float? = null,
        endY: Float? = null,
        color: SimColorRole = SimColorRole.CYAN
    ) {
        val id = eventIdGen.getAndIncrement()
        val now = System.currentTimeMillis()
        val ev = SimulationEvent(id, now, source, label, detail, x, y, endX, endY, color)
        val ripple = TouchRipple(id, x, y, endX, endY, label, color, now)
        _uiState.update { state ->
            state.copy(
                simEvents = (listOf(ev) + state.simEvents).take(40),
                activeRipples = (state.activeRipples + ripple).takeLast(12)
            )
        }
        viewModelScope.launch {
            delay(850L)
            _uiState.update { state ->
                state.copy(activeRipples = state.activeRipples.filterNot { it.id == id })
            }
        }
    }

    // ---- Macro Recorder & Player ----

    fun toggleMacroRecording() {
        val recording = _uiState.value.isRecordingMacro
        if (!recording) {
            val now = System.currentTimeMillis()
            _uiState.update {
                it.copy(
                    isRecordingMacro = true,
                    recordedSteps = emptyList(),
                    recordingStartedAtMs = now,
                    lastRecordedAtMs = now
                )
            }
            emitMsg("Đang ghi thao tác cảm ứng trên khung...")
        } else {
            _uiState.update { it.copy(isRecordingMacro = false) }
            emitMsg("Đã dừng ghi (${_uiState.value.recordedSteps.size} bước)")
        }
    }

    fun recordTouchStep(x: Float, y: Float, endX: Float? = null, endY: Float? = null) {
        val state = _uiState.value
        if (!state.isRecordingMacro) return
        val now = System.currentTimeMillis()
        val gap = (now - state.lastRecordedAtMs).coerceIn(20L, 4000L)
        val isSwipe = endX != null && endY != null &&
            (kotlin.math.abs(endX - x) > 4f || kotlin.math.abs(endY - y) > 4f)
        val step = if (isSwipe) {
            MacroStep(
                id = UUID.randomUUID().toString(),
                type = MacroStepType.SWIPE,
                x = x, y = y,
                endX = endX, endY = endY,
                delayMs = gap,
                durationMs = 180L
            )
        } else {
            MacroStep(
                id = UUID.randomUUID().toString(),
                type = MacroStepType.TAP,
                x = x, y = y,
                delayMs = gap,
                durationMs = 60L
            )
        }
        _uiState.update {
            it.copy(
                recordedSteps = it.recordedSteps + step,
                lastRecordedAtMs = now
            )
        }
    }

    fun saveRecordedMacro(name: String, triggerKey: String) {
        val steps = _uiState.value.recordedSteps
        if (steps.isEmpty()) {
            emitMsg("Chưa có bước nào để lưu")
            return
        }
        val macro = MacroRecord(
            id = UUID.randomUUID().toString(),
            name = name.trim().ifBlank { "Macro mới" },
            triggerKey = triggerKey.ifBlank { "F7" },
            repeatCount = 1,
            speedMultiplier = 1.0f,
            intervalMs = 200L,
            steps = steps,
            createdAt = System.currentTimeMillis()
        )
        viewModelScope.launch {
            repository.saveMacro(macro)
            _uiState.update { it.copy(recordedSteps = emptyList(), isRecordingMacro = false) }
            emitMsg("Đã lưu Macro \"${macro.name}\"")
        }
    }

    fun clearRecordedSteps() {
        _uiState.update { it.copy(recordedSteps = emptyList()) }
    }

    fun saveMacro(macro: MacroRecord) {
        viewModelScope.launch {
            repository.saveMacro(macro)
            emitMsg("Đã cập nhật Macro \"${macro.name}\"")
        }
    }

    fun deleteMacro(id: String) {
        if (_uiState.value.runningMacroId == id) stopMacro()
        viewModelScope.launch {
            repository.deleteMacro(id)
            emitMsg("Đã xóa Macro")
        }
    }

    fun playMacro(macro: MacroRecord) {
        macroJob?.cancel()
        if (macro.steps.isEmpty()) {
            emitMsg("Macro này chưa có bước thao tác")
            return
        }
        if (ShizukuInputEngine.isReady()) {
            val dm = android.content.res.Resources.getSystem().displayMetrics
            ShizukuInputEngine.runMacroOnScreen(macro, dm.widthPixels.toFloat(), dm.heightPixels.toFloat())
            emitMsg("Đang chạy Macro \"${macro.name}\" qua Shizuku")
        }
        _uiState.update { it.copy(runningMacroId = macro.id) }
        macroJob = viewModelScope.launch {
            var loop = 0
            val maxLoops = if (macro.infiniteLoop) Int.MAX_VALUE else macro.repeatCount.coerceAtLeast(1)
            while (loop < maxLoops) {
                loop++
                logSimEvent("Macro", macro.name, "Vòng $loop • ${macro.speedMultiplier}x", 50f, 50f, color = SimColorRole.VIOLET)
                for (step in macro.steps) {
                    val waitMs = (step.delayMs / macro.speedMultiplier.coerceAtLeast(0.25f)).toLong().coerceAtLeast(25L)
                    delay(waitMs)
                    when (step.type) {
                        MacroStepType.TAP -> logSimEvent("Macro", macro.name, "TAP ${formatXY(step.x, step.y)}", step.x, step.y, color = SimColorRole.VIOLET)
                        MacroStepType.SWIPE -> logSimEvent("Macro", macro.name, "SWIPE ${formatXY(step.x, step.y)}→${formatXY(step.endX, step.endY)}", step.x, step.y, step.endX, step.endY, SimColorRole.EMERALD)
                        MacroStepType.WAIT -> logSimEvent("Macro", macro.name, "WAIT ${step.delayMs}ms", 50f, 50f, color = SimColorRole.AMBER)
                        MacroStepType.KEY -> logSimEvent("Macro", macro.name, "KEY [${step.keyLabel}]", step.x, step.y, color = SimColorRole.CYAN)
                    }
                }
                if (loop < maxLoops) {
                    delay((macro.intervalMs / macro.speedMultiplier).toLong().coerceAtLeast(30L))
                }
            }
            _uiState.update { it.copy(runningMacroId = null) }
        }
    }

    fun stopMacro() {
        macroJob?.cancel()
        macroJob = null
        ShizukuInputEngine.stopMacro()
        _uiState.update { it.copy(runningMacroId = null) }
        emitMsg("Đã dừng Macro")
    }

    // ---- Export / Import JSON ----

    fun prepareExportJson(scheme: KeymapScheme) {
        val json = KeymapJsonCodec.exportSchemeToPrettyJson(scheme)
        _uiState.update { it.copy(pendingExportJson = json) }
    }

    fun consumePendingExportJson() {
        _uiState.update { it.copy(pendingExportJson = null) }
    }

    fun showJsonPreview(scheme: KeymapScheme) {
        _uiState.update { it.copy(showJsonPreview = KeymapJsonCodec.exportSchemeToPrettyJson(scheme)) }
    }

    fun dismissJsonPreview() {
        _uiState.update { it.copy(showJsonPreview = null) }
    }

    fun setPasteImportDialogVisible(visible: Boolean) {
        _uiState.update { it.copy(showPasteImportDialog = visible) }
    }

    fun importSchemeJson(rawJson: String) {
        val result = KeymapJsonCodec.importSchemeFromJson(rawJson)
        result.onSuccess { scheme ->
            viewModelScope.launch {
                repository.saveScheme(scheme)
                repository.setActiveScheme(scheme.id)
                _uiState.update {
                    it.copy(
                        showPasteImportDialog = false,
                        activeSchemeId = scheme.id,
                        draftScheme = scheme.copy(isActive = true),
                        hasUnsavedChanges = false,
                        currentDestination = AppDestination.EDITOR
                    )
                }
                emitMsg("Đã nhập sơ đồ \"${scheme.name}\" (${scheme.controls.size} phím)")
            }
        }.onFailure { err ->
            emitMsg("Lỗi nhập JSON: ${err.message ?: "Định dạng không hợp lệ"}")
        }
    }

    fun notifyMessage(text: String) = emitMsg(text)

    private fun pushUndo(snapshot: List<ControlNode>) {
        undoStack.addLast(snapshot)
        if (undoStack.size > 40) undoStack.removeFirst()
        redoStack.clear()
    }

    private fun emitMsg(msg: String) {
        _messages.tryEmit(msg)
    }

    private fun formatXY(x: Float, y: Float): String = "(${x.toInt()}%, ${y.toInt()}%)"

    override fun onCleared() {
        super.onCleared()
        macroJob?.cancel()
        scriptJob?.cancel()
    }

    class Factory(private val repository: KeymapRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return StudioViewModel(repository) as T
        }
    }
}
