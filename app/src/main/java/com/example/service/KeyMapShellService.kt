package com.example.service

import android.content.Context
import android.os.IBinder
import android.os.Process
import android.util.Log
import android.view.InputEvent
import android.view.MotionEvent
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.InputStreamReader
import java.lang.reflect.Method
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.system.exitProcess

/**
 * Privileged Shizuku UserService (runs as shell uid=2000).
 * Reads hardware OTG keyboard/mouse/gamepad directly from /dev/input/event* binary nodes
 * (zero pipe buffering, <1ms latency), falling back to `/system/bin/getevent -l` if needed,
 * and injects multi-touch MotionEvents directly via IInputManager.injectInputEvent.
 */
class KeyMapShellService : IKeyMapShellService.Stub {

    @Suppress("unused")
    constructor(context: Context?) : super()

    @Suppress("unused")
    constructor() : super()

    private val running = AtomicBoolean(false)
    private val threads = CopyOnWriteArrayList<Thread>()

    @Volatile
    private var callback: IKeyMapInputCallback? = null

    @Volatile
    private var iInputManager: Any? = null

    @Volatile
    private var injectMethod: Method? = null

    @Volatile
    private var injectParamCount: Int = 2

    @Volatile
    private var geteventProcess: java.lang.Process? = null

    @Volatile
    private var openedDeviceCount: Int = 0

    @Volatile
    private var readerMode: String = "Chưa chạy"

    @Volatile
    private var lastError: String = ""

    private val is64Bit: Boolean = run {
        val arch = System.getProperty("os.arch").orEmpty().lowercase()
        arch.contains("64")
    }

    override fun registerCallback(cb: IKeyMapInputCallback?) {
        callback = cb
        notifyStatus()
    }

    private val activeStreams = java.util.concurrent.ConcurrentHashMap<String, FileInputStream>()
    private val allowedGeteventPaths = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    @Volatile
    private var hotplugThread: Thread? = null

    @Volatile
    private var lastOtgNames: String = ""

    override fun startReader() {
        if (running.getAndSet(true)) {
            notifyStatus()
            return
        }
        lastError = ""
        openedDeviceCount = 0
        lastOtgNames = ""
        activeStreams.clear()
        allowedGeteventPaths.clear()

        val initial = scanExternalOtgEventFiles()
        var started = 0
        for ((file, devLabel) in initial) {
            if (openAndStartBinaryReader(file, devLabel)) started++
        }

        if (started > 0 || canListReadableEventNodes()) {
            readerMode = if (started > 0) "OTG USB trực tiếp ($started cổng)" else "Chờ cắm cáp OTG USB…"
            openedDeviceCount = started
            notifyStatus()
            startHotplugWatcher()
        } else {
            // Fallback: run /system/bin/getevent -l inside uid=2000 shell with strict USB OTG allowlist
            readerMode = "getevent -l (chỉ OTG USB)"
            val t = Thread({ runGeteventFallback() }, "km-getevent").apply {
                isDaemon = true
                start()
            }
            threads.add(t)
        }
    }

    private fun canListReadableEventNodes(): Boolean = runCatching {
        File("/dev/input").listFiles()?.any { it.name.startsWith("event") && it.canRead() } == true
    }.getOrDefault(false)

    private fun startHotplugWatcher() {
        hotplugThread = Thread({
            while (running.get()) {
                runCatching {
                    val found = scanExternalOtgEventFiles()
                    val foundNames = found.map { it.first.name }.toSet()
                    // Drop unplugged devices
                    val toRemove = activeStreams.keys.filter { it !in foundNames }
                    for (name in toRemove) {
                        runCatching { activeStreams.remove(name)?.close() }
                    }
                    // Open newly plugged external USB OTG devices
                    for ((file, label) in found) {
                        if (!activeStreams.containsKey(file.name)) {
                            openAndStartBinaryReader(file, label)
                        }
                    }
                    val count = activeStreams.size
                    val namesSummary = found.map { it.second }.distinct().take(2).joinToString(" + ")
                    if (count != openedDeviceCount || namesSummary != lastOtgNames) {
                        openedDeviceCount = count
                        lastOtgNames = namesSummary
                        readerMode = if (count > 0) {
                            "OTG ngoài ($count cổng: $namesSummary)"
                        } else {
                            "Chờ cắm cáp OTG USB…"
                        }
                        notifyStatus()
                    }
                }
                runCatching { Thread.sleep(1500L) }
            }
        }, "km-otg-watch").apply {
            isDaemon = true
            start()
        }
    }

