package com.example.service

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.hardware.input.InputManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.view.InputDevice

object PermissionUtils {

    fun canDrawOverlays(context: Context): Boolean {
        return Settings.canDrawOverlays(context)
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun isXiaomiFamily(): Boolean {
        val manufacturer = Build.MANUFACTURER.orEmpty().lowercase()
        val brand = Build.BRAND.orEmpty().lowercase()
        return manufacturer in setOf("xiaomi", "redmi", "poco") ||
            brand in setOf("xiaomi", "redmi", "poco")
    }

    fun createIgnoreBatteryIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    /** Opens Xiaomi / Redmi / POCO HyperOS 'Chi tiết pin' screen directly so user can pick 'Không hạn chế'. */
    fun createMiuiBatteryDetailsIntent(context: Context): Intent {
        val appLabel = runCatching {
            val ai = context.applicationInfo
            context.packageManager.getApplicationLabel(ai).toString()
        }.getOrDefault(context.packageName)
        return Intent().apply {
            component = ComponentName(
                "com.miui.powerkeeper",
                "com.miui.powerkeeper.ui.HiddenAppsConfigActivity"
            )
            putExtra("package_name", context.packageName)
            putExtra("package_label", appLabel)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun createAppDetailsIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun createBatterySettingsFallbackIntent(): Intent {
        return Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    /**
     * Opens the best available battery screen so the user can choose 'Không hạn chế'.
     * On Xiaomi/HyperOS/MIUI, prioritizes PowerKeeper's 'Chi tiết pin' screen directly.
     * Returns true if an activity was launched, false if all intents failed.
     */
    fun openUnrestrictedBatterySettings(context: Context): Boolean {
        val candidates = buildList {
            if (isXiaomiFamily()) {
                add(createMiuiBatteryDetailsIntent(context))
            }
            add(createIgnoreBatteryIntent(context))
            add(createAppDetailsIntent(context))
            add(createBatterySettingsFallbackIntent())
        }
        for (intent in candidates) {
            val launched = runCatching { context.startActivity(intent) }.isSuccess
            if (launched) return true
        }
        return false
    }

    fun createOverlaySettingsIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    private val BLOCKED_DEVICE_KEYWORDS = listOf(
        "virtual", "uinput", "touch", "goodix", "fts", "synaptics", "fingerprint",
        "fpc", "gpio", "qpnp", "pon", "power", "hall", "headset", "jack", "sensor", "accel"
    )

    private fun isExternalPhysicalDevice(dev: InputDevice): Boolean {
        if (dev.isVirtual) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !dev.isExternal) return false
        val nameLower = dev.name.orEmpty().lowercase()
        if (BLOCKED_DEVICE_KEYWORDS.any { nameLower.contains(it) }) return false
        return true
    }

    /** Returns concise label of connected external USB/OTG keyboard, mouse, or gamepad, or null if none. */
    fun getConnectedOtgSummary(context: Context): String? {
        val im = context.getSystemService(Context.INPUT_SERVICE) as? InputManager ?: return null
        var hasKeyboard = false
        var hasMouse = false
        var hasGamepad = false
        for (id in im.inputDeviceIds) {
            val dev = im.getInputDevice(id) ?: continue
            if (!isExternalPhysicalDevice(dev)) continue
            val src = dev.sources
            if ((src and InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD &&
                dev.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC
            ) {
                hasKeyboard = true
            }
            val isMouseSrc = (src and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE ||
                (src and InputDevice.SOURCE_MOUSE_RELATIVE) == InputDevice.SOURCE_MOUSE_RELATIVE
            val isTouchpad = (src and InputDevice.SOURCE_TOUCHPAD) == InputDevice.SOURCE_TOUCHPAD
            if (isMouseSrc && !isTouchpad) {
                hasMouse = true
            }
            if ((src and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
                (src and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
            ) {
                hasGamepad = true
            }
        }
        val parts = buildList {
            if (hasKeyboard) add("Bàn phím OTG")
            if (hasMouse) add("Chuột OTG")
            if (hasGamepad) add("Tay cầm OTG")
        }
        return if (parts.isEmpty()) null else parts.joinToString(" + ")
    }

    /** Returns true only when a genuine external USB/OTG mouse is connected (ignores virtual & built-in devices). */
    fun hasConnectedOtgMouse(context: Context): Boolean {
        val im = context.getSystemService(Context.INPUT_SERVICE) as? InputManager ?: return false
        for (id in im.inputDeviceIds) {
            val dev = im.getInputDevice(id) ?: continue
            if (!isExternalPhysicalDevice(dev)) continue
            val src = dev.sources
            val isMouseSrc = (src and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE ||
                (src and InputDevice.SOURCE_MOUSE_RELATIVE) == InputDevice.SOURCE_MOUSE_RELATIVE
            val isTouchpad = (src and InputDevice.SOURCE_TOUCHPAD) == InputDevice.SOURCE_TOUCHPAD
            if (isMouseSrc && !isTouchpad) return true
        }
        return false
    }

    fun startOverlayService(
        context: Context,
        schemeId: String? = null,
        gamePackage: String? = null,
        gameName: String? = null,
        startInEditMode: Boolean = false
    ) {
        val intent = Intent(context, OverlayControlService::class.java).apply {
            action = OverlayControlService.ACTION_START
            if (schemeId != null) putExtra(OverlayControlService.EXTRA_SCHEME_ID, schemeId)
            if (gamePackage != null) putExtra(OverlayControlService.EXTRA_GAME_PACKAGE, gamePackage)
            if (gameName != null) putExtra(OverlayControlService.EXTRA_GAME_NAME, gameName)
            putExtra(OverlayControlService.EXTRA_EDIT_MODE, startInEditMode)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
    }

    fun stopOverlayService(context: Context) {
        val intent = Intent(context, OverlayControlService::class.java).apply {
            action = OverlayControlService.ACTION_STOP
        }
        context.startService(intent)
    }
}
