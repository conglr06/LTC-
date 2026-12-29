package com.example.service

import com.example.model.KeymapScheme
import com.example.model.MacroRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Shared in-process state bus synchronizing MainActivity, ShizukuInputEngine,
 * ShizukuKeyMouseReader, and OverlayControlService.
 */
object KeyMapRuntimeBus {

    private val _overlayRunning = MutableStateFlow(false)
    val overlayRunning: StateFlow<Boolean> = _overlayRunning.asStateFlow()

    private val _mappingEnabled = MutableStateFlow(true)
    val mappingEnabled: StateFlow<Boolean> = _mappingEnabled.asStateFlow()

    private val _activeScheme = MutableStateFlow<KeymapScheme?>(null)
    val activeScheme: StateFlow<KeymapScheme?> = _activeScheme.asStateFlow()

    private val _macros = MutableStateFlow<List<MacroRecord>>(emptyList())
    val macros: StateFlow<List<MacroRecord>> = _macros.asStateFlow()

    private val _foregroundPackage = MutableStateFlow<String?>(null)
    val foregroundPackage: StateFlow<String?> = _foregroundPackage.asStateFlow()

    /** true = Aim/Pan/Shoot locked (cursor hidden), false = Cursor Mode (custom mouse arrow visible). */
    private val _aimLocked = MutableStateFlow(false)
    val aimLocked: StateFlow<Boolean> = _aimLocked.asStateFlow()

    private val _lastDispatchedAction = MutableStateFlow<String?>(null)
    val lastDispatchedAction: StateFlow<String?> = _lastDispatchedAction.asStateFlow()

    private val _shizukuRunning = MutableStateFlow(false)
    val shizukuRunning: StateFlow<Boolean> = _shizukuRunning.asStateFlow()

    private val _shizukuGranted = MutableStateFlow(false)
    val shizukuGranted: StateFlow<Boolean> = _shizukuGranted.asStateFlow()

    private val _readerActive = MutableStateFlow(false)
    val readerActive: StateFlow<Boolean> = _readerActive.asStateFlow()

    private val _readerEventCount = MutableStateFlow(0L)
    val readerEventCount: StateFlow<Long> = _readerEventCount.asStateFlow()

    private val _engineError = MutableStateFlow<String?>(null)
    val engineError: StateFlow<String?> = _engineError.asStateFlow()

    private val _otgMouseConnected = MutableStateFlow(false)
    val otgMouseConnected: StateFlow<Boolean> = _otgMouseConnected.asStateFlow()

    private val _cursorSpeed = MutableStateFlow(1.65f)
    val cursorSpeed: StateFlow<Float> = _cursorSpeed.asStateFlow()

    /** GG Mouse Pro 3-style global horizontal aim sensitivity (0.2x..4.0x). */
    private val _aimSensX = MutableStateFlow(1.35f)
    val aimSensX: StateFlow<Float> = _aimSensX.asStateFlow()

    /** GG Mouse Pro 3-style global vertical aim / headshot drag sensitivity (0.2x..4.0x). */
    private val _aimSensY = MutableStateFlow(1.20f)
    val aimSensY: StateFlow<Float> = _aimSensY.asStateFlow()

    /** Smooth velocity acceleration curve (0 = linear, 6–8 = Free Fire sweet spot, 10 = max). */
    private val _mouseAccel = MutableStateFlow(6)
    val mouseAccel: StateFlow<Int> = _mouseAccel.asStateFlow()

    /** Scoped / ADS sensitivity multiplier engaged automatically while holding RMB in Aim Mode. */
    private val _adsSensMultiplier = MutableStateFlow(0.65f)
    val adsSensMultiplier: StateFlow<Float> = _adsSensMultiplier.asStateFlow()

    /** User toggle for Shizuku touch pass-through (disables Android 12+ untrusted touch blocking). */
    private val _touchPassThroughEnabled = MutableStateFlow(true)
    val touchPassThroughEnabled: StateFlow<Boolean> = _touchPassThroughEnabled.asStateFlow()

    /** Live status confirming Shizuku shell applied block_untrusted_touches=0. */
    private val _touchPassThroughActive = MutableStateFlow(false)
    val touchPassThroughActive: StateFlow<Boolean> = _touchPassThroughActive.asStateFlow()

    fun setOverlayRunning(running: Boolean) { _overlayRunning.value = running }
    fun setMappingEnabled(enabled: Boolean) { _mappingEnabled.value = enabled }
    fun setActiveScheme(scheme: KeymapScheme?) { _activeScheme.value = scheme }
    fun setMacros(list: List<MacroRecord>) { _macros.value = list }
    fun setForegroundPackage(pkg: String?) { _foregroundPackage.value = pkg }
    fun setAimLocked(locked: Boolean) { _aimLocked.value = locked }
    fun setLastDispatchedAction(label: String?) { _lastDispatchedAction.value = label }
    fun setShizukuState(running: Boolean, granted: Boolean) {
        _shizukuRunning.value = running
        _shizukuGranted.value = granted
    }
    fun setReaderState(active: Boolean, eventCount: Long = _readerEventCount.value) {
        _readerActive.value = active
        _readerEventCount.value = eventCount
    }
    fun setEngineError(error: String?) { _engineError.value = error }
    fun setOtgMouseConnected(connected: Boolean) { _otgMouseConnected.value = connected }
    fun setCursorSpeed(speed: Float) { _cursorSpeed.value = speed.coerceIn(0.6f, 3.5f) }
    fun setAimSensX(sens: Float) { _aimSensX.value = sens.coerceIn(0.2f, 4.0f) }
    fun setAimSensY(sens: Float) { _aimSensY.value = sens.coerceIn(0.2f, 4.0f) }
    fun setMouseAccel(accel: Int) { _mouseAccel.value = accel.coerceIn(0, 10) }
    fun setAdsSensMultiplier(mult: Float) { _adsSensMultiplier.value = mult.coerceIn(0.25f, 1.5f) }
    fun setTouchPassThroughEnabled(enabled: Boolean) { _touchPassThroughEnabled.value = enabled }
    fun setTouchPassThroughActive(active: Boolean) { _touchPassThroughActive.value = active }
}
