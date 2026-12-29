package com.example.service

import com.example.model.KeymapScheme
import com.example.model.MacroRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Shared in-process state bus synchronizing MainActivity, ShizukuInputEngine,
 * and OverlayControlService without expensive IPC overhead.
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

    private val _aimLocked = MutableStateFlow(false)
    val aimLocked: StateFlow<Boolean> = _aimLocked.asStateFlow()

    private val _lastDispatchedAction = MutableStateFlow<String?>(null)
    val lastDispatchedAction: StateFlow<String?> = _lastDispatchedAction.asStateFlow()

    private val _shizukuRunning = MutableStateFlow(false)
    val shizukuRunning: StateFlow<Boolean> = _shizukuRunning.asStateFlow()

    private val _shizukuGranted = MutableStateFlow(false)
    val shizukuGranted: StateFlow<Boolean> = _shizukuGranted.asStateFlow()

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
}
