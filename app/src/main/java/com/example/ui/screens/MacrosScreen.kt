package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FiberManualRecord
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.MacroRecord
import com.example.model.MacroStepType
import com.example.ui.components.KeycapPill
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.VioletMacro
import com.example.viewmodel.StudioUiState

@Composable
fun MacrosScreen(
    state: StudioUiState,
    onToggleRecord: () -> Unit,
    onRecordTouch: (Float, Float, Float?, Float?) -> Unit,
    onSaveRecorded: (String, String) -> Unit,
    onClearRecorded: () -> Unit,
    onPlayMacro: (MacroRecord) -> Unit,
    onStopMacro: () -> Unit,
    onUpdateMacro: (MacroRecord) -> Unit,
    onDeleteMacro: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var padSize by remember { mutableStateOf(IntSize.Zero) }
    var dragStart by remember { mutableStateOf<Offset?>(null) }
    var showSaveDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(10.dp))
            Text("Macro & Kịch bản", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Ghi thao tác chạm/vuốt theo mili-giây và chạy mô phỏng lặp lại giống BlueStacks 5.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Macro Recorder Card
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        if (state.isRecordingMacro) CrimsonError else MaterialTheme.colorScheme.outlineVariant,
                        RoundedCornerShape(16.dp)
                    )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(if (state.isRecordingMacro) CrimsonError else MaterialTheme.colorScheme.outline)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (state.isRecordingMacro) "Đang ghi… (${state.recordedSteps.size} bước)"
                            else "Bàn ghi Macro trực tiếp",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = onToggleRecord,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (state.isRecordingMacro) CrimsonError else MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("macro_record_toggle_btn")
                        ) {
                            Icon(
                                if (state.isRecordingMacro) Icons.Outlined.Stop else Icons.Outlined.FiberManualRecord,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (state.isRecordingMacro) "Dừng ghi" else "Ghi Macro")
                        }
                    }

                    // Recording Touch / Swipe Pad
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .border(
                                1.dp,
                                if (state.isRecordingMacro) CrimsonError.copy(alpha = 0.6f)
                                else MaterialTheme.colorScheme.outline,
                                RoundedCornerShape(12.dp)
                            )
                            .onSizeChanged { padSize = it }
                            .pointerInput(state.isRecordingMacro, padSize) {
                                detectTapGestures { pos ->
                                    if (state.isRecordingMacro && padSize.width > 0 && padSize.height > 0) {
                                        onRecordTouch(
                                            (pos.x / padSize.width) * 100f,
                                            (pos.y / padSize.height) * 100f,
                                            null, null
                                        )
                                    }
                                }
                            }
                            .pointerInput(state.isRecordingMacro, padSize) {
                                detectDragGestures(
                                    onDragStart = { start -> dragStart = start },
                                    onDragEnd = { dragStart = null },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        val s = dragStart
                                        if (state.isRecordingMacro && s != null && padSize.width > 0 && padSize.height > 0) {
                                            val e = change.position
                                            if ((e - s).getDistance() > 36f) {
                                                onRecordTouch(
                                                    (s.x / padSize.width) * 100f,
                                                    (s.y / padSize.height) * 100f,
                                                    (e.x / padSize.width) * 100f,
                                                    (e.y / padSize.height) * 100f
                                                )
                                                dragStart = e
                                            }
                                        }
                                    }
                                )
                            }
                            .testTag("macro_record_pad"),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            state.recordedSteps.forEach { step ->
                                val p1 = Offset(size.width * step.x / 100f, size.height * step.y / 100f)
                                if (step.type == MacroStepType.SWIPE) {
                                    val p2 = Offset(size.width * step.endX / 100f, size.height * step.endY / 100f)
                                    drawLine(SignalEmerald, p1, p2, strokeWidth = 3f)
                                    drawCircle(SignalEmerald, radius = 6f, center = p2)
                                }
                                drawCircle(ElectricCyan, radius = 8f, center = p1)
                            }
                        }
                        if (state.recordedSteps.isEmpty()) {
                            Text(
                                if (state.isRecordingMacro) "Chạm hoặc vuốt tại đây để ghi từng bước…"
                                else "Nhấn \"Ghi Macro\" rồi chạm/vuốt trên khung này",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (state.recordedSteps.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(onClick = onClearRecorded, modifier = Modifier.weight(1f)) {
                                Text("Xóa nháp")
                            }
                            Button(
                                onClick = { showSaveDialog = true },
                                modifier = Modifier.weight(1f).testTag("macro_save_recorded_btn")
                            ) {
                                Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Lưu Macro")
                            }
                        }
                    }
                }
            }
        }

        // Saved Macros List
        item {
            Text(
                "Danh sách Macro (${state.macros.size})",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (state.macros.isEmpty()) {
            item {
                Text(
                    "Chưa có Macro nào. Hãy ghi chuỗi thao tác đầu tiên ở trên.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(state.macros, key = { it.id }) { macro ->
                MacroCard(
                    macro = macro,
                    isRunning = state.runningMacroId == macro.id,
                    onPlay = { onPlayMacro(macro) },
                    onStop = onStopMacro,
                    onUpdate = onUpdateMacro,
                    onDelete = { onDeleteMacro(macro.id) }
                )
            }
        }

        // Compliance Transparency Card
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    Icons.Outlined.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp).padding(top = 2.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Khi bật và cấp quyền Shizuku, Macro sẽ tự bơm thao tác chạm/vuốt xuyên app lên màn hình game bằng phím kích hoạt (vd: F5, F7) hoặc từ thanh nổi BlueStacks 5.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showSaveDialog) {
        var name by remember { mutableStateOf("Macro mới") }
        var triggerKey by remember { mutableStateOf("F7") }
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Lưu Macro") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Tên Macro") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = triggerKey,
                        onValueChange = { triggerKey = it.uppercase() },
                        label = { Text("Phím kích hoạt (vd: F5, F7, Q)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveRecorded(name, triggerKey)
                    showSaveDialog = false
                }) { Text("Lưu") }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("Hủy") }
            }
        )
    }
}