    private fun openAndStartBinaryReader(file: File, devLabel: String): Boolean {
        val stream = runCatching { FileInputStream(file) }.getOrNull() ?: return false
        activeStreams[file.name] = stream
        allowedGeteventPaths.add(file.absolutePath)
        val t = Thread({ readBinaryEventStream(file.name, stream) }, "km-ev-${file.name}").apply {
            isDaemon = true
            priority = Thread.MAX_PRIORITY - 1
            start()
        }
        threads.add(t)
        openedDeviceCount = activeStreams.size
        if (lastOtgNames.isBlank()) lastOtgNames = devLabel
        return true
    }

    /**
     * Strictly discovers ONLY genuine external USB OTG input event nodes (mouse/keyboard/gamepad).
     * Rejects internal touchscreen, power/volume buttons, fingerprint, headset jack, sensors,
     * Bluetooth, and all virtual/uinput devices.
     */
    private fun scanExternalOtgEventFiles(): List<Pair<File, String>> {
        val result = ArrayList<Pair<File, String>>()
        val files = runCatching {
            File("/dev/input").listFiles()
                ?.filter { it.name.startsWith("event") && it.canRead() }
                ?.sortedBy { it.name }
                .orEmpty()
        }.getOrDefault(emptyList())

        for (file in files) {
            val label = checkExternalUsbOtgDevice(file.name) ?: continue
            result.add(file to label)
        }
        return result
    }

    private fun checkExternalUsbOtgDevice(eventName: String): String? {
        val sysBase = File("/sys/class/input/$eventName/device")
        val busType = runCatching { File(sysBase, "id/bustype").readText().trim().lowercase() }.getOrNull()
        val devName = runCatching { File(sysBase, "name").readText().trim() }.getOrNull().orEmpty()
        val phys = runCatching { File(sysBase, "phys").readText().trim().lowercase() }.getOrNull().orEmpty()
        val canonical = runCatching { sysBase.canonicalPath.lowercase() }.getOrNull().orEmpty()

        // Must NOT be virtual / uinput / internal phone hardware
        if (canonical.contains("/virtual/") || canonical.contains("/uinput")) return null
        val lowerName = devName.lowercase()
        val isBlockedInternal = BLOCKED_INTERNAL_KEYWORDS.any { lowerName.contains(it) }
        if (isBlockedInternal) return null

        // Strictly accept ONLY BUS_USB ("0003") external OTG hardware (wired USB / USB hub / 2.4GHz USB dongle)
        if (busType != null) {
            if (busType != "0003") return null
            return devName.ifBlank { "USB OTG" }
        }

        // If bustype unreadable, require explicit USB path/phys signature — never allow unknown internal nodes
        if (canonical.contains("/usb") || phys.startsWith("usb-")) {
            return devName.ifBlank { "USB OTG" }
        }
        return null
    }

