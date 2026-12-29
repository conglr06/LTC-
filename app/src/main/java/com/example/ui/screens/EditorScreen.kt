package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ControlNode
import com.example.model.ControlType
import com.example.model.KeymapScheme
import com.example.ui.components.ControlNodeOverlay
import com.example.ui.components.ControlToolboxContent
import com.example.ui.components.GameCanvasBackdrop
import com.example.ui.components.KeycapPill
import com.example.ui.components.NodeInspectorContent
import com.example.ui.components.accentColor
import com.example.ui.components.iconVector
import com.example.ui.theme.TacticalAmber
import com.example.viewmodel.KeyBindField
import com.example.viewmodel.StudioUiState
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    state: StudioUiState,
    onSelectNode: (String?, Boolean) -> Unit,
    onAddControl: (ControlType) -> Unit,
    onDragStart: () -> Unit,
    onMoveNode: (String, Float, Float) -> Unit,
    onUpdateNode: (ControlNode) -> Unit,
    onDuplicateNode: (String) -> Unit,
    onDeleteNode: (String) -> Unit,
    onRequestKeyBind: (String, KeyBindField) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSave: () -> Unit,
    onToggleGrid: () -> Unit,
    onToggleSnap: () -> Unit,
    onToggleOverlayControls: () -> Unit,
    onUpdateOpacity: (Float) -> Unit,
    onCycleAspect: () -> Unit,
    onPickBackgroundImage: () -> Unit,
    onToggleToolbox: (Boolean?) -> Unit,
    onToggleInspector: (Boolean) -> Unit,
    onToggleGuideLegend: (Boolean?) -> Unit,
    onToggleDarkTheme: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = state.draftScheme
    if (scheme == null) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Đang tải sơ đồ điều khiển…", style = MaterialTheme.typography.bodyMedium)
        }
        return
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 840.dp
        if (isWide) {
            // Authentic BlueStacks 5 Desktop Studio Side-by-Side Layout
            Row(modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    EditorTopToolbar(
                        scheme = scheme,
                        hasUnsaved = state.hasUnsavedChanges,
                        canUndo = state.canUndo,
                        canRedo = state.canRedo,
                        darkTheme = state.darkTheme,
                        onUndo = onUndo,
                        onRedo = onRedo,
                        onSave = onSave,
                        onCycleAspect = onCycleAspect,
                        onToggleDarkTheme = onToggleDarkTheme
                    )
                    EditorCanvasArea(
                        scheme = scheme,
                        state = state,
                        onSelectNode = onSelectNode,
                        onDragStart = onDragStart,
                        onMoveNode = onMoveNode,
                        modifier = Modifier.weight(1f).fillMaxWidth().padding(12.dp)
                    )
                    EditorQuickActionBar(
                        state = state,
                        scheme = scheme,
                        onToggleToolbox = { onToggleToolbox(true) },
                        onOpenInspector = { onToggleInspector(true) },
                        onToggleGrid = onToggleGrid,
                        onToggleSnap = onToggleSnap,
                        onPickImage = onPickBackgroundImage,
                        onToggleOverlay = onToggleOverlayControls,
                        onToggleLegend = { onToggleGuideLegend(true) },
                        onUpdateOpacity = onUpdateOpacity
                    )
                }

                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                DockedRightPanel(
                    state = state,
                    scheme = scheme,
                    onAddControl = onAddControl,
                    onUpdateNode = onUpdateNode,
                    onRequestKeyBind = onRequestKeyBind,
                    onDuplicateNode = onDuplicateNode,
                    onDeleteNode = onDeleteNode,
                    onSelectNode = onSelectNode,
                    modifier = Modifier.width(340.dp).fillMaxHeight()
                )
            }
        } else {
            // Compact Phone Layout: full-bleed canvas + bottom toolbar + modal sheets
            Column(modifier = Modifier.fillMaxSize()) {
                EditorTopToolbar(
                    scheme = scheme,
                    hasUnsaved = state.hasUnsavedChanges,
                    canUndo = state.canUndo,
                    canRedo = state.canRedo,
                    darkTheme = state.darkTheme,
                    onUndo = onUndo,
                    onRedo = onRedo,
                    onSave = onSave,
                    onCycleAspect = onCycleAspect,
                    onToggleDarkTheme = onToggleDarkTheme
                )
                EditorCanvasArea(
                    scheme = scheme,
                    state = state,
                    onSelectNode = onSelectNode,
                    onDragStart = onDragStart,
                    onMoveNode = onMoveNode,
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)
                )
                EditorSelectedStrip(
                    node = state.selectedNode,
                    onOpenSettings = { onToggleInspector(true) },
                    onQuickBind = { node -> onRequestKeyBind(node.id, KeyBindField.PRIMARY) }
                )
                EditorQuickActionBar(
                    state = state,
                    scheme = scheme,
                    onToggleToolbox = { onToggleToolbox(true) },
                    onOpenInspector = { onToggleInspector(true) },
                    onToggleGrid = onToggleGrid,
                    onToggleSnap = onToggleSnap,
                    onPickImage = onPickBackgroundImage,
                    onToggleOverlay = onToggleOverlayControls,
                    onToggleLegend = { onToggleGuideLegend(true) },
                    onUpdateOpacity = onUpdateOpacity
                )
            }

            if (state.showToolbox) {
                ModalBottomSheet(
                    onDismissRequest = { onToggleToolbox(false) },
                    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    ControlToolboxContent(onAddControl = onAddControl)
                }
            }

            val selectedNode = state.selectedNode
            if (state.showInspector && selectedNode != null) {
                ModalBottomSheet(
                    onDismissRequest = { onToggleInspector(false) },
                    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    NodeInspectorContent(
                        node = selectedNode,
                        onUpdate = onUpdateNode,
                        onRequestKeyBind = { field -> onRequestKeyBind(selectedNode.id, field) },
                        onDuplicate = { onDuplicateNode(selectedNode.id) },
                        onDelete = { onDeleteNode(selectedNode.id) }
                    )
                }
            }

            if (state.showGuideLegend) {
                ModalBottomSheet(
                    onDismissRequest = { onToggleGuideLegend(false) },
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    GameGuidanceLegendContent(
                        controls = scheme.controls,
                        onSelectNode = { id ->
                            onToggleGuideLegend(false)
                            onSelectNode(id, true)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorTopToolbar(
    scheme: KeymapScheme,
    hasUnsaved: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    darkTheme: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSave: () -> Unit,
    onCycleAspect: () -> Unit,
    onToggleDarkTheme: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = scheme.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (hasUnsaved) {
                        Spacer(Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(TacticalAmber)
                        )
                    }
                }
                Text(
                    text = "${scheme.gameGenre} • ${scheme.controls.size} phím • ${scheme.aspect.labelVi}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }

            IconButton(onClick = onUndo, enabled = canUndo, modifier = Modifier.testTag("editor_undo_btn")) {
                Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "Hoàn tác", modifier = Modifier.size(20.dp))
            }
            IconButton(onClick = onRedo, enabled = canRedo, modifier = Modifier.testTag("editor_redo_btn")) {
                Icon(Icons.AutoMirrored.Outlined.Redo, contentDescription = "Làm lại", modifier = Modifier.size(20.dp))
            }
            IconButton(onClick = onCycleAspect, modifier = Modifier.testTag("editor_aspect_btn")) {
                Icon(Icons.Outlined.AspectRatio, contentDescription = "Đổi tỷ lệ khung hình", modifier = Modifier.size(20.dp))
            }
            IconButton(onClick = onToggleDarkTheme, modifier = Modifier.testTag("editor_theme_btn")) {
                Icon(
                    if (darkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                    contentDescription = "Đổi giao diện Sáng/Tối",
                    modifier = Modifier.size(19.dp)
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (hasUnsaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onSave)
                    .testTag("editor_save_btn")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Outlined.Save,
                        contentDescription = "Lưu sơ đồ",
                        tint = if (hasUnsaved) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (hasUnsaved) "Lưu" else "Đã lưu",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (hasUnsaved) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorCanvasArea(
    scheme: KeymapScheme,
    state: StudioUiState,
    onSelectNode: (String?, Boolean) -> Unit,
    onDragStart: () -> Unit,
    onMoveNode: (String, Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    val selectedNode = state.selectedNode
    val snapX = selectedNode != null && abs(selectedNode.x - 50f) < 0.2f
    val snapY = selectedNode != null && abs(selectedNode.y - 50f) < 0.2f

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(scheme.aspect.ratio.coerceIn(0.6f, 2.3f))
                .clip(RoundedCornerShape(16.dp))
                .border(1.5.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                .onSizeChanged { canvasSize = it }
                .pointerInput(Unit) {
                    detectTapGestures { onSelectNode(null, false) }
                }
                .testTag("editor_game_canvas")
        ) {
            GameCanvasBackdrop(
                backdrop = scheme.backdrop,
                customUri = scheme.customBackdropUri,
                showGrid = state.showGrid,
                snapActiveX = snapX,
                snapActiveY = snapY,
                modifier = Modifier.fillMaxSize()
            )

            if (scheme.controls.isEmpty()) {
                Column(
                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Chưa có nút điều khiển nào",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Nhấn + Thêm để đặt Tap Spot, D-Pad, Aim FPS hoặc Skill Pad.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else if (canvasSize.width > 0 && canvasSize.height > 0) {
                val cw = canvasSize.width.toFloat()
                val ch = canvasSize.height.toFloat()
                scheme.controls.forEach { node ->
                    val visible = scheme.showOverlayControls || node.id == state.selectedNodeId
                    if (visible) {
                        ControlNodeOverlay(
                            node = node,
                            containerWidthPx = cw,
                            containerHeightPx = ch,
                            opacity = if (node.showOnOverlay) scheme.overlayOpacity else 0.25f,
                            isSelected = node.id == state.selectedNodeId,
                            isActivePressed = false,
                            editable = true,
                            onSelect = { onSelectNode(node.id, false) },
                            onOpenSettings = { onSelectNode(node.id, true) },
                            onDragStart = onDragStart,
                            onDragMove = { dx, dy ->
                                onMoveNode(node.id, node.x + dx, node.y + dy)
                            },
                            onTapPlaytest = {}
                        )
                    }
                }
            }

            // Corner HUD tip badge
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.85f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "Kéo để dời • Nhấn đúp mở cài đặt",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun EditorSelectedStrip(
    node: ControlNode?,
    onOpenSettings: () -> Unit,
    onQuickBind: (ControlNode) -> Unit
) {
    AnimatedVisibility(visible = node != null) {
        if (node == null) return@AnimatedVisibility
        val accent = node.type.accentColor()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(node.type.iconVector(), contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(node.label, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "X:${String.format("%.1f", node.x)}% Y:${String.format("%.1f", node.y)}% • ${node.type.shortTitle}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            KeycapPill(node.primaryKey, accent, modifier = Modifier.clickable { onQuickBind(node) })
            Spacer(Modifier.width(6.dp))
            IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("strip_open_inspector")) {
                Icon(Icons.Outlined.Settings, contentDescription = "Mở cài đặt nâng cao", tint = TacticalAmber)
            }
        }
    }
}

@Composable
private fun EditorQuickActionBar(
    state: StudioUiState,
    scheme: KeymapScheme,
    onToggleToolbox: () -> Unit,
    onOpenInspector: () -> Unit,
    onToggleGrid: () -> Unit,
    onToggleSnap: () -> Unit,
    onPickImage: () -> Unit,
    onToggleOverlay: () -> Unit,
    onToggleLegend: () -> Unit,
    onUpdateOpacity: (Float) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                QuickToolChip(
                    label = "Thêm phím",
                    icon = Icons.Outlined.Add,
                    highlighted = true,
                    onClick = onToggleToolbox,
                    tag = "editor_add_control_btn"
                )
                QuickToolChip(
                    label = "Tinh chỉnh",
                    icon = Icons.Outlined.Tune,
                    highlighted = state.selectedNode != null,
                    enabled = state.selectedNode != null,
                    onClick = onOpenInspector,
                    tag = "editor_inspector_btn"
                )
                QuickToolChip(
                    label = "Ảnh game",
                    icon = Icons.Outlined.Image,
                    highlighted = scheme.customBackdropUri != null,
                    onClick = onPickImage,
                    tag = "editor_pick_image_btn"
                )
                QuickToolChip(
                    label = "Lưới",
                    icon = Icons.Outlined.GridOn,
                    highlighted = state.showGrid,
                    onClick = onToggleGrid,
                    tag = "editor_grid_btn"
                )
                QuickToolChip(
                    label = "Bắt dính",
                    icon = Icons.Outlined.CenterFocusStrong,
                    highlighted = state.snapToGrid,
                    onClick = onToggleSnap,
                    tag = "editor_snap_btn"
                )
                QuickToolChip(
                    label = "Bảng phím",
                    icon = Icons.Outlined.HelpOutline,
                    highlighted = false,
                    onClick = onToggleLegend,
                    tag = "editor_legend_btn"
                )
            }

            // BlueStacks 5 Overlay Opacity Slider row
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onToggleOverlay, modifier = Modifier.testTag("editor_eye_toggle")) {
                    Icon(
                        if (scheme.showOverlayControls) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                        contentDescription = "Ẩn/Hiện lớp phủ phím",
                        tint = if (scheme.showOverlayControls) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    "Độ mờ",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(
                    value = scheme.overlayOpacity,
                    onValueChange = onUpdateOpacity,
                    valueRange = 0.1f..1f,
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                )
                Text(
                    "${(scheme.overlayOpacity * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun QuickToolChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    highlighted: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
    tag: String
) {
    val bg = when {
        !enabled -> MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.5f)
        highlighted -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val fg = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
        highlighted -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(
                1.dp,
                if (highlighted && enabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                RoundedCornerShape(10.dp)
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = fg, fontSize = 12.sp)
    }
}

@Composable
private fun DockedRightPanel(
    state: StudioUiState,
    scheme: KeymapScheme,
    onAddControl: (ControlType) -> Unit,
    onUpdateNode: (ControlNode) -> Unit,
    onRequestKeyBind: (String, KeyBindField) -> Unit,
    onDuplicateNode: (String) -> Unit,
    onDeleteNode: (String) -> Unit,
    onSelectNode: (String?, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var tab by remember(state.selectedNodeId) {
        mutableIntStateOf(if (state.selectedNode != null) 1 else 0)
    }
    Column(modifier = modifier.background(MaterialTheme.colorScheme.surface)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("Công cụ", "Thuộc tính", "Bảng phím").forEachIndexed { idx, title ->
                FilterChip(
                    selected = tab == idx,
                    onClick = { tab = idx },
                    label = { Text(title, fontSize = 11.sp) }
                )
            }
        }
        when (tab) {
            0 -> ControlToolboxContent(onAddControl = onAddControl, modifier = Modifier.weight(1f))
            1 -> {
                val selected = state.selectedNode
                if (selected != null) {
                    NodeInspectorContent(
                        node = selected,
                        onUpdate = onUpdateNode,
                        onRequestKeyBind = { field -> onRequestKeyBind(selected.id, field) },
                        onDuplicate = { onDuplicateNode(selected.id) },
                        onDelete = { onDeleteNode(selected.id) },
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Box(Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(
                            "Chạm một nút trên khung để chỉnh cài đặt nâng cao.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            else -> GameGuidanceLegendContent(
                controls = scheme.controls,
                onSelectNode = { onSelectNode(it, true); tab = 1 },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun GameGuidanceLegendContent(
    controls: List<ControlNode>,
    onSelectNode: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Hướng dẫn phím (Game Guidance)", style = MaterialTheme.typography.titleLarge)
        Text(
            "Danh sách toàn bộ phím đang gán trong sơ đồ hiện tại.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(4.dp))
        controls.forEach { node ->
            val accent = node.type.accentColor()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable { onSelectNode(node.id) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(node.type.iconVector(), contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(node.label, style = MaterialTheme.typography.titleSmall)
                    Text(node.type.titleVi, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                KeycapPill(node.primaryKey, accent)
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}
