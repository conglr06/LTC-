package com.example.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.input.InputManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.service.KeyMapRuntimeBus
import com.example.service.PermissionUtils
import com.example.service.ShizukuInputEngine
import com.example.ui.screens.GamesScreen
import com.example.viewmodel.StudioViewModel

@Composable
fun KeyMapStudioApp(viewModel: StudioViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isOverlayRunning by KeyMapRuntimeBus.overlayRunning.collectAsStateWithLifecycle()
    val shizukuRunning by KeyMapRuntimeBus.shizukuRunning.collectAsStateWithLifecycle()
    val shizukuGranted by KeyMapRuntimeBus.shizukuGranted.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasOverlayPerm by remember { mutableStateOf(PermissionUtils.canDrawOverlays(context)) }
    var hasBatteryExemption by remember { mutableStateOf(PermissionUtils.isIgnoringBatteryOptimizations(context)) }
    var otgSummary by remember { mutableStateOf(PermissionUtils.getConnectedOtgSummary(context)) }

    LaunchedEffect(Unit) {
        ShizukuInputEngine.init()
    }

    // Refresh real Android permissions & Shizuku/OTG status every time user returns from System Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasOverlayPerm = PermissionUtils.canDrawOverlays(context)
                hasBatteryExemption = PermissionUtils.isIgnoringBatteryOptimizations(context)
                otgSummary = PermissionUtils.getConnectedOtgSummary(context)
                ShizukuInputEngine.refreshState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Live-update OTG badge when USB/Bluetooth mouse, keyboard, or gamepad is plugged or removed
    DisposableEffect(context) {
        val im = context.getSystemService(Context.INPUT_SERVICE) as? InputManager
        val listener = object : InputManager.InputDeviceListener {
            override fun onInputDeviceAdded(deviceId: Int) {
                otgSummary = PermissionUtils.getConnectedOtgSummary(context)
            }
            override fun onInputDeviceRemoved(deviceId: Int) {
                otgSummary = PermissionUtils.getConnectedOtgSummary(context)
            }
            override fun onInputDeviceChanged(deviceId: Int) {
                otgSummary = PermissionUtils.getConnectedOtgSummary(context)
            }
        }
        im?.registerInputDeviceListener(listener, null)
        onDispose { im?.unregisterInputDeviceListener(listener) }
    }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    fun ensureNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    fun startOverlayAndOptionalGame(
        schemeId: String?,
        gamePkg: String? = null,
        gameName: String? = null,
        startInEditMode: Boolean = false
    ) {
        if (!PermissionUtils.canDrawOverlays(context)) {
            viewModel.notifyMessage("Vui lòng bật quyền 'Hiển thị trên ứng dụng khác' trước")
            context.startActivity(PermissionUtils.createOverlaySettingsIntent(context))
            return
        }
        ensureNotificationPermission()
        PermissionUtils.startOverlayService(
            context = context,
            schemeId = schemeId,
            gamePackage = gamePkg,
            gameName = gameName,
            startInEditMode = startInEditMode
        )
        if (gamePkg != null) {
            viewModel.markGameLaunched(gamePkg)
            val launchIntent = context.packageManager.getLaunchIntentForPackage(gamePkg)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(launchIntent) }
                    .onFailure { viewModel.notifyMessage("Không thể mở game $gameName") }
            } else {
                viewModel.notifyMessage("Không tìm thấy game $gameName")
            }
        } else {
            viewModel.notifyMessage(
                if (startInEditMode) "Đã mở thanh nổi map phím"
                else "Đã bật thanh nổi KeyMap Studio"
            )
        }
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Ultra-minimal single-screen app: ONLY the Game Home & Play launcher
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            GamesScreen(
                state = state,
                hasOverlayPermission = hasOverlayPerm,
                hasBatteryExemption = hasBatteryExemption,
                shizukuRunning = shizukuRunning,
                shizukuGranted = shizukuGranted,
                otgSummary = otgSummary,
                isOverlayRunning = isOverlayRunning,
                onRequestOverlayPermission = {
                    context.startActivity(PermissionUtils.createOverlaySettingsIntent(context))
                },
                onRequestBatteryExemption = {
                    val opened = PermissionUtils.openUnrestrictedBatterySettings(context)
                    if (opened) {
                        if (PermissionUtils.isXiaomiFamily()) {
                            viewModel.notifyMessage("Hãy chọn mục \"Không hạn chế\" trong Chi tiết pin")
                        }
                    } else {
                        viewModel.notifyMessage("Không mở được cài đặt pin trên thiết bị này")
                    }
                },
                onRequestShizuku = {
                    val launched = ShizukuInputEngine.requestPermission()
                    if (!launched) {
                        viewModel.notifyMessage("Hãy mở app Shizuku và khởi chạy qua Gỡ lỗi không dây hoặc cáp OTG/ADB")
                    }
                },
                onToggleFloatingOverlay = { start ->
                    if (start) {
                        startOverlayAndOptionalGame(
                            schemeId = state.activeSchemeId,
                            startInEditMode = true
                        )
                    } else {
                        PermissionUtils.stopOverlayService(context)
                        viewModel.notifyMessage("Đã tắt thanh nổi")
                    }
                },
                onAddGame = { pkg, name -> viewModel.addGame(pkg, name, createBlankScheme = false) },
                onRemoveGame = viewModel::removeGame,
                onLinkScheme = viewModel::linkSchemeToGame,
                onLaunchGame = { game, editOverlay ->
                    startOverlayAndOptionalGame(
                        schemeId = game.linkedSchemeId ?: state.activeSchemeId,
                        gamePkg = game.packageName,
                        gameName = game.displayName,
                        startInEditMode = editOverlay
                    )
                },
                onOpenSchemeEditor = {}
            )
        }
    }
}
