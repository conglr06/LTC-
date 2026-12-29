package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ControlNode
import com.example.model.ControlType
import com.example.model.MobaCastMode
import com.example.model.SwipeDirection
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.KeyBindField
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NodeInspectorContent(
    node: ControlNode,
    onUpdate: (ControlNode) -> Unit,
    onRequestKeyBind: (KeyBindField) -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = node.type.accentColor()
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header badge
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(node.type.iconVector(), contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(node.type.titleVi, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "X: ${String.format("%.1f", node.x)}%  •  Y: ${String.format("%.1f", node.y)}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
            }
        }

        OutlinedTextField(
            value = node.label,
            onValueChange = { onUpdate(node.copy(label = it)) },
            label = { Text("Nhãn hiển thị / Game Guidance") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("inspector_label_input")
        )

        // Coordinates
        LabeledSlider(
            label = "Vị trí X",
            valueText = "${String.format("%.1f", node.x)}%",
            value = node.x,
            valueRange = 3f..97f,
            onValueChange = { onUpdate(node.copy(x = it)) }
        )
        LabeledSlider(
            label = "Vị trí Y",
            valueText = "${String.format("%.1f", node.y)}%",
            value = node.y,
            valueRange = 4f..96f,
            onValueChange = { onUpdate(node.copy(y = it)) }
        )
        LabeledSlider(
            label = "Bán kính / Kích thước",
            valueText = "${(node.radius * 100).roundToInt()}%",
            value = node.radius,
            valueRange = 0.04f..0.22f,
            onValueChange = { onUpdate(node.copy(radius = it)) }
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Key bindings section
        Text("Gán phím & Tay cầm", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)

        if (node.type == ControlType.DPAD) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KeyBindRowButton("Lên", node.keyUp, { onRequestKeyBind(KeyBindField.UP) }, Modifier.weight(1f))
                KeyBindRowButton("Xuống", node.keyDown, { onRequestKeyBind(KeyBindField.DOWN) }, Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KeyBindRowButton("Trái", node.keyLeft, { onRequestKeyBind(KeyBindField.LEFT) }, Modifier.weight(1f))
                KeyBindRowButton("Phải", node.keyRight, { onRequestKeyBind(KeyBindField.RIGHT) }, Modifier.weight(1f))
            }
            KeyBindRowButton("Phím chạy nhanh (Modifier)", node.modifierKey, { onRequestKeyBind(KeyBindField.MODIFIER) })
        } else if (node.type == ControlType.TILT) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KeyBindRowButton("Nghiêng trái", node.keyLeft, { onRequestKeyBind(KeyBindField.LEFT) }, Modifier.weight(1f))
                KeyBindRowButton("Nghiêng phải", node.keyRight, { onRequestKeyBind(KeyBindField.RIGHT) }, Modifier.weight(1f))
            }
        } else {
            KeyBindRowButton("Phím chính", node.primaryKey, { onRequestKeyBind(KeyBindField.PRIMARY) })
            if (node.type in listOf(ControlType.ZOOM, ControlType.ROTATE, ControlType.TAP)) {
                KeyBindRowButton(
                    label = when (node.type) {
                        ControlType.ZOOM -> "Phím thu nhỏ"
                        ControlType.ROTATE -> "Phím xoay ngược"
                        else -> "Phím phụ"
                    },
                    key = node.secondaryKey.ifBlank { "Chưa gán" },
                    onClick = { onRequestKeyBind(KeyBindField.SECONDARY) }
                )
            }
        }

        if (node.type == ControlType.AIM_PAN_SHOOT) {
            KeyBindRowButton("Phím bắn (Fire)", node.fireKey.ifBlank { "LMB" }, { onRequestKeyBind(KeyBindField.FIRE) })
            KeyBindRowButton("Phím ngắm phụ (ADS)", node.secondaryKey.ifBlank { "Chưa gán" }, { onRequestKeyBind(KeyBindField.SECONDARY) })
            KeyBindRowButton("Nhìn tự do (Free Look)", node.cancelKey.ifBlank { "Chưa gán" }, { onRequestKeyBind(KeyBindField.CANCEL) })
            LabeledSlider("Độ nhạy chuột X", String.format("%.2f", node.sensitivityX), node.sensitivityX, 0.1f..6f) {
                onUpdate(node.copy(sensitivityX = it))
            }
            LabeledSlider("Độ nhạy chuột Y", String.format("%.2f", node.sensitivityY), node.sensitivityY, 0.1f..6f) {
                onUpdate(node.copy(sensitivityY = it))
            }
            OutlinedTextField(
                value = node.tweaks.toString(),
                onValueChange = { txt -> txt.toIntOrNull()?.let { onUpdate(node.copy(tweaks = it)) } },
                label = { Text("Tweaks (Free Fire / FPS: 16450)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (node.type == ControlType.FREE_LOOK) {
            LabeledSlider("Độ nhạy X", String.format("%.2f", node.sensitivityX), node.sensitivityX, 0.2f..5f) {
                onUpdate(node.copy(sensitivityX = it))
            }
            LabeledSlider("Độ nhạy Y", String.format("%.2f", node.sensitivityY), node.sensitivityY, 0.2f..5f) {
                onUpdate(node.copy(sensitivityY = it))
            }
        }

        if (node.type == ControlType.TAP || node.type == ControlType.REPEATED_TAP) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Gộp Auto-Tap (Chạm lặp liên tục)", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = node.type == ControlType.REPEATED_TAP,
                    onCheckedChange = { enabled ->
                        onUpdate(node.copy(type = if (enabled) ControlType.REPEATED_TAP else ControlType.TAP))
                    }
                )
            }
        }

        if (node.type == ControlType.REPEATED_TAP) {
            LabeledSlider("Số lần chạm lặp", "${node.repeatCount} lần", node.repeatCount.toFloat(), 1f..30f) {
                onUpdate(node.copy(repeatCount = it.roundToInt()))
            }
            LabeledSlider("Tốc độ (lần/giây)", "${node.tapsPerSec.roundToInt()} /s", node.tapsPerSec, 1f..30f) {
                onUpdate(node.copy(tapsPerSec = it))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Giữ phím để lặp (Hold to repeat)", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = node.holdMode, onCheckedChange = { onUpdate(node.copy(holdMode = it)) })
            }
        }

        if (node.type == ControlType.MOBA_SKILL) {
            KeyBindRowButton("Phím hủy chiêu (Cancel)", node.cancelKey, { onRequestKeyBind(KeyBindField.CANCEL) })
            Text("Chế độ tung chiêu", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MobaCastMode.entries.forEach { mode ->
                    FilterChip(
                        selected = node.mobaCastMode == mode,
                        onClick = { onUpdate(node.copy(mobaCastMode = mode)) },
                        label = { Text(mode.labelVi) }
                    )
                }
            }
        }

        if (node.type == ControlType.SWIPE) {
            Text("Hướng vuốt", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SwipeDirection.entries.forEach { dir ->
                    FilterChip(
                        selected = node.swipeDirection == dir,
                        onClick = { onUpdate(node.copy(swipeDirection = dir)) },
                        label = { Text("${dir.arrow} ${dir.labelVi}") }
                    )
                }
            }
            LabeledSlider("Khoảng cách vuốt", "${node.swipeDistance.roundToInt()}%", node.swipeDistance, 6f..50f) {
                onUpdate(node.copy(swipeDistance = it))
            }
            LabeledSlider("Tốc độ vuốt", "${String.format("%.1f", node.speed)}x", node.speed, 0.3f..4f) {
                onUpdate(node.copy(speed = it))
            }
        }

        if (node.type == ControlType.ZOOM) {
            LabeledSlider("Biên độ Zoom", "${node.zoomAmplitude.roundToInt()}%", node.zoomAmplitude, 15f..95f) {
                onUpdate(node.copy(zoomAmplitude = it))
            }
        }

        if (node.type == ControlType.EDGE_SCROLL) {
            LabeledSlider("Vùng biên kích hoạt", "${node.edgeMargin.roundToInt()}%", node.edgeMargin, 2f..18f) {
                onUpdate(node.copy(edgeMargin = it))
            }
            LabeledSlider("Tốc độ cuộn bản đồ", "${String.format("%.1f", node.speed)}x", node.speed, 0.4f..4f) {
                onUpdate(node.copy(speed = it))
            }
        }

        if (node.type == ControlType.TILT) {
            LabeledSlider("Góc nghiêng tối đa", "${node.tiltAngle.roundToInt()}°", node.tiltAngle, 15f..90f) {
                onUpdate(node.copy(tiltAngle = it))
            }
        }

        if (node.type == ControlType.SCRIPT) {
            Text("Lệnh Script (tap, wait, swipe)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("tap 50 50", "wait 120", "swipe 20 50 80 50").forEach { snippet ->
                    FilterChip(
                        selected = false,
                        onClick = { onUpdate(node.copy(scriptBody = "${node.scriptBody.trimEnd()}\n$snippet".trim())) },
                        label = { Text("+ $snippet", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp) }
                    )
                }
            }
            OutlinedTextField(
                value = node.scriptBody,
                onValueChange = { onUpdate(node.copy(scriptBody = it)) },
                label = { Text("Nội dung Script") },
                minLines = 4,
                modifier = Modifier.fillMaxWidth()
            )
        }

        KeyBindRowButton("Gán nút Tay cầm (Gamepad)", node.gamepadButton.ifBlank { "Chưa gán" }, { onRequestKeyBind(KeyBindField.GAMEPAD) })

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Hiển thị trên lớp phủ (Overlay)", style = MaterialTheme.typography.bodyMedium)
            Switch(checked = node.showOnOverlay, onCheckedChange = { onUpdate(node.copy(showOnOverlay = it)) })
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onDuplicate,
                modifier = Modifier.weight(1f).testTag("inspector_duplicate_btn")
            ) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Nhân bản")
            }
            OutlinedButton(
                onClick = onDelete,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.weight(1f).testTag("inspector_delete_btn")
            ) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Xóa phím")
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(valueText, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange
        )
    }
}

@Composable
private fun KeyBindRowButton(
    label: String,
    key: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(MaterialTheme.colorScheme.primaryContainer)
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text(
                text = key,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