@Composable
private fun MacroCard(
    macro: MacroRecord,
    isRunning: Boolean,
    onPlay: () -> Unit,
    onStop: () -> Unit,
    onUpdate: (MacroRecord) -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (isRunning) VioletMacro else MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(16.dp)
            )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(macro.name, style = MaterialTheme.typography.titleSmall)
                    Text(
                        "${macro.steps.size} bước • Lặp: ${if (macro.infiniteLoop) "∞" else "${macro.repeatCount}x"} • ${macro.speedMultiplier}x",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                KeycapPill(macro.triggerKey, VioletMacro)
                Spacer(Modifier.width(6.dp))
                IconButton(onClick = if (isRunning) onStop else onPlay, modifier = Modifier.testTag("macro_play_${macro.id}")) {
                    Icon(
                        if (isRunning) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                        contentDescription = if (isRunning) "Dừng Macro" else "Chạy Macro",
                        tint = if (isRunning) CrimsonError else SignalEmerald
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Xóa Macro", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(19.dp))
                }
            }

            // Speed chips
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Tốc độ:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                listOf(0.5f, 1.0f, 1.5f, 2.0f, 3.0f).forEach { spd ->
                    FilterChip(
                        selected = macro.speedMultiplier == spd,
                        onClick = { onUpdate(macro.copy(speedMultiplier = spd)) },
                        label = { Text("${spd}x", fontSize = 11.sp) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Lặp vô hạn (cho đến khi nhấn Dừng)", style = MaterialTheme.typography.bodySmall)
                Switch(
                    checked = macro.infiniteLoop,
                    onCheckedChange = { onUpdate(macro.copy(infiniteLoop = it)) }
                )
            }

            // Compact step chips
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                macro.steps.take(10).forEachIndexed { idx, step ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    ) {
                        Text(
                            "${idx + 1}. ${step.type.labelVi} ${step.delayMs}ms",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 9.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}