    private fun readBinaryEventStream(devName: String, stream: FileInputStream) {
        val eventSize = if (is64Bit) 24 else 16
        val bufBytes = ByteArray(eventSize * 16)
        val bb = ByteBuffer.wrap(bufBytes).order(ByteOrder.LITTLE_ENDIAN)
        var pendingDx = 0
        var pendingDy = 0
        var pendingWheel = 0

        try {
            stream.use { fis ->
                while (running.get()) {
                    val read = fis.read(bufBytes)
                    if (read <= 0) break
                    val count = read / eventSize
                    for (i in 0 until count) {
                        val offset = i * eventSize
                        val typeOffset = offset + (if (is64Bit) 16 else 8)
                        val type = bb.getShort(typeOffset).toInt() and 0xFFFF
                        val code = bb.getShort(typeOffset + 2).toInt() and 0xFFFF
                        val value = bb.getInt(typeOffset + 4)

                        when (type) {
                            EV_KEY -> {
                                if (value == 2) continue // Ignore repeat
                                val isDown = value == 1
                                val label = linuxCodeToLabel(code) ?: continue
                                runCatching { callback?.onKeyEvent(label, isDown) }
                            }
                            EV_REL -> {
                                when (code) {
                                    REL_X -> pendingDx += value
                                    REL_Y -> pendingDy += value
                                    REL_WHEEL -> pendingWheel += value
                                }
                            }
                            EV_SYN -> {
                                if (code == SYN_REPORT) {
                                    if (pendingDx != 0 || pendingDy != 0) {
                                        val dx = pendingDx
                                        val dy = pendingDy
                                        pendingDx = 0
                                        pendingDy = 0
                                        runCatching { callback?.onMouseDelta(dx, dy) }
                                    }
                                    if (pendingWheel != 0) {
                                        val w = pendingWheel
                                        pendingWheel = 0
                                        runCatching { callback?.onMouseWheel(w) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } catch (t: Throwable) {
            if (running.get()) {
                lastError = "$devName: ${t.javaClass.simpleName}"
                Log.w(TAG, "Event stream $devName ended", t)
            }
        } finally {
            activeStreams.remove(devName)
            allowedGeteventPaths.remove("/dev/input/$devName")
            openedDeviceCount = activeStreams.size
            if (running.get()) notifyStatus()
        }
    }

    /** Parses `getevent -p` (uid=2000) to build strict external USB OTG allowlist. */
    private fun refreshGeteventOtgAllowlist() {
        val found = HashSet<String>()
        runCatching {
            val proc = Runtime.getRuntime().exec(arrayOf("/system/bin/getevent", "-p"))
            var curPath: String? = null
            var curName = ""
            var curBus = ""
            var curLoc = ""
            fun flushCurrent() {
                val p = curPath ?: return
                val lowerName = curName.lowercase()
                val blocked = BLOCKED_INTERNAL_KEYWORDS.any { lowerName.contains(it) }
                val isUsb = curBus == "0003" || curLoc.lowercase().startsWith("usb-")
                if (!blocked && isUsb) {
                    found.add(p)
                }
            }
            BufferedReader(InputStreamReader(proc.inputStream)).use { br ->
                while (true) {
                    val line = br.readLine() ?: break
                    val t = line.trim()
                    when {
                        t.startsWith("add device ") -> {
                            flushCurrent()
                            curPath = t.substringAfter(':').trim()
                            curName = ""
                            curBus = ""
                            curLoc = ""
                        }
                        t.startsWith("bus:") -> curBus = t.substringAfter("bus:").trim().split(' ').firstOrNull().orEmpty().lowercase()
                        t.startsWith("name:") -> curName = t.substringAfter("name:").trim().trim('"')
                        t.startsWith("location:") -> curLoc = t.substringAfter("location:").trim().trim('"')
                    }
                }
            }
            flushCurrent()
            proc.destroy()
        }
        allowedGeteventPaths.clear()
        allowedGeteventPaths.addAll(found)
        openedDeviceCount = found.size
    }

    private fun runGeteventFallback() {
        try {
            refreshGeteventOtgAllowlist()
            val watcher = Thread({
                while (running.get()) {
                    runCatching { Thread.sleep(2000L) }
                    if (running.get()) {
                        refreshGeteventOtgAllowlist()
                        notifyStatus()
                    }
                }
            }, "km-ge-watch").apply { isDaemon = true; start() }
            threads.add(watcher)

            val proc = Runtime.getRuntime().exec(arrayOf("/system/bin/getevent", "-l"))
            geteventProcess = proc
            notifyStatus()

            val errThread = Thread {
                runCatching {
                    BufferedReader(InputStreamReader(proc.errorStream)).use { er ->
                        while (running.get()) {
                            val line = er.readLine() ?: break
                            if (line.contains("denied", true) || line.contains("error", true)) {
                                lastError = line
                                notifyStatus()
                            }
                        }
                    }
                }
            }.apply { isDaemon = true; start() }

            var pendingDx = 0
            var pendingDy = 0
            var pendingWheel = 0
            val wsRegex = Regex("\\s+")

            BufferedReader(InputStreamReader(proc.inputStream), 4096).use { reader ->
                while (running.get()) {
                    val raw = reader.readLine() ?: break
                    val trimmed = raw.trim()
                    if (trimmed.isEmpty()) continue
                    val colon = trimmed.indexOf(':')
                    if (colon < 0) continue
                    val devPath = trimmed.substring(0, colon).trim()
                    // STRICT OTG ONLY: reject every event not coming from an external USB OTG device
                    if (!allowedGeteventPaths.contains(devPath)) continue

                    val payload = trimmed.substring(colon + 1).trim()
                    val parts = payload.split(wsRegex)
                    if (parts.size < 3) continue
                    val type = parts[0]
                    val code = parts[1]
                    val value = parts[2]
                    when (type) {
                        "EV_KEY" -> {
                            val isDown = when (value) {
                                "DOWN", "1" -> true
                                "UP", "0" -> false
                                else -> continue
                            }
                            val label = linuxNameToLabel(code) ?: continue
                            runCatching { callback?.onKeyEvent(label, isDown) }
                        }
                        "EV_REL" -> {
                            val delta = value.removePrefix("0x").toLongOrNull(16)?.toInt() ?: continue
                            when (code) {
                                "REL_X" -> pendingDx += delta
                                "REL_Y" -> pendingDy += delta
                                "REL_WHEEL" -> pendingWheel += delta
                            }
                        }
                        "EV_SYN" -> if (code == "SYN_REPORT") {
                            if (pendingDx != 0 || pendingDy != 0) {
                                val dx = pendingDx; val dy = pendingDy
                                pendingDx = 0; pendingDy = 0
                                runCatching { callback?.onMouseDelta(dx, dy) }
                            }
                            if (pendingWheel != 0) {
                                val w = pendingWheel; pendingWheel = 0
                                runCatching { callback?.onMouseWheel(w) }
                            }
                        }
                    }
                }
            }
            errThread.interrupt()
        } catch (t: Throwable) {
            lastError = "getevent lỗi: ${t.message ?: t.javaClass.simpleName}"
            openedDeviceCount = 0
            notifyStatus()
        } finally {
            runCatching { geteventProcess?.destroy() }
            geteventProcess = null
        }
    }

    override fun stopReader() {
        running.set(false)
        hotplugThread?.interrupt()
        hotplugThread = null
        activeStreams.values.forEach { runCatching { it.close() } }
        activeStreams.clear()
        allowedGeteventPaths.clear()
        runCatching { geteventProcess?.destroy() }
        geteventProcess = null
        threads.forEach { runCatching { it.interrupt() } }
        threads.clear()
        openedDeviceCount = 0
        notifyStatus()
    }

    private fun ensureInputManager(): Boolean {
        if (iInputManager != null && injectMethod != null) return true
        return runCatching {
            val sm = Class.forName("android.os.ServiceManager")
            val getService = sm.getMethod("getService", String::class.java)
            val rawBinder = getService.invoke(null, "input") as? IBinder
                ?: throw IllegalStateException("ServiceManager input null")
            val stubClass = Class.forName("android.hardware.input.IInputManager\$Stub")
            val asInterface = stubClass.getMethod("asInterface", IBinder::class.java)
            val service = asInterface.invoke(null, rawBinder)
                ?: throw IllegalStateException("IInputManager null")

            val method2 = runCatching {
                service.javaClass.getMethod("injectInputEvent", InputEvent::class.java, Int::class.javaPrimitiveType)
            }.getOrNull()
            if (method2 != null) {
                injectMethod = method2
                injectParamCount = 2
            } else {
                injectMethod = service.javaClass.getMethod(
                    "injectInputEvent",
                    InputEvent::class.java,
                    Int::class.javaPrimitiveType,
                    Int::class.javaPrimitiveType
                )
                injectParamCount = 3
            }
            iInputManager = service
            true
        }.onFailure {
            lastError = "IInputManager: ${it.javaClass.simpleName}"
        }.getOrDefault(false)
    }

    override fun injectMotion(event: MotionEvent?): Boolean {
        if (event == null || !ensureInputManager()) return false
        return runCatching {
            val res = if (injectParamCount == 2) {
                injectMethod?.invoke(iInputManager, event, 0) as? Boolean ?: false
            } else {
                injectMethod?.invoke(iInputManager, event, 0, -1) as? Boolean ?: false
            }
            if (!res) lastError = "injectInputEvent trả về false"
            res
        }.onFailure {
            lastError = "inject lỗi: ${it.javaClass.simpleName}"
        }.getOrDefault(false)
    }

    @Volatile
    private var passThroughActive: Boolean = false

    override fun setTouchPassThrough(enabled: Boolean, packageName: String?): Boolean {
        val settingVal = if (enabled) "0" else "2"
        val dcVal = if (enabled) "false" else "true"
        val okGlobal = runShellBool(arrayOf("/system/bin/settings", "put", "global", "block_untrusted_touches", settingVal))
        runShellBool(
            arrayOf(
                "/system/bin/cmd",
                "device_config",
                "put",
                "window_manager",
                "enable_untrusted_touches_blocking",
                dcVal
            )
        )
        if (enabled && !packageName.isNullOrBlank()) {
            // Restrict packageName strictly to valid Android identifier characters
            val safePkg = packageName.trim()
            if (safePkg.matches(Regex("[a-zA-Z0-9._]+"))) {
                runShellBool(arrayOf("/system/bin/appops", "set", safePkg, "SYSTEM_ALERT_WINDOW", "allow"))
            }
        }
        val actual = readUntrustedTouchesDisabled()
        passThroughActive = if (enabled) (actual || okGlobal) else !actual
        if (!passThroughActive && enabled) {
            lastError = "Chưa tắt được chặn chạm xuyên lớp phủ"
        } else if (enabled) {
            if (lastError.contains("chặn chạm xuyên")) lastError = ""
        }
        notifyStatus()
        return passThroughActive
    }

    override fun isTouchPassThroughEnabled(): Boolean {
        val actual = readUntrustedTouchesDisabled()
        passThroughActive = actual
        return actual
    }

    private fun readUntrustedTouchesDisabled(): Boolean {
        return runCatching {
            val proc = Runtime.getRuntime().exec(arrayOf("/system/bin/settings", "get", "global", "block_untrusted_touches"))
            val out = BufferedReader(InputStreamReader(proc.inputStream)).use { it.readLine()?.trim() }.orEmpty()
            proc.waitFor()
            out == "0"
        }.getOrDefault(false)
    }

    private fun runShellBool(cmd: Array<String>): Boolean {
        return runCatching {
            val proc = Runtime.getRuntime().exec(cmd)
            proc.waitFor() == 0
        }.getOrDefault(false)
    }

    override fun getDiagnostics(): String {
        val pt = if (passThroughActive) "xuyên=BẬT" else "xuyên=TẮT"
        return "UID=${Process.myUid()} • $readerMode • mở=$openedDeviceCount • $pt" +
            if (lastError.isNotBlank()) " • $lastError" else ""
    }

    override fun destroy() {
        stopReader()
        exitProcess(0)
    }

    private fun notifyStatus() {
        runCatching { callback?.onStatusChanged(running.get() && openedDeviceCount > 0, openedDeviceCount, lastError) }
    }

    private fun linuxCodeToLabel(code: Int): String? = when (code) {
        1 -> "ESC"
        2 -> "1"; 3 -> "2"; 4 -> "3"; 5 -> "4"; 6 -> "5"; 7 -> "6"; 8 -> "7"; 9 -> "8"; 10 -> "9"; 11 -> "0"
        14 -> "BS"; 15 -> "TAB"
        16 -> "Q"; 17 -> "W"; 18 -> "E"; 19 -> "R"; 20 -> "T"; 21 -> "Y"; 22 -> "U"; 23 -> "I"; 24 -> "O"; 25 -> "P"
        28, 96 -> "ENTER"
        29, 97 -> "CTRL"
        30 -> "A"; 31 -> "S"; 32 -> "D"; 33 -> "F"; 34 -> "G"; 35 -> "H"; 36 -> "J"; 37 -> "K"; 38 -> "L"
        41 -> "`"
        42, 54 -> "SHIFT"
        44 -> "Z"; 45 -> "X"; 46 -> "C"; 47 -> "V"; 48 -> "B"; 49 -> "N"; 50 -> "M"
        56, 100 -> "ALT"
        57 -> "SPACE"
        59 -> "F1"; 60 -> "F2"; 61 -> "F3"; 62 -> "F4"; 63 -> "F5"; 64 -> "F6"
        65 -> "F7"; 66 -> "F8"; 67 -> "F9"; 68 -> "F10"; 87 -> "F11"; 88 -> "F12"
        103 -> "UP"; 105 -> "LEFT"; 106 -> "RIGHT"; 108 -> "DOWN"
        272 -> "LMB"; 273 -> "RMB"; 274 -> "MMB"; 275 -> "M4"; 276 -> "M5"
        304 -> "PAD_A"; 305 -> "PAD_B"; 307 -> "PAD_X"; 308 -> "PAD_Y"
        310 -> "L1"; 311 -> "R1"; 312 -> "L2"; 313 -> "R2"
        314 -> "SELECT"; 315 -> "START"; 317 -> "L3"; 318 -> "R3"
        else -> null
    }

    private fun linuxNameToLabel(code: String): String? {
        if (code.startsWith("KEY_") && code.length == 5) {
            val ch = code[4]
            if (ch in 'A'..'Z' || ch in '0'..'9') return ch.toString()
        }
        return when (code) {
            "KEY_F1" -> "F1"; "KEY_F2" -> "F2"; "KEY_F3" -> "F3"; "KEY_F4" -> "F4"
            "KEY_F5" -> "F5"; "KEY_F6" -> "F6"; "KEY_F7" -> "F7"; "KEY_F8" -> "F8"
            "KEY_F9" -> "F9"; "KEY_F10" -> "F10"; "KEY_F11" -> "F11"; "KEY_F12" -> "F12"
            "KEY_SPACE" -> "SPACE"; "KEY_ENTER", "KEY_KPENTER" -> "ENTER"
            "KEY_TAB" -> "TAB"; "KEY_ESC" -> "ESC"; "KEY_BACKSPACE" -> "BS"
            "KEY_LEFTSHIFT", "KEY_RIGHTSHIFT" -> "SHIFT"
            "KEY_LEFTCTRL", "KEY_RIGHTCTRL" -> "CTRL"
            "KEY_LEFTALT", "KEY_RIGHTALT" -> "ALT"
            "KEY_GRAVE" -> "`"
            "KEY_UP" -> "UP"; "KEY_DOWN" -> "DOWN"; "KEY_LEFT" -> "LEFT"; "KEY_RIGHT" -> "RIGHT"
            "BTN_LEFT", "BTN_MOUSE" -> "LMB"; "BTN_RIGHT" -> "RMB"; "BTN_MIDDLE" -> "MMB"
            "BTN_SIDE", "BTN_BACK" -> "M4"; "BTN_EXTRA", "BTN_FORWARD" -> "M5"
            "BTN_SOUTH", "BTN_A" -> "PAD_A"; "BTN_EAST", "BTN_B" -> "PAD_B"
            "BTN_NORTH", "BTN_Y" -> "PAD_Y"; "BTN_WEST", "BTN_X" -> "PAD_X"
            "BTN_TL" -> "L1"; "BTN_TR" -> "R1"; "BTN_TL2" -> "L2"; "BTN_TR2" -> "R2"
            "BTN_THUMBL" -> "L3"; "BTN_THUMBR" -> "R3"; "BTN_SELECT" -> "SELECT"; "BTN_START" -> "START"
            else -> null
        }
    }

    companion object {
        private const val TAG = "KeyMapShellService"
        private const val EV_SYN = 0
        private const val EV_KEY = 1
        private const val EV_REL = 2
        private const val SYN_REPORT = 0
        private const val REL_X = 0
        private const val REL_Y = 1
        private const val REL_WHEEL = 8
        private val BLOCKED_INTERNAL_KEYWORDS = listOf(
            "virtual", "uinput", "touch", "goodix", "fts", "synaptics", "fingerprint",
            "fpc", "gpio", "qpnp", "pon", "power", "hall", "headset", "jack", "sensor", "accel"
        )
    }
}
