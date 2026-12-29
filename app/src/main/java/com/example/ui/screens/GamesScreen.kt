package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Usb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.GameApp
import com.example.model.KeymapScheme
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.TacticalAmber
import com.example.viewmodel.StudioUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val icon: Drawable?
)

@Composable
fun GamesScreen(
    state: StudioUiState,
    hasOverlayPermission: Boolean,
    hasBatteryExemption: Boolean = true,
    shizukuRunning: Boolean = false,
    shizukuGranted: Boolean = false,
    otgSummary: String? = null,
    isOverlayRunning: Boolean,
    onRequestOverlayPermission: () -> Unit,
    onRequestBatteryExemption: () -> Unit = {},
    onRequestShizuku: () -> Unit = {},
    onToggleFloatingOverlay: (Boolean) -> Unit,
    onAddGame: (packageName: String, displayName: String) -> Unit,
    onRemoveGame: (packageName: String) -> Unit,
    onLinkScheme: (packageName: String, schemeId: String) -> Unit,
    onLaunchGame: (GameApp, Boolean) -> Unit,
    onOpenSchemeEditor: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showAppPicker by remember { mutableStateOf(false) }
    val missingPermissions =
        !hasOverlayPermission || !hasBatteryExemption || !shizukuGranted

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Minimal focused header: title + Add Game + Floating Toolbar toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "KeyMap Studio",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = { onToggleFloatingOverlay(!isOverlayRunning) },
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = if (isOverlayRunning) CrimsonError else MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier.testTag("games_toggle_overlay_btn")
            ) {
                Icon(
                    if (isOverlayRunning) Icons.Outlined.Stop else Icons.Outlined.Layers,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(if (isOverlayRunning) "Tắt" else "Thanh nổi", maxLines = 1, fontSize = 12.sp)
            }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = { showAppPicker = true },
                modifier = Modifier.testTag("games_add_btn")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(4.dp))
                Text("Game", maxLines = 1, fontSize = 12.sp)
            }
        }

        // Slim live OTG indicator (only visible when physical keyboard/mouse/gamepad is connected)
        if (otgSummary != null) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = SignalEmerald.copy(alpha = 0.14f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, SignalEmerald.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                    .testTag("otg_connected_badge")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Outlined.Usb,
                        contentDescription = null,
                        tint = SignalEmerald,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Đã nhận OTG: $otgSummary • F1 bật/tắt chuột",
                        style = MaterialTheme.typography.labelMedium,
                        color = SignalEmerald,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Only shown when at least one required permission is missing (auto-hides once granted)
        if (missingPermissions) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, TacticalAmber.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!hasOverlayPermission) {
                        CompactPermRow(
                            icon = Icons.Outlined.Layers,
                            label = "Quyền hiển thị trên game",
                            onClick = onRequestOverlayPermission,
                            tag = "perm_overlay_btn"
                        )
                    }
                    if (!hasBatteryExemption) {
                        CompactPermRow(
                            icon = Icons.Outlined.BatteryChargingFull,
                            label = "Chi tiết pin: Không hạn chế",
                            subtitle = "Chọn \"Không hạn chế\" để tránh đóng sau 10 phút",
                            actionLabel = "Mở cài đặt",
                            onClick = onRequestBatteryExemption,
                            tag = "perm_battery_btn"
                        )
                    }
                    if (!shizukuGranted) {
                        CompactPermRow(
                            icon = Icons.Outlined.Bolt,
                            label = "Shizuku (chạm xuyên lớp phủ & OTG)",
                            subtitle = "Cho phép bấm xuyên qua lớp phủ phím vào game",
                            actionLabel = if (shizukuRunning) "Cấp quyền" else "Bật Shizuku",
                            onClick = onRequestShizuku,
                            tag = "perm_shizuku_btn"
                        )
                    }
                }
            }
        }

        // Focused Game List
        if (state.games.isEmpty()) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(24.dp)
                ) {
                    Icon(
                        Icons.Outlined.SportsEsports,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(44.dp)
                    )
                    Text("Chưa có game nào", style = MaterialTheme.typography.titleMedium)
                    Button(onClick = { showAppPicker = true }) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Thêm game từ máy")
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(state.games, key = { it.packageName }) { game ->
                    val linkedScheme = state.schemes.find { it.id == game.linkedSchemeId }
                    val iconDrawable = remember(game.packageName) {
                        runCatching { context.packageManager.getApplicationIcon(game.packageName) }.getOrNull()
                    }
                    CompactGameCard(
                        game = game,
                        appIcon = iconDrawable,
                        linkedScheme = linkedScheme,
                        allSchemes = state.schemes,
                        onLaunchPlay = { onLaunchGame(game, false) },
                        onLaunchMapOverlay = { onLaunchGame(game, true) },
                        onLinkScheme = { schemeId -> onLinkScheme(game.packageName, schemeId) },
                        onRemove = { onRemoveGame(game.packageName) }
                    )
                }
            }
        }
    }

    if (showAppPicker) {
        InstalledAppsPickerDialog(
            alreadyAddedPackages = state.games.map { it.packageName }.toSet(),
            onPick = { app ->
                onAddGame(app.packageName, app.label)
                showAppPicker = false
            },
            onDismiss = { showAppPicker = false }
        )
    }
}

