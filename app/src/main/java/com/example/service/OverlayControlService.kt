package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.hardware.input.InputManager
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.example.MainActivity
import com.example.data.KeymapDatabase
import com.example.data.KeymapRepository
import com.example.model.ControlNode
import com.example.model.ControlType
import com.example.model.KeymapScheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.abs

/**
 * Panda Mouse Pro-style floating overlay service.
 * - Sleek collapsible bubble -> minimal [+ | Sửa | ⚙ | ✕] bar.
 * - OTG-gated custom mouse cursor toggled automatically on connect and via F1 in-game.
 * - Real Shizuku multi-touch injection & getevent hardware reader with live key-bind capture.
 */
class OverlayControlService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var windowManager: WindowManager
    private lateinit var repository: KeymapRepository
    private var inputManager: InputManager? = null

    private var nodesLayer: FrameLayout? = null
    private var staticCanvas: StaticNodesCanvasView? = null
    private var cursorView: MouseCursorView? = null
    private var toolbarView: View? = null
    private var toolbarParams: WindowManager.LayoutParams? = null
    private var popupPanel: View? = null

    private var mapper: FreeFireKeyMapperController? = null
    private var keyReader: ShizukuKeyMouseReader? = null

    private var schemeCollectJob: Job? = null
    private var statusCollectJob: Job? = null
    private var fallbackReaderJob: Job? = null

    private var currentScheme: KeymapScheme? = null
    private var editMode = false
    private var toolbarExpanded = false
    private var activeGameName: String = "Game"
    private var selectedNodeId: String? = null

    private var liveShizukuReady = false
    private var liveReaderActive = false
    private var liveAimLocked = false
    private var liveOtgMouseConnected = false

    private val colObsidian = Color.parseColor("#DD0B0F14")
    private val colSurface = Color.parseColor("#EC111720")
    private val colCard = Color.parseColor("#FF19222E")
    private val colOutline = Color.parseColor("#FF2A384A")
    private val colCyan = Color.parseColor("#FF00D4FF")
    private val colAmber = Color.parseColor("#FFFF8A3D")
    private val colEmerald = Color.parseColor("#FF4ADE80")
    private val colCrimson = Color.parseColor("#FFFF5263")
    private val colText = Color.parseColor("#FFEEF4FC")

    private val deviceListener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) = refreshOtgMouseState()
        override fun onInputDeviceRemoved(deviceId: Int) = refreshOtgMouseState()
        override fun onInputDeviceChanged(deviceId: Int) = refreshOtgMouseState()
    }

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        repository = KeymapRepository(KeymapDatabase.getInstance(applicationContext).keymapDao())
        inputManager = getSystemService(Context.INPUT_SERVICE) as? InputManager
        inputManager?.registerInputDeviceListener(deviceListener, null)

        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        KeyMapRuntimeBus.setCursorSpeed(prefs.getFloat(KEY_CURSOR_SPEED, 1.65f))
        KeyMapRuntimeBus.setAimSensX(prefs.getFloat(KEY_AIM_SENS_X, 1.35f))
        KeyMapRuntimeBus.setAimSensY(prefs.getFloat(KEY_AIM_SENS_Y, 1.20f))
        KeyMapRuntimeBus.setMouseAccel(prefs.getInt(KEY_MOUSE_ACCEL, 6))
        KeyMapRuntimeBus.setAdsSensMultiplier(prefs.getFloat(KEY_ADS_MULT, 0.65f))
        KeyMapRuntimeBus.setTouchPassThroughEnabled(prefs.getBoolean(KEY_TOUCH_PASSTHROUGH, true))

        createNotificationChannel()
        ShizukuInputEngine.init()
        liveOtgMouseConnected = PermissionUtils.hasConnectedOtgMouse(this)
        KeyMapRuntimeBus.setOtgMouseConnected(liveOtgMouseConnected)

        val controller = FreeFireKeyMapperController(
            getScreenSize = { screenSizePx() },
            isOtgMouseConnected = { liveOtgMouseConnected },
            onCursorStateChanged = { x, y, locked, hasOtg ->
                cursorView?.updateCursor(x, y, locked, hasOtg)
            },
            onModeToast = { msg ->
                scope.launch {
                    Toast.makeText(this@OverlayControlService, msg, Toast.LENGTH_SHORT).show()
                }
            }
        )
        mapper = controller

        val keyDispatch: (String, Boolean) -> Unit = { key, isDown ->
            if (controller.onKeyBindCapture != null || !editMode) {
                controller.handleKey(key, isDown)
            }
        }
        val mouseDeltaDispatch: (Int, Int) -> Unit = { dx, dy ->
            if (!liveOtgMouseConnected) {
                liveOtgMouseConnected = true
                KeyMapRuntimeBus.setOtgMouseConnected(true)
            }
            if (!editMode) controller.handleMouseDelta(dx, dy)
        }
        val wheelDispatch: (Int) -> Unit = { delta ->
            if (!editMode) controller.handleMouseWheel(delta)
        }

        keyReader = ShizukuKeyMouseReader(
            onKey = keyDispatch,
            onMouseDelta = mouseDeltaDispatch,
            onMouseWheel = wheelDispatch
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Vui lòng cấp quyền hiển thị trên ứng dụng khác", Toast.LENGTH_SHORT).show()
            stopSelf()
            return START_NOT_STICKY
        }

        runCatching { startForeground(NOTIFICATION_ID, buildNotification()) }
        KeyMapRuntimeBus.setOverlayRunning(true)
        ShizukuInputEngine.refreshState()
        refreshOtgMouseState()

        val schemeId = intent?.getStringExtra(EXTRA_SCHEME_ID)
        activeGameName = intent?.getStringExtra(EXTRA_GAME_NAME) ?: "Game"
        editMode = intent?.getBooleanExtra(EXTRA_EDIT_MODE, false) ?: false
        toolbarExpanded = editMode
        if (editMode) mapper?.releaseAll()

        scope.launch {
            val loaded = if (schemeId != null) {
                repository.getSchemeById(schemeId)
            } else {
                KeyMapRuntimeBus.activeScheme.value
                    ?: repository.schemes.first().firstOrNull { it.isActive }
                    ?: repository.schemes.first().firstOrNull()
            }
            currentScheme = loaded
            mapper?.setScheme(loaded)
            if (loaded != null) KeyMapRuntimeBus.setActiveScheme(loaded)
            attachOrRefreshOverlays()
            mapper?.resetCursorToCenter()
            startPrivilegedInputEngine()
        }

        schemeCollectJob?.cancel()
        schemeCollectJob = scope.launch {
            KeyMapRuntimeBus.activeScheme.collect { busScheme ->
                if (busScheme != null && busScheme.id == currentScheme?.id && !editMode) {
                    currentScheme = busScheme
                    mapper?.setScheme(busScheme)
                    renderNodes()
                }
            }
        }

        statusCollectJob?.cancel()
        statusCollectJob = scope.launch {
            combine(
                KeyMapRuntimeBus.shizukuGranted,
                KeyMapRuntimeBus.readerActive,
                KeyMapRuntimeBus.aimLocked
            ) { s, r, l -> Triple(s, r, l) }.collect { (s, r, l) ->
                if (liveShizukuReady != s || liveReaderActive != r || liveAimLocked != l) {
                    liveShizukuReady = s
                    liveReaderActive = r
                    liveAimLocked = l
                    renderToolbarContent()
                }
            }
        }

        return START_STICKY
    }

    /** Primary: Official Shizuku UserService direct binary /dev/input reader. Backup: getevent -l. */
    private fun startPrivilegedInputEngine() {
        val controller = mapper ?: return
        val bound = ShizukuUserServiceClient.bind(
            context = this,
            onKey = { key, isDown ->
                if (controller.onKeyBindCapture != null || !editMode) {
                    controller.handleKey(key, isDown)
                }
            },
            onMouseDelta = { dx, dy ->
                if (!liveOtgMouseConnected) {
                    liveOtgMouseConnected = true
                    KeyMapRuntimeBus.setOtgMouseConnected(true)
                }
                if (!editMode) controller.handleMouseDelta(dx, dy)
            },
            onMouseWheel = { delta ->
                if (!editMode) controller.handleMouseWheel(delta)
            }
        )
        fallbackReaderJob?.cancel()
        fallbackReaderJob = scope.launch {
            if (bound) delay(2500L)
            if (!ShizukuUserServiceClient.isBound()) {
                keyReader?.start()
            }
        }
    }

    private fun refreshOtgMouseState() {
        val connected = PermissionUtils.hasConnectedOtgMouse(this)
        liveOtgMouseConnected = connected
        KeyMapRuntimeBus.setOtgMouseConnected(connected)
        mapper?.refreshCursorVisibility()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        renderNodes()
        mapper?.resetCursorToCenter()
        toolbarView?.let { tv ->
            toolbarParams?.let { lp ->
                val (_, h) = screenSizePx()
                lp.y = lp.y.coerceIn(0, (h - dp(80)).coerceAtLeast(0))
                runCatching { windowManager.updateViewLayout(tv, lp) }
            }
        }
    }

    private fun overlayWindowType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

    private fun attachOrRefreshOverlays() {
        ensureNodesLayer()
        ensureCursorLayer()
        ensureToolbar()
        renderNodes()
        renderToolbarContent()
    }

    private fun ensureCursorLayer() {
        if (cursorView != null) return
        val view = MouseCursorView(this)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            // Keep strictly under Android 12+ max obscuring opacity (0.8f) so touches pass straight through
            alpha = 0.78f
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        if (runCatching { windowManager.addView(view, params) }.isSuccess) {
            cursorView = view
        }
    }

    private fun ensureNodesLayer() {
        if (nodesLayer != null) {
            updateNodesLayerTouchability()
            return
        }
        val frame = FrameLayout(this).apply {
            isClickable = false
            isFocusable = false
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayWindowType(),
            nodesWindowFlags(),
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            alpha = nodesWindowAlpha()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        if (runCatching { windowManager.addView(frame, params) }.isSuccess) {
            nodesLayer = frame
        }
    }

    private fun nodesWindowFlags(): Int {
        val base = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        return if (editMode) base else base or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
    }

    private fun nodesWindowAlpha(): Float {
        if (editMode) return 0.96f
        return if (KeyMapRuntimeBus.touchPassThroughEnabled.value) 0.78f else 0.92f
    }

    private fun updateNodesLayerTouchability() {
        val frame = nodesLayer ?: return
        frame.isClickable = editMode
        val lp = frame.layoutParams as WindowManager.LayoutParams
        lp.flags = nodesWindowFlags()
        lp.alpha = nodesWindowAlpha()
        runCatching { windowManager.updateViewLayout(frame, lp) }
    }

    private fun renderNodes() {
        val frame = nodesLayer ?: return
        val scheme = currentScheme
        if (scheme == null || (!scheme.showOverlayControls && !editMode)) {
            frame.removeAllViews()
            staticCanvas = null
            frame.setBackgroundColor(Color.TRANSPARENT)
            return
        }

        // Play Mode: draw hundreds/thousands of nodes smoothly in a single Canvas View
        if (!editMode) {
            frame.setBackgroundColor(Color.TRANSPARENT)
            var canvasView = staticCanvas
            if (canvasView == null || canvasView.parent !== frame) {
                frame.removeAllViews()
                canvasView = StaticNodesCanvasView(this)
                frame.addView(
                    canvasView,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                )
                staticCanvas = canvasView
            }
            canvasView.setScheme(scheme)
            return
        }

        // Edit Mode: interactive draggable node badges
        staticCanvas = null
        frame.removeAllViews()

        val (screenW, screenH) = screenSizePx()
        val shortSide = minOf(screenW, screenH).toFloat()
        frame.setBackgroundColor(Color.parseColor("#44070B10"))

        scheme.controls.forEach { node ->
            if (!node.showOnOverlay && !editMode) return@forEach
            val nodePx = (shortSide * (node.radius * 2f)).toInt().coerceIn(dp(44), dp(148))
            val accent = PandaOverlayPanels.accentForType(node.type)
            val isSelected = editMode && node.id == selectedNodeId

            val badge = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                alpha = if (editMode) 0.96f else scheme.overlayOpacity.coerceIn(0.1f, 1f)
                background = GradientDrawable().apply {
                    shape = if (node.type == ControlType.SWIPE || node.type == ControlType.TILT) {
                        GradientDrawable.RECTANGLE
                    } else {
                        GradientDrawable.OVAL
                    }
                    if (node.type == ControlType.SWIPE || node.type == ControlType.TILT) {
                        cornerRadius = dp(12).toFloat()
                    }
                    setColor(if (isSelected) Color.parseColor("#CC0A3A4A") else colObsidian)
                    setStroke(dp(if (isSelected) 3 else 2), if (isSelected) Color.WHITE else accent)
                }
            }

            val keyText = when (node.type) {
                ControlType.DPAD -> "${node.keyUp}\n${node.keyLeft} · ${node.keyRight}\n${node.keyDown}"
                ControlType.AIM_PAN_SHOOT -> {
                    val extras = listOf(node.fireKey, node.secondaryKey).filter { it.isNotBlank() }.joinToString("·")
                    "⌖ ${node.primaryKey}\n$extras"
                }
                ControlType.FREE_LOOK -> "◉\n${node.primaryKey}"
                ControlType.TAP -> if (node.secondaryKey.isNotBlank()) "${node.primaryKey}\n/${node.secondaryKey}" else node.primaryKey.ifBlank { "?" }
                else -> node.primaryKey.ifBlank { "?" }
            }

            badge.addView(TextView(this).apply {
                text = keyText
                setTextColor(Color.WHITE)
                typeface = Typeface.MONOSPACE
                setTypeface(typeface, Typeface.BOLD)
                gravity = Gravity.CENTER
                setTextSize(
                    TypedValue.COMPLEX_UNIT_SP,
                    when (node.type) {
                        ControlType.DPAD -> 9f
                        ControlType.AIM_PAN_SHOOT -> 9.5f
                        else -> if (keyText.length > 4) 9.5f else 11.5f
                    }
                )
            })

            val lp = FrameLayout.LayoutParams(nodePx, nodePx).apply {
                leftMargin = (screenW * (node.x / 100f) - nodePx / 2f).toInt()
                    .coerceIn(0, (screenW - nodePx).coerceAtLeast(0))
                topMargin = (screenH * (node.y / 100f) - nodePx / 2f).toInt()
                    .coerceIn(0, (screenH - nodePx).coerceAtLeast(0))
            }

            if (editMode) {
                var downRawX = 0f
                var downRawY = 0f
                var startLeft = 0
                var startTop = 0
                var moved = false
                badge.setOnTouchListener { v, ev ->
                    val currentLp = v.layoutParams as FrameLayout.LayoutParams
                    when (ev.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            downRawX = ev.rawX
                            downRawY = ev.rawY
                            startLeft = currentLp.leftMargin
                            startTop = currentLp.topMargin
                            moved = false
                            selectedNodeId = node.id
                            true
                        }
                        MotionEvent.ACTION_MOVE -> {
                            val dx = ev.rawX - downRawX
                            val dy = ev.rawY - downRawY
                            if (abs(dx) > 6 || abs(dy) > 6) moved = true
                            currentLp.leftMargin = (startLeft + dx.toInt()).coerceIn(0, (screenW - nodePx).coerceAtLeast(0))
                            currentLp.topMargin = (startTop + dy.toInt()).coerceIn(0, (screenH - nodePx).coerceAtLeast(0))
                            v.layoutParams = currentLp
                            true
                        }
                        MotionEvent.ACTION_UP -> {
                            val nx = ((currentLp.leftMargin + nodePx / 2f) / screenW.coerceAtLeast(1)) * 100f
                            val ny = ((currentLp.topMargin + nodePx / 2f) / screenH.coerceAtLeast(1)) * 100f
                            val movedNode = node.copy(x = nx.coerceIn(3f, 97f), y = ny.coerceIn(4f, 96f))
                            updateNodeInScheme(movedNode)
                            if (!moved) {
                                openKeyBindEditor(movedNode, listenSecondary = false)
                            } else {
                                renderNodes()
                            }
                            true
                        }
                        else -> false
                    }
                }
            }

            frame.addView(badge, lp)
        }
    }

    private fun ensureToolbar() {
        if (toolbarView != null) return
        val container = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(12)
            y = dp(18)
        }
        if (runCatching { windowManager.addView(container, params) }.isSuccess) {
            toolbarView = container
            toolbarParams = params
        }
    }

    /** Sleek Panda Mouse Pro-style floating bubble -> compact [+ | Sửa | ⚙ | ✕] top bar. */
    private fun renderToolbarContent() {
        val container = toolbarView as? LinearLayout ?: return
        container.removeAllViews()

        val ringColor = when {
            editMode -> colAmber
            liveShizukuReady && liveReaderActive -> colEmerald
            liveShizukuReady -> colCyan
            else -> colCrimson
        }

        val pill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(5), dp(5), dp(5), dp(5))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(24).toFloat()
                setColor(colSurface)
                setStroke(dp(1.5f), ringColor)
            }
        }

        // Floating circular bubble handle (drag anywhere, tap to expand/collapse)
        val bubble = TextView(this).apply {
            text = when {
                editMode -> "✎"
                liveAimLocked -> "⌖"
                else -> "⌘"
            }
            setTextColor(Color.parseColor("#FF05131B"))
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(ringColor)
            }
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
        }
        attachDragAndClick(bubble) {
            toolbarExpanded = !toolbarExpanded
            if (!toolbarExpanded) dismissPopup()
            renderToolbarContent()
        }
        pill.addView(bubble)

        if (toolbarExpanded) {
            pill.addView(toolbarAction("+", colCyan) {
                if (!editMode) {
                    editMode = true
                    mapper?.releaseAll()
                    updateNodesLayerTouchability()
                    renderNodes()
                    renderToolbarContent()
                }
                showPopup(
                    PandaOverlayPanels.buildAddPalettePanel(
                        ctx = this,
                        currentCount = currentScheme?.controls?.size ?: 0,
                        onPick = { addNewNode(it) },
                        onDismiss = { dismissPopup() }
                    )
                )
            })
            pill.addView(toolbarAction(if (editMode) "⊙ Xuyên" else "✎ Sửa", if (editMode) colEmerald else colAmber) {
                editMode = !editMode
                selectedNodeId = null
                dismissPopup()
                mapper?.releaseAll()
                updateNodesLayerTouchability()
                if (!editMode) {
                    persistCurrentScheme(silent = true)
                    mapper?.setScheme(currentScheme)
                    Toast.makeText(this, "Đã bật chạm xuyên lớp phủ", Toast.LENGTH_SHORT).show()
                }
                renderNodes()
                renderToolbarContent()
            })
            pill.addView(toolbarAction("⚙", colText) {
                openSettingsPanel()
            })
            pill.addView(toolbarAction("App", colCyan) {
                runCatching {
                    startActivity(Intent(this, MainActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    })
                }
            })
            pill.addView(toolbarAction("✕", colCrimson) {
                persistCurrentScheme(silent = true)
                stopSelf()
            })
        }

        container.addView(pill)
    }

    private fun openKeyBindEditor(node: ControlNode, listenSecondary: Boolean) {
        mapper?.onKeyBindCapture = { capturedKey ->
            scope.launch {
                val updated = if (listenSecondary) node.copy(secondaryKey = capturedKey)
                else node.copy(primaryKey = capturedKey)
                updateNodeInScheme(updated)
                persistCurrentScheme(silent = true)
                renderNodes()
                openKeyBindEditor(updated, listenSecondary)
            }
        }
        showPopup(
            PandaOverlayPanels.buildKeyBindEditorPanel(
                ctx = this,
                initialNode = node,
                listenPrimary = !listenSecondary,
                listenSecondary = listenSecondary,
                onSelectCaptureSlot = { sec -> openKeyBindEditor(node, sec) },
                onNodeChanged = { updated ->
                    updateNodeInScheme(updated)
                    renderNodes()
                },
                onDuplicate = { src ->
                    val s = currentScheme ?: return@buildKeyBindEditorPanel
                    val copy = src.copy(
                        id = UUID.randomUUID().toString(),
                        x = (src.x + 5f).coerceIn(5f, 95f),
                        y = (src.y + 5f).coerceIn(6f, 94f)
                    )
                    currentScheme = s.copy(controls = s.controls + copy)
                    selectedNodeId = copy.id
                    mapper?.setScheme(currentScheme)
                    persistCurrentScheme(silent = true)
                    renderNodes()
                },
                onDelete = { toDelete ->
                    val s = currentScheme ?: return@buildKeyBindEditorPanel
                    currentScheme = s.copy(controls = s.controls.filterNot { it.id == toDelete.id })
                    selectedNodeId = null
                    mapper?.setScheme(currentScheme)
                    persistCurrentScheme(silent = true)
                    renderNodes()
                },
                onDismiss = {
                    persistCurrentScheme(silent = true)
                    dismissPopup()
                }
            )
        )
    }

    private fun openSettingsPanel() {
        val diag = ShizukuUserServiceClient.getDiagnostics()
        val combinedErr = buildString {
            val baseErr = KeyMapRuntimeBus.engineError.value
            if (!baseErr.isNullOrBlank()) append(baseErr)
            if (!diag.isNullOrBlank()) {
                if (isNotEmpty()) append(" | ")
                append(diag)
            }
        }.ifBlank { null }
        showPopup(
            PandaOverlayPanels.buildSettingsPanel(
                ctx = this,
                scheme = currentScheme,
                shizukuReady = liveShizukuReady,
                readerActive = liveReaderActive,
                otgMouseConnected = liveOtgMouseConnected,
                eventCount = KeyMapRuntimeBus.readerEventCount.value,
                engineError = combinedErr,
                onSchemeChanged = { updated ->
                    currentScheme = updated
                    mapper?.setScheme(updated)
                    KeyMapRuntimeBus.setActiveScheme(updated)
                    renderNodes()
                },
                onToggleMapping = {
                    val nowEnabled = !KeyMapRuntimeBus.mappingEnabled.value
                    if (!nowEnabled) mapper?.releaseAll()
                    KeyMapRuntimeBus.setMappingEnabled(nowEnabled)
                    openSettingsPanel()
                },
                onToggleTouchPassThrough = {
                    val next = !KeyMapRuntimeBus.touchPassThroughEnabled.value
                    KeyMapRuntimeBus.setTouchPassThroughEnabled(next)
                    getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                        .edit().putBoolean(KEY_TOUCH_PASSTHROUGH, next).apply()
                    updateNodesLayerTouchability()
                    scope.launch(Dispatchers.IO) {
                        val applied = ShizukuUserServiceClient.setTouchPassThrough(next, packageName)
                        scope.launch(Dispatchers.Main.immediate) {
                            val msg = if (next) {
                                if (applied) "Shizuku: Đã bật chạm xuyên lớp phủ"
                                else "Đã hạ độ mờ ≤78% để chạm xuyên (hãy bật Shizuku)"
                            } else {
                                "Đã tắt chạm xuyên lớp phủ"
                            }
                            Toast.makeText(this@OverlayControlService, msg, Toast.LENGTH_SHORT).show()
                            openSettingsPanel()
                        }
                    }
                },
                onAimSensXChanged = { v ->
                    KeyMapRuntimeBus.setAimSensX(v)
                    getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                        .edit().putFloat(KEY_AIM_SENS_X, v).apply()
                },
                onAimSensYChanged = { v ->
                    KeyMapRuntimeBus.setAimSensY(v)
                    getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                        .edit().putFloat(KEY_AIM_SENS_Y, v).apply()
                },
                onMouseAccelChanged = { v ->
                    KeyMapRuntimeBus.setMouseAccel(v)
                    getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                        .edit().putInt(KEY_MOUSE_ACCEL, v).apply()
                },
                onAdsMultChanged = { v ->
                    KeyMapRuntimeBus.setAdsSensMultiplier(v)
                    getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                        .edit().putFloat(KEY_ADS_MULT, v).apply()
                },
                onCursorSpeedChanged = { speed ->
                    KeyMapRuntimeBus.setCursorSpeed(speed)
                    getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                        .edit().putFloat(KEY_CURSOR_SPEED, speed).apply()
                },
                onApplySensitivityPreset = { x, y, accel, ads ->
                    KeyMapRuntimeBus.setAimSensX(x)
                    KeyMapRuntimeBus.setAimSensY(y)
                    KeyMapRuntimeBus.setMouseAccel(accel)
                    KeyMapRuntimeBus.setAdsSensMultiplier(ads)
                    getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                        .putFloat(KEY_AIM_SENS_X, x)
                        .putFloat(KEY_AIM_SENS_Y, y)
                        .putInt(KEY_MOUSE_ACCEL, accel)
                        .putFloat(KEY_ADS_MULT, ads)
                        .apply()
                    Toast.makeText(this, "Đã áp dụng mức nhạy mới", Toast.LENGTH_SHORT).show()
                    openSettingsPanel()
                },
                onClearAllNodes = {
                    val s = currentScheme ?: return@buildSettingsPanel
                    mapper?.releaseAll()
                    selectedNodeId = null
                    val cleared = s.copy(controls = emptyList(), updatedAt = System.currentTimeMillis())
                    currentScheme = cleared
                    mapper?.setScheme(cleared)
                    KeyMapRuntimeBus.setActiveScheme(cleared)
                    persistCurrentScheme(silent = true)
                    renderNodes()
                    Toast.makeText(this, "Đã xóa hết nút (0)", Toast.LENGTH_SHORT).show()
                    openSettingsPanel()
                },
                onDismiss = {
                    persistCurrentScheme(silent = true)
                    dismissPopup()
                }
            )
        )
    }

    private fun showPopup(view: View) {
        dismissPopup()
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.CENTER }
        if (runCatching { windowManager.addView(view, params) }.isSuccess) {
            popupPanel = view
        }
    }

    private fun dismissPopup() {
        mapper?.onKeyBindCapture = null
        popupPanel?.let { runCatching { windowManager.removeView(it) } }
        popupPanel = null
    }

    private fun addNewNode(type: ControlType) {
        val scheme = currentScheme ?: return
        val total = scheme.controls.size
        val count = scheme.controls.count { it.type == type }
        val col = total % 8
        val row = (total / 8) % 6
        val layer = ((total / 48) % 4) * 1.6f
        val newX = (14f + col * 10.2f + layer).coerceIn(6f, 94f)
        val newY = (18f + row * 12.5f + layer).coerceIn(8f, 92f)
        val newNode = ControlNode(
            id = UUID.randomUUID().toString(),
            type = type,
            label = if (count == 0) type.shortTitle else "${type.shortTitle} ${count + 1}",
            x = newX,
            y = newY,
            radius = type.defaultRadius,
            sensitivityX = 1.0f,
            sensitivityY = 1.0f,
            primaryKey = when (type) {
                ControlType.TAP -> listOf("E", "R", "F", "C", "V", "1", "2", "3").getOrElse(count) { "T" }
                ControlType.MOBA_SKILL -> listOf("Q", "W", "E", "R").getOrElse(count) { "U" }
                else -> type.defaultKey
            },
            modifierKey = if (type == ControlType.DPAD) "" else "SHIFT",
            cancelKey = if (type == ControlType.AIM_PAN_SHOOT) "" else "SPACE"
        )
        currentScheme = scheme.copy(controls = scheme.controls + newNode)
        selectedNodeId = newNode.id
        mapper?.setScheme(currentScheme)
        KeyMapRuntimeBus.setActiveScheme(currentScheme)
        renderNodes()
        persistCurrentScheme(silent = true)
    }

    private fun updateNodeInScheme(updated: ControlNode) {
        val scheme = currentScheme ?: return
        currentScheme = scheme.copy(
            controls = scheme.controls.map { if (it.id == updated.id) updated else it },
            updatedAt = System.currentTimeMillis()
        )
        mapper?.setScheme(currentScheme)
        KeyMapRuntimeBus.setActiveScheme(currentScheme)
    }

    private fun persistCurrentScheme(silent: Boolean) {
        val scheme = currentScheme ?: return
        val stamped = scheme.copy(updatedAt = System.currentTimeMillis())
        currentScheme = stamped
        mapper?.setScheme(stamped)
        KeyMapRuntimeBus.setActiveScheme(stamped)
        scope.launch {
            repository.saveScheme(stamped)
            if (!silent) {
                Toast.makeText(this@OverlayControlService, "Đã lưu \"${stamped.name}\"", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun toolbarAction(label: String, color: Int, onClick: () -> Unit): TextView =
        TextView(this).apply {
            text = label
            setTextColor(color)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(10), dp(7), dp(10), dp(7))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(14).toFloat()
                setColor(colCard)
                setStroke(dp(1), colOutline)
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginStart = dp(5) }
            setOnClickListener { onClick() }
        }

    private fun attachDragAndClick(handle: View, onClick: () -> Unit) {
        var downX = 0f; var downY = 0f
        var startX = 0; var startY = 0
        var moved = false
        handle.setOnTouchListener { _, ev ->
            val lp = toolbarParams ?: return@setOnTouchListener false
            val tv = toolbarView ?: return@setOnTouchListener false
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.rawX; downY = ev.rawY
                    startX = lp.x; startY = lp.y; moved = false; true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = ev.rawX - downX; val dy = ev.rawY - downY
                    if (abs(dx) > 8 || abs(dy) > 8) moved = true
                    lp.x = (startX + dx.toInt()).coerceAtLeast(0)
                    lp.y = (startY + dy.toInt()).coerceAtLeast(0)
                    runCatching { windowManager.updateViewLayout(tv, lp) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) onClick()
                    true
                }
                else -> false
            }
        }
    }

    private fun screenSizePx(): Pair<Int, Int> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val b = windowManager.currentWindowMetrics.bounds
            b.width() to b.height()
        } else {
            val m = DisplayMetrics()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getRealMetrics(m)
            m.widthPixels to m.heightPixels
        }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()

    private fun dp(value: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics).toInt()

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Thanh nổi KeyMap Studio",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Hiển thị khi thanh ánh xạ phím đang hoạt động trên game."
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this, 1,
            Intent(this, OverlayControlService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE
        )
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return builder
            .setContentTitle("KeyMap Studio đang chạy")
            .setContentText("Lớp phủ phím cho: $activeGameName")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentIntent(openIntent)
            .addAction(Notification.Action.Builder(null, "Dừng", stopIntent).build())
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        super.onDestroy()
        fallbackReaderJob?.cancel()
        inputManager?.unregisterInputDeviceListener(deviceListener)
        ShizukuUserServiceClient.unbind()
        keyReader?.stop(); keyReader = null
        mapper?.releaseAll(); mapper = null
        dismissPopup()
        cursorView?.let { runCatching { windowManager.removeView(it) } }
        nodesLayer?.let { runCatching { windowManager.removeView(it) } }
        toolbarView?.let { runCatching { windowManager.removeView(it) } }
        cursorView = null; nodesLayer = null; toolbarView = null
        KeyMapRuntimeBus.setOverlayRunning(false)
        scope.cancel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "com.example.ACTION_START_OVERLAY"
        const val ACTION_STOP = "com.example.ACTION_STOP_OVERLAY"
        const val EXTRA_SCHEME_ID = "extra_scheme_id"
        const val EXTRA_GAME_PACKAGE = "extra_game_package"
        const val EXTRA_GAME_NAME = "extra_game_name"
        const val EXTRA_EDIT_MODE = "extra_edit_mode"
        private const val CHANNEL_ID = "keymap_overlay_channel"
        private const val NOTIFICATION_ID = 5021
        private const val PREFS_NAME = "keymap_prefs"
        private const val KEY_CURSOR_SPEED = "cursor_speed"
        private const val KEY_AIM_SENS_X = "aim_sens_x"
        private const val KEY_AIM_SENS_Y = "aim_sens_y"
        private const val KEY_MOUSE_ACCEL = "mouse_accel"
        private const val KEY_ADS_MULT = "ads_mult"
        private const val KEY_TOUCH_PASSTHROUGH = "touch_passthrough"
    }
}
