package com.example.service

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import rikka.shizuku.ShizukuRemoteProcess
import java.io.BufferedReader
import java.io.InputStreamReader

/**
 * Cross-app OTG hardware keyboard, mouse, and gamepad reader powered by Shizuku `getevent -l`.
 * Runs without AccessibilityService and batches mouse REL_X/REL_Y deltas per SYN_REPORT frame.
 */
class ShizukuKeyMouseReader(
    private val onKey: (keyLabel: String, isDown: Boolean) -> Unit,
    private val onMouseDelta: (dx: Int, dy: Int) -> Unit,
    private val onMouseWheel: (delta: Int) -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var readerJob: Job? = null

    @Volatile
    private var activeProcess: ShizukuRemoteProcess? = null

    @Volatile
    private var running = false

    @Volatile
    private var eventCount = 0L

    fun start() {
        if (running) return
        running = true
        eventCount = 0L
        readerJob = scope.launch {
            while (isActive && running) {
                if (!ShizukuInputEngine.isReady()) {
                    KeyMapRuntimeBus.setReaderState(false, eventCount)
                    delay(1200L)
                    continue
                }
                val proc = ShizukuInputEngine.runShellCommand(arrayOf("/system/bin/getevent", "-l"))
                if (proc == null) {
                    KeyMapRuntimeBus.setReaderState(false, eventCount)
                    delay(1800L)
                    continue
                }
                activeProcess = proc
                KeyMapRuntimeBus.setReaderState(true, eventCount)
                KeyMapRuntimeBus.setEngineError(null)

                val errJob = launch {
                    runCatching {
                        BufferedReader(InputStreamReader(proc.errorStream)).use { errReader ->
                            while (isActive && running) {
                                val errLine = errReader.readLine() ?: break
                                if (errLine.contains("denied", ignoreCase = true) ||
                                    errLine.contains("could not open", ignoreCase = true)
                                ) {
                                    Log.w(TAG, "getevent stderr: $errLine")
                                    KeyMapRuntimeBus.setEngineError("Không đọc được OTG (/dev/input): $errLine")
                                }
                            }
                        }
                    }
                }

                try {
                    BufferedReader(InputStreamReader(proc.inputStream), 8192).use { reader ->
                        var pendingDx = 0
                        var pendingDy = 0
                        var pendingWheel = 0

                        while (isActive && running) {
                            val line = reader.readLine() ?: break
                            val trimmed = line.trim()
                            if (trimmed.isEmpty()) continue

                            // Example line:
                            // /dev/input/event4: EV_KEY       KEY_W                DOWN
                            // /dev/input/event5: EV_REL       REL_X                fffffffc
                            // /dev/input/event5: EV_SYN       SYN_REPORT           00000000
                            val colonIdx = trimmed.indexOf(':')
                            val payload = if (colonIdx >= 0) trimmed.substring(colonIdx + 1).trim() else trimmed
                            val parts = payload.split(WHITESPACE_REGEX)
                            if (parts.size < 3) continue

                            val type = parts[0]
                            val code = parts[1]
                            val value = parts[2]

                            when (type) {
                                "EV_KEY" -> {
                                    val isDown = when (value) {
                                        "DOWN", "1" -> true
                                        "UP", "0" -> false
                                        else -> continue // Ignore key auto-repeat ("REPEAT" / "2")
                                    }
                                    val mapped = mapLinuxKeyName(code)
                                    if (mapped != null) {
                                        eventCount++
                                        if (eventCount % 10L == 1L) {
                                            KeyMapRuntimeBus.setReaderState(true, eventCount)
                                        }
                                        runCatching { onKey(mapped, isDown) }
                                    }
                                }
                                "EV_REL" -> {
                                    val delta = parseSignedHexInt(value) ?: continue
                                    when (code) {
                                        "REL_X" -> pendingDx += delta
                                        "REL_Y" -> pendingDy += delta
                                        "REL_WHEEL" -> pendingWheel += delta
                                    }
                                }
                                "EV_SYN" -> {
                                    if (code == "SYN_REPORT") {
                                        if (pendingDx != 0 || pendingDy != 0) {
                                            val dx = pendingDx
                                            val dy = pendingDy
                                            pendingDx = 0
                                            pendingDy = 0
                                            eventCount++
                                            if (eventCount % 25L == 1L) {
                                                KeyMapRuntimeBus.setReaderState(true, eventCount)
                                            }
                                            runCatching { onMouseDelta(dx, dy) }
                                        }
                                        if (pendingWheel != 0) {
                                            val w = pendingWheel
                                            pendingWheel = 0
                                            runCatching { onMouseWheel(w) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } catch (t: Throwable) {
                    if (running) {
                        Log.w(TAG, "getevent stream stopped", t)
                        KeyMapRuntimeBus.setEngineError("Bộ đọc phím dừng: ${t.javaClass.simpleName}")
                    }
                } finally {
                    errJob.cancel()
                    runCatching { proc.destroy() }
                    if (activeProcess === proc) activeProcess = null
                }

                if (running) {
                    KeyMapRuntimeBus.setReaderState(false, eventCount)
                    delay(1200L)
                }
            }
            KeyMapRuntimeBus.setReaderState(false, eventCount)
        }
    }

    fun stop() {
        running = false
        readerJob?.cancel()
        readerJob = null
        runCatching { activeProcess?.destroy() }
        activeProcess = null
        KeyMapRuntimeBus.setReaderState(false, eventCount)
    }

    private fun parseSignedHexInt(raw: String): Int? {
        val cleaned = raw.removePrefix("0x").removePrefix("0X")
        return cleaned.toLongOrNull(16)?.toInt()
    }

    private fun mapLinuxKeyName(code: String): String? {
        if (code.startsWith("KEY_") && code.length == 5) {
            val ch = code[4]
            if (ch in 'A'..'Z' || ch in '0'..'9') return ch.toString()
        }
        return when (code) {
            "KEY_F1" -> "F1"
            "KEY_F2" -> "F2"
            "KEY_F3" -> "F3"
            "KEY_F4" -> "F4"
            "KEY_F5" -> "F5"
            "KEY_F6" -> "F6"
            "KEY_F7" -> "F7"
            "KEY_F8" -> "F8"
            "KEY_F9" -> "F9"
            "KEY_F10" -> "F10"
            "KEY_F11" -> "F11"
            "KEY_F12" -> "F12"
            "KEY_SPACE" -> "SPACE"
            "KEY_ENTER", "KEY_KPENTER" -> "ENTER"
            "KEY_TAB" -> "TAB"
            "KEY_ESC" -> "ESC"
            "KEY_BACKSPACE" -> "BS"
            "KEY_LEFTSHIFT", "KEY_RIGHTSHIFT" -> "SHIFT"
            "KEY_LEFTCTRL", "KEY_RIGHTCTRL" -> "CTRL"
            "KEY_LEFTALT", "KEY_RIGHTALT" -> "ALT"
            "KEY_GRAVE" -> "`"
            "KEY_UP" -> "UP"
            "KEY_DOWN" -> "DOWN"
            "KEY_LEFT" -> "LEFT"
            "KEY_RIGHT" -> "RIGHT"
            "KEY_KP0" -> "0"
            "KEY_KP1" -> "1"
            "KEY_KP2" -> "2"
            "KEY_KP3" -> "3"
            "KEY_KP4" -> "4"
            "KEY_KP5" -> "5"
            "KEY_KP6" -> "6"
            "KEY_KP7" -> "7"
            "KEY_KP8" -> "8"
            "KEY_KP9" -> "9"
            "BTN_LEFT", "BTN_MOUSE" -> "LMB"
            "BTN_RIGHT" -> "RMB"
            "BTN_MIDDLE" -> "MMB"
            "BTN_SIDE", "BTN_BACK" -> "M4"
            "BTN_EXTRA", "BTN_FORWARD" -> "M5"
            "BTN_SOUTH", "BTN_A" -> "PAD_A"
            "BTN_EAST", "BTN_B" -> "PAD_B"
            "BTN_NORTH", "BTN_Y" -> "PAD_Y"
            "BTN_WEST", "BTN_X" -> "PAD_X"
            "BTN_TL" -> "L1"
            "BTN_TR" -> "R1"
            "BTN_TL2" -> "L2"
            "BTN_TR2" -> "R2"
            "BTN_THUMBL" -> "L3"
            "BTN_THUMBR" -> "R3"
            "BTN_SELECT" -> "SELECT"
            "BTN_START" -> "START"
            else -> null
        }
    }

    companion object {
        private const val TAG = "ShizukuKeyMouseReader"
        private val WHITESPACE_REGEX = Regex("\\s+")
    }
}