@Composable
private fun CompactPermRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    subtitle: String? = null,
    actionLabel: String = "Bật ngay",
    onClick: () -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = TacticalAmber, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(actionLabel, style = MaterialTheme.typography.labelSmall, color = TacticalAmber)
    }
}

@Composable
private fun CompactGameCard(
    game: GameApp,
    appIcon: Drawable?,
    linkedScheme: KeymapScheme?,
    allSchemes: List<KeymapScheme>,
    onLaunchPlay: () -> Unit,
    onLaunchMapOverlay: () -> Unit,
    onLinkScheme: (String) -> Unit,
    onRemove: () -> Unit
) {
    var schemeMenuExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
            .testTag("game_card_${game.packageName}")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIconThumb(appIcon, game.displayName, sizeDp = 44)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        game.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Box {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { schemeMenuExpanded = true }
                        ) {
                            Text(
                                text = "${linkedScheme?.name ?: "Chưa gắn sơ đồ"} (${linkedScheme?.controls?.size ?: 0} nút) ▾",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = schemeMenuExpanded,
                            onDismissRequest = { schemeMenuExpanded = false }
                        ) {
                            allSchemes.forEach { s ->
                                DropdownMenuItem(
                                    text = { Text("${s.name} (${s.controls.size} nút)") },
                                    onClick = {
                                        onLinkScheme(s.id)
                                        schemeMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
                IconButton(onClick = onRemove) {
                    Icon(
                        Icons.Outlined.DeleteOutline,
                        contentDescription = "Gỡ game",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onLaunchPlay,
                    modifier = Modifier.weight(1f).testTag("game_play_${game.packageName}")
                ) {
                    Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Chơi")
                }
                OutlinedButton(
                    onClick = onLaunchMapOverlay,
                    modifier = Modifier.weight(1f).testTag("game_edit_overlay_${game.packageName}")
                ) {
                    Icon(Icons.Outlined.Layers, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Map phím")
                }
            }
        }
    }
}

@Composable
private fun InstalledAppsPickerDialog(
    alreadyAddedPackages: Set<String>,
    onPick: (InstalledAppInfo) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var apps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) { loadLaunchableApps(context) }
        loading = false
    }

    val filtered = remember(apps, query, alreadyAddedPackages) {
        apps.filter { app ->
            app.packageName != context.packageName &&
                !alreadyAddedPackages.contains(app.packageName) &&
                (query.isBlank() ||
                    app.label.contains(query, ignoreCase = true) ||
                    app.packageName.contains(query, ignoreCase = true))
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Chọn game trên máy") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    placeholder = { Text("Tìm game…") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("app_picker_search")
                )
                Spacer(Modifier.height(10.dp))
                if (loading) {
                    Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                        Text("Đang tải danh sách…", style = MaterialTheme.typography.bodySmall)
                    }
                } else if (filtered.isEmpty()) {
                    Box(Modifier.fillMaxWidth().height(140.dp), contentAlignment = Alignment.Center) {
                        Text("Không có ứng dụng phù hợp.", style = MaterialTheme.typography.bodySmall)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filtered, key = { it.packageName }) { app ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .clickable { onPick(app) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AppIconThumb(app.icon, app.label, sizeDp = 36)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(app.label, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        app.packageName,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 9.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(Icons.Outlined.Add, contentDescription = "Thêm", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Đóng") }
        }
    )
}

@Composable
private fun AppIconThumb(drawable: Drawable?, label: String, sizeDp: Int) {
    val bmp = remember(drawable) { drawable?.toBitmapSafe() }
    if (bmp != null) {
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = label,
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(RoundedCornerShape(11.dp)),
            contentScale = ContentScale.Crop
        )
    } else {
        Box(
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.SportsEsports, contentDescription = label, tint = MaterialTheme.colorScheme.primary)
        }
    }
}

private fun Drawable.toBitmapSafe(): Bitmap? = runCatching {
    if (this is BitmapDrawable && bitmap != null) {
        bitmap
    } else {
        val w = intrinsicWidth.coerceIn(1, 144)
        val h = intrinsicHeight.coerceIn(1, 144)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        setBounds(0, 0, canvas.width, canvas.height)
        draw(canvas)
        bmp
    }
}.getOrNull()

private fun loadLaunchableApps(context: Context): List<InstalledAppInfo> {
    val pm = context.packageManager
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val resolved = pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
    val unique = LinkedHashMap<String, InstalledAppInfo>()
    for (ri in resolved) {
        val pkg = ri.activityInfo.packageName
        if (!unique.containsKey(pkg)) {
            val label = runCatching { ri.loadLabel(pm).toString() }.getOrDefault(pkg)
            val icon = runCatching { ri.loadIcon(pm) }.getOrNull()
            unique[pkg] = InstalledAppInfo(pkg, label, icon)
        }
    }
    return unique.values.sortedBy { it.label.lowercase() }
}
