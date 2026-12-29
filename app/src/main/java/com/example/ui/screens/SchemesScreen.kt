package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.KeymapScheme
import com.example.model.SchemeBackdrop
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalEmerald
import com.example.viewmodel.StudioUiState

@Composable
fun SchemesScreen(
    state: StudioUiState,
    onActivateScheme: (String) -> Unit,
    onCreateScheme: (String, String, SchemeBackdrop, String) -> Unit,
    onRenameScheme: (String, String) -> Unit,
    onDuplicateScheme: (String) -> Unit,
    onDeleteScheme: (String) -> Unit,
    onExportJsonFile: (KeymapScheme) -> Unit,
    onImportJsonFile: () -> Unit,
    onOpenPasteImport: () -> Unit,
    onPreviewJson: (KeymapScheme) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedFilter by remember { mutableStateOf("Tất cả") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<KeymapScheme?>(null) }

    val genres = listOf("Tất cả", "FPS", "MOBA", "RPG", "Đua xe", "Tùy chỉnh")
    val filtered = remember(state.schemes, selectedFilter) {
        if (selectedFilter == "Tất cả") state.schemes
        else state.schemes.filter { it.gameGenre.equals(selectedFilter, ignoreCase = true) }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(10.dp))
            // Hero Studio Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 7.2f)
                    .clip(RoundedCornerShape(18.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
            ) {
                val preview = if (LocalInspectionMode.current) painterResource(R.drawable.img_hero_studio) else null
                AsyncImage(
                    model = R.drawable.img_hero_studio,
                    contentDescription = "KeyMap Studio Banner",
                    placeholder = preview,
                    error = preview,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(ObsidianBg.copy(alpha = 0.92f), ObsidianBg.copy(alpha = 0.35f))
                            )
                        )
                )
                Column(
                    modifier = Modifier.align(Alignment.CenterStart).padding(16.dp)
                ) {
                    Text(
                        "Trung tâm Sơ đồ",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White
                    )
                    Text(
                        "${state.schemes.size} cấu hình • Chuẩn JSON BlueStacks 5",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { showCreateDialog = true },
                        modifier = Modifier.testTag("schemes_create_btn")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Tạo sơ đồ mới")
                    }
                }
            }
        }

        // Import/Export actions row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onImportJsonFile,
                    modifier = Modifier.weight(1f).testTag("schemes_import_file_btn")
                ) {
                    Icon(Icons.Outlined.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Nhập JSON", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onOpenPasteImport,
                    modifier = Modifier.weight(1f).testTag("schemes_paste_json_btn")
                ) {
                    Icon(Icons.Outlined.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Dán JSON", maxLines = 1)
                }
            }
        }

        // Genre filters
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                genres.forEach { g ->
                    FilterChip(
                        selected = selectedFilter == g,
                        onClick = { selectedFilter = g },
                        label = { Text(g) }
                    )
                }
            }
        }

        items(filtered, key = { it.id }) { scheme ->
            SchemeCard(
                scheme = scheme,
                isActive = scheme.id == state.activeSchemeId,
                onActivate = { onActivateScheme(scheme.id) },
                onRename = { renameTarget = scheme },
                onDuplicate = { onDuplicateScheme(scheme.id) },
                onExport = { onExportJsonFile(scheme) },
                onPreviewJson = { onPreviewJson(scheme) },
                onDelete = { onDeleteScheme(scheme.id) }
            )
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showCreateDialog) {
        CreateSchemeDialog(
            onCreate = { name, genre, backdrop, desc ->
                onCreateScheme(name, genre, backdrop, desc)
                showCreateDialog = false
            },
            onDismiss = { showCreateDialog = false }
        )
    }

    renameTarget?.let { target ->
        var text by remember(target.id) { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Đổi tên sơ đồ") },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    label = { Text("Tên mới") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onRenameScheme(target.id, text)
                    renameTarget = null
                }) { Text("Lưu") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Hủy") }
            }
        )
    }
}

@Composable
private fun SchemeCard(
    scheme: KeymapScheme,
    isActive: Boolean,
    onActivate: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onExport: () -> Unit,
    onPreviewJson: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (isActive) 1.5.dp else 1.dp,
                color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(16.dp)
            )
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onActivate)
            .testTag("scheme_card_${scheme.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Backdrop thumbnail
                Box(
                    modifier = Modifier
                        .size(width = 86.dp, height = 56.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    val res = scheme.backdrop.drawableRes
                    if (res != null) {
                        val p = if (LocalInspectionMode.current) painterResource(res) else null
                        AsyncImage(
                            model = res,
                            contentDescription = scheme.name,
                            placeholder = p,
                            error = p,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(scheme.gameGenre, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            scheme.name,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isActive) {
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.Outlined.CheckCircle, contentDescription = "Đang dùng", tint = SignalEmerald, modifier = Modifier.size(16.dp))
                        }
                    }
                    Text(
                        scheme.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${scheme.gameGenre} • ${scheme.controls.size} phím • ${scheme.aspect.labelVi}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onActivate) {
                    Text(if (isActive) "Đang mở" else "Áp dụng")
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onPreviewJson) {
                    Icon(Icons.Outlined.Code, contentDescription = "Xem JSON", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onExport) {
                    Icon(Icons.Outlined.Download, contentDescription = "Xuất JSON", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onRename) {
                    Icon(Icons.Outlined.Edit, contentDescription = "Đổi tên", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDuplicate) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = "Nhân bản", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Xóa", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun CreateSchemeDialog(
    onCreate: (String, String, SchemeBackdrop, String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var genre by remember { mutableStateOf("FPS") }
    var backdrop by remember { mutableStateOf(SchemeBackdrop.FPS_ARENA) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tạo sơ đồ mới") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Tên sơ đồ (vd: PUBG 4 ngón)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Mô tả ngắn") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Thể loại", style = MaterialTheme.typography.bodySmall)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("FPS", "MOBA", "RPG", "Đua xe", "Tùy chỉnh").forEach { g ->
                        FilterChip(selected = genre == g, onClick = { genre = g }, label = { Text(g) })
                    }
                }
                Text("Ảnh nền mặc định", style = MaterialTheme.typography.bodySmall)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        SchemeBackdrop.FPS_ARENA,
                        SchemeBackdrop.MOBA_LANE,
                        SchemeBackdrop.RPG_CLIFF,
                        SchemeBackdrop.GRID_DARK
                    ).forEach { bg ->
                        FilterChip(selected = backdrop == bg, onClick = { backdrop = bg }, label = { Text(bg.labelVi) })
                    }
                }
                Text(
                    "Mẹo: chọn \"Lưới tối kỹ thuật\" rồi vào Trình sửa hoặc \"Đặt nút trên game\" để tự thêm từng nút bấm riêng.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(onClick = { onCreate(name, genre, backdrop, desc) }) {
                Text("Tạo mới")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Hủy") }
        }
    )
}
