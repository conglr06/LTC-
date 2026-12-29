package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ControlNode
import com.example.model.ControlType
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TacticalAmber
import kotlin.math.roundToInt

@Composable
fun ControlNodeOverlay(
    node: ControlNode,
    containerWidthPx: Float,
    containerHeightPx: Float,
    opacity: Float,
    isSelected: Boolean,
    isActivePressed: Boolean,
    editable: Boolean,
    onSelect: () -> Unit,
    onOpenSettings: () -> Unit,
    onDragStart: () -> Unit,
    onDragMove: (Float, Float) -> Unit,
    onTapPlaytest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = if (isActivePressed) Color.White else node.type.accentColor()
    val density = LocalDensity.current
    val baseSizePx = (minOf(containerWidthPx, containerHeightPx) * (node.radius * 2f)).coerceIn(
        with(density) { 48.dp.toPx() },
        with(density) { 150.dp.toPx() }
    )
    val nodeSizeDp = with(density) { baseSizePx.toDp() }
    val centerX = containerWidthPx * (node.x / 100f)
    val centerY = containerHeightPx * (node.y / 100f)

    Box(
        modifier = modifier
            .offset {
                IntOffset(
                    x = (centerX - baseSizePx / 2f).roundToInt(),
                    y = (centerY - baseSizePx / 2f).roundToInt()
                )
            }
            .size(nodeSizeDp)
            .alpha(if (isSelected || isActivePressed) 1f else opacity)
            .testTag("control_node_${node.id}")
            .then(
                if (editable) {
                    Modifier
                        .pointerInput(node.id) {
                            detectTapGestures(
                                onTap = { onSelect() },
                                onDoubleTap = { onOpenSettings() }
                            )
                        }
                        .pointerInput(node.id, containerWidthPx, containerHeightPx) {
                            detectDragGestures(
                                onDragStart = {
                                    onSelect()
                                    onDragStart()
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val dxPercent = (dragAmount.x / containerWidthPx.coerceAtLeast(1f)) * 100f
                                    val dyPercent = (dragAmount.y / containerHeightPx.coerceAtLeast(1f)) * 100f
                                    onDragMove(dxPercent, dyPercent)
                                }
                            )
                        }
                } else {
                    Modifier.pointerInput(node.id) {
                        detectTapGestures(
                            onTap = { onTapPlaytest() }
                        )
                    }
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        when (node.type) {
            ControlType.DPAD, ControlType.MOBA_DPAD -> DPadNodeVisual(node, accent, isSelected, isActivePressed)
            ControlType.AIM_PAN_SHOOT -> AimNodeVisual(node, accent, isSelected, isActivePressed)
            ControlType.MOBA_SKILL -> MobaSkillNodeVisual(node, accent, isSelected, isActivePressed)
            ControlType.SWIPE -> SwipeNodeVisual(node, accent, isSelected)
            ControlType.ZOOM -> ZoomNodeVisual(node, accent, isSelected)
            ControlType.ROTATE -> RotateNodeVisual(node, accent, isSelected)
            ControlType.TILT -> TiltNodeVisual(node, accent, isSelected)
            ControlType.REPEATED_TAP -> RepeatedTapNodeVisual(node, accent, isSelected, isActivePressed)
            else -> StandardKeyNodeVisual(node, accent, isSelected, isActivePressed)
        }

        // Gear badge for Advanced Settings in Edit Mode when selected
        if (editable && isSelected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 14.dp, y = (-14).dp)
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onOpenSettings)
                    .testTag("node_settings_${node.id}"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(TacticalAmber)
                        .border(1.5.dp, ObsidianBg, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = "Cài đặt nâng cao ${node.label}",
                        tint = ObsidianBg,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DPadNodeVisual(
    node: ControlNode,
    accent: Color,
    isSelected: Boolean,
    isPressed: Boolean
) {
    val bgColor = if (isPressed) accent.copy(alpha = 0.28f) else ObsidianBg.copy(alpha = 0.70f)
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            val c = Offset(size.width / 2f, size.height / 2f)
            drawCircle(color = bgColor, radius = r * 0.94f, center = c)
            drawCircle(
                color = if (isSelected) Color.White else accent,
                radius = r * 0.94f,
                center = c,
                style = Stroke(width = if (isSelected) 3.5f else 2.5f)
            )
            drawCircle(
                color = accent.copy(alpha = 0.45f),
                radius = r * 0.34f,
                center = c,
                style = Stroke(width = 2f)
            )
            if (node.type == ControlType.MOBA_DPAD) {
                drawCircle(
                    color = accent.copy(alpha = 0.6f),
                    radius = r * 0.65f,
                    center = c,
                    style = Stroke(
                        width = 1.5f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    )
                )
            }
        }
        if (node.type == ControlType.DPAD) {
            Text(node.keyUp, style = keyBadgeStyle(accent), modifier = Modifier.align(Alignment.TopCenter).padding(top = 6.dp))
            Text(node.keyDown, style = keyBadgeStyle(accent), modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp))
            Text(node.keyLeft, style = keyBadgeStyle(accent), modifier = Modifier.align(Alignment.CenterStart).padding(start = 8.dp))
            Text(node.keyRight, style = keyBadgeStyle(accent), modifier = Modifier.align(Alignment.CenterEnd).padding(end = 8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(accent.copy(alpha = 0.2f))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            ) {
                Text(node.modifierKey.take(3), fontSize = 8.sp, fontFamily = JetBrainsMonoFontFamily, color = accent, fontWeight = FontWeight.Bold)
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                KeycapPill(node.primaryKey, accent)
                Spacer(Modifier.height(2.dp))
                Text("MOBA", fontSize = 8.sp, fontFamily = JetBrainsMonoFontFamily, color = accent.copy(alpha = 0.9f), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun AimNodeVisual(
    node: ControlNode,
    accent: Color,
    isSelected: Boolean,
    isPressed: Boolean
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val r = size.minDimension * 0.44f
            drawCircle(
                color = if (isPressed) accent.copy(alpha = 0.25f) else ObsidianBg.copy(alpha = 0.55f),
                radius = r,
                center = c
            )
            drawCircle(
                color = if (isSelected) Color.White else accent,
                radius = r,
                center = c,
                style = Stroke(width = if (isSelected) 3f else 2f)
            )
            // Crosshair ticks
            drawLine(accent, Offset(c.x - r * 1.15f, c.y), Offset(c.x - r * 0.45f, c.y), strokeWidth = 2.5f)
            drawLine(accent, Offset(c.x + r * 0.45f, c.y), Offset(c.x + r * 1.15f, c.y), strokeWidth = 2.5f)
            drawLine(accent, Offset(c.x, c.y - r * 1.15f), Offset(c.x, c.y - r * 0.45f), strokeWidth = 2.5f)
            drawLine(accent, Offset(c.x, c.y + r * 0.45f), Offset(c.x, c.y + r * 1.15f), strokeWidth = 2.5f)
            drawCircle(accent, radius = 3.5f, center = c)
        }
        Column(
            modifier = Modifier.align(Alignment.BottomCenter).offset(y = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                KeycapPill(node.primaryKey, accent)
                if (node.fireKey.isNotBlank()) {
                    Spacer(Modifier.width(3.dp))
                    KeycapPill(node.fireKey, TacticalAmber)
                }
            }
            if (node.secondaryKey.isNotBlank() || node.cancelKey.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (node.secondaryKey.isNotBlank()) {
                        KeycapPill(node.secondaryKey, Color.White)
                    }
                    if (node.secondaryKey.isNotBlank() && node.cancelKey.isNotBlank()) {
                        Spacer(Modifier.width(3.dp))
                    }
                    if (node.cancelKey.isNotBlank()) {
                        KeycapPill(node.cancelKey, accent.copy(alpha = 0.9f))
                    }
                }
            }
        }
    }
}

@Composable
private fun MobaSkillNodeVisual(
    node: ControlNode,
    accent: Color,
    isSelected: Boolean,
    isPressed: Boolean
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val r = size.minDimension * 0.46f
            drawCircle(
                color = if (isPressed) accent.copy(alpha = 0.3f) else ObsidianBg.copy(alpha = 0.72f),
                radius = r,
                center = c
            )
            drawCircle(
                color = if (isSelected) Color.White else accent,
                radius = r,
                center = c,
                style = Stroke(width = if (isSelected) 3.5f else 2.2f)
            )
            drawCircle(
                color = accent.copy(alpha = 0.5f),
                radius = r * 0.7f,
                center = c,
                style = Stroke(
                    width = 1.5f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f)
                )
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            KeycapPill(node.primaryKey, accent)
            Spacer(Modifier.height(2.dp))
            Text(
                text = node.mobaCastMode.name.take(4),
                fontSize = 7.sp,
                fontFamily = JetBrainsMonoFontFamily,
                color = accent,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun SwipeNodeVisual(node: ControlNode, accent: Color, isSelected: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianBg.copy(alpha = 0.75f))
            .border(if (isSelected) 2.dp else 1.5.dp, if (isSelected) Color.White else accent, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(node.swipeDirection.arrow, fontSize = 18.sp, color = accent, fontWeight = FontWeight.Bold)
            KeycapPill(node.primaryKey, accent)
        }
    }
}

@Composable
private fun ZoomNodeVisual(node: ControlNode, accent: Color, isSelected: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(CircleShape)
            .background(ObsidianBg.copy(alpha = 0.72f))
            .border(if (isSelected) 2.dp else 1.5.dp, if (isSelected) Color.White else accent, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("⊕ ⊖", fontSize = 11.sp, color = accent, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(2.dp))
            Text(
                "${node.primaryKey}/${node.secondaryKey.ifBlank { "O" }}",
                fontSize = 9.sp,
                fontFamily = JetBrainsMonoFontFamily,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun RotateNodeVisual(node: ControlNode, accent: Color, isSelected: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(CircleShape)
            .background(ObsidianBg.copy(alpha = 0.72f))
            .border(if (isSelected) 2.dp else 1.5.dp, if (isSelected) Color.White else accent, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(node.type.iconVector(), contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            KeycapPill(node.primaryKey, accent)
        }
    }
}

@Composable
private fun TiltNodeVisual(node: ControlNode, accent: Color, isSelected: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(14.dp))
            .background(ObsidianBg.copy(alpha = 0.76f))
            .border(if (isSelected) 2.dp else 1.5.dp, if (isSelected) Color.White else accent, RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("TILT ${node.tiltAngle.toInt()}°", fontSize = 8.sp, fontFamily = JetBrainsMonoFontFamily, color = accent, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(3.dp))
            KeycapPill("${node.keyLeft}/${node.keyRight}", accent)
        }
    }
}

@Composable
private fun RepeatedTapNodeVisual(
    node: ControlNode,
    accent: Color,
    isSelected: Boolean,
    isPressed: Boolean
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.minDimension * 0.45f
            val c = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                color = if (isPressed) accent.copy(alpha = 0.35f) else ObsidianBg.copy(alpha = 0.78f),
                radius = r,
                center = c
            )
            drawCircle(
                color = if (isSelected) Color.White else accent,
                radius = r,
                center = c,
                style = Stroke(width = if (isSelected) 3f else 2f)
            )
            drawCircle(
                color = accent.copy(alpha = 0.6f),
                radius = r + 5f,
                center = c,
                style = Stroke(width = 1.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f), 0f))
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                node.primaryKey.take(5),
                fontSize = 11.sp,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1
            )
            Text(
                "x${node.repeatCount}",
                fontSize = 8.sp,
                fontFamily = JetBrainsMonoFontFamily,
                color = accent,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun StandardKeyNodeVisual(
    node: ControlNode,
    accent: Color,
    isSelected: Boolean,
    isPressed: Boolean
) {
    val bg = if (isPressed) accent.copy(alpha = 0.4f) else ObsidianBg.copy(alpha = 0.80f)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(CircleShape)
            .background(bg)
            .border(
                width = if (isSelected) 2.5.dp else 1.8.dp,
                color = if (isSelected) Color.White else accent,
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (node.type != ControlType.TAP) {
                Icon(
                    imageVector = node.type.iconVector(),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = node.primaryKey.ifBlank { "?" }.take(6),
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = if (node.primaryKey.length > 3) 9.sp else 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Clip
            )
            if (node.type == ControlType.TAP && node.secondaryKey.isNotBlank()) {
                Text(
                    text = "/ ${node.secondaryKey.take(4)}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun KeycapPill(text: String, accent: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(ObsidianBg.copy(alpha = 0.92f))
            .border(1.dp, accent.copy(alpha = 0.85f), RoundedCornerShape(5.dp))
            .padding(horizontal = 5.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text.ifBlank { "-" },
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = accent,
            maxLines = 1
        )
    }
}

@Composable
private fun keyBadgeStyle(accent: Color) = MaterialTheme.typography.labelSmall.copy(
    fontFamily = JetBrainsMonoFontFamily,
    fontSize = 9.sp,
    fontWeight = FontWeight.Bold,
    color = accent
)
