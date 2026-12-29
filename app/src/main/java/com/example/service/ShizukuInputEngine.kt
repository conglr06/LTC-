package com.example.service

import android.content.pm.PackageManager
import android.os.IBinder
import android.os.SystemClock
import android.util.Log
import android.view.InputDevice
import android.view.InputEvent
import android.view.MotionEvent
import com.example.model.MacroRecord
import com.example.model.MacroStepType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuBinderWrapper
import rikka.shizuku.ShizukuRemoteProcess
import rikka.shizuku.SystemServiceHelper
import java.lang.reflect.Method

/**
 * Multi-touch cross-app touch injector and shell process bridge powered by Shizuku (uid=2000).
 * Dynamically tracks active virtual fingers without an artificial app-side cap
 * (simultaneous touch capacity depends on the device's Android kernel / touchscreen).
 */
object ShizukuInputEngine {

    private const val TAG = "ShizukuInputEngine"
    const val REQ_CODE_SHIZUKU = 4109

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val pointerLock = Any()

    // Active simultaneous virtual fingers keyed by logical pointerId (allocated dynamically)
    private val activePointers = LinkedHashMap<Int, Pair<Float, Float>>()
    private var gestureDownTime: Long = 0L

    @Volatile
    private var iInputManager: Any? = null

    @Volatile
    private var injectMethod: Method? = null

    @Volatile
    private var injectParamCount: Int = 2

    @Volatile
    private var newProcessMethod: Method? = null

    @Volatile
    private var listenersRegistered = false

    @Volatile
    private var macroJob: Job? = null

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        refreshState()
        ensureInputManager()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        iInputManager = null
        injectMethod = null
        synchronized(pointerLock) { activePointers.clear() }
        KeyMapRuntimeBus.setShizukuState(running = false, granted = false)
        KeyMapRuntimeBus.setEngineError("Shizuku đã ngắt kết nối")
    }

    private val permissionResultListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == REQ_CODE_SHIZUKU) {
            val granted = grantResult == PackageManager.PERMISSION_GRANTED
            KeyMapRuntimeBus.setShizukuState(running = isBinderAlive(), granted = granted)
            if (granted) {
                KeyMapRuntimeBus.setEngineError(null)
                ensureInputManager()
            } else {
                KeyMapRuntimeBus.setEngineError("Bạn chưa cấp quyền Shizuku")
            }
        }
    }

    fun init() {
        if (!listenersRegistered) {
            listenersRegistered = true
            runCatching {
                Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
                Shizuku.addBinderDeadListener(binderDeadListener)
                Shizuku.addRequestPermissionResultListener(permissionResultListener)
            }.onFailure {
                Log.w(TAG, "Shizuku listener init failed", it)
            }
        }
        refreshState()
    }

    fun isBinderAlive(): Boolean = runCatching { Shizuku.pingBinder() }.getOrDefault(false)

    fun isPermissionGranted(): Boolean {
        if (!isBinderAlive()) return false
        return runCatching {
            if (Shizuku.isPreV11()) false
            else Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
    }

    fun isReady(): Boolean = isBinderAlive() && isPermissionGranted()

    fun refreshState() {
        val alive = isBinderAlive()
        val granted = alive && isPermissionGranted()
        KeyMapRuntimeBus.setShizukuState(running = alive, granted = granted)
        if (granted) {
            ensureInputManager()
        } else if (!alive) {
            KeyMapRuntimeBus.setEngineError("Shizuku chưa chạy")
        }
    }

    /** Returns true if a permission dialog was launched or already granted, false if Shizuku daemon is offline. */
    fun requestPermission(): Boolean {
        if (!isBinderAlive()) {
            refreshState()
            return false
        }
        if (isPermissionGranted()) {
            ensureInputManager()
            return true
        }
        return runCatching {
            Shizuku.requestPermission(REQ_CODE_SHIZUKU)
            true
        }.getOrDefault(false)
    }

    /** Runs a shell command through Shizuku (uid=2000) via Shizuku 13.1.5 reflection. */
    fun runShellCommand(command: Array<String>): ShizukuRemoteProcess? {
        if (!isReady()) return null
        return runCatching {
            val method = newProcessMethod ?: Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            ).apply {
                isAccessible = true
                newProcessMethod = this
            }
            method.invoke(null, command, null, null) as? ShizukuRemoteProcess
        }.onFailure {
            Log.w(TAG, "Shizuku.newProcess failed", it)
            KeyMapRuntimeBus.setEngineError("Không mở được shell Shizuku: ${it.message}")
        }.getOrNull()
    }

    private fun ensureInputManager(): Boolean {
        if (iInputManager != null && injectMethod != null) return true
        if (!isReady()) return false
        return runCatching {
            val rawBinder: IBinder = SystemServiceHelper.getSystemService("input")
                ?: throw IllegalStateException("input service null")
            val wrapped = ShizukuBinderWrapper(rawBinder)
            val stubClass = Class.forName("android.hardware.input.IInputManager\$Stub")
            val asInterface = stubClass.getMethod("asInterface", IBinder::class.java)
            val service = asInterface.invoke(null, wrapped)
                ?: throw IllegalStateException("IInputManager.asInterface returned null")

            // Support standard 2-arg (InputEvent, int) and OEM 3-arg (InputEvent, int, int)
            val method2 = runCatching {
                service.javaClass.getMethod(
                    "injectInputEvent",
                    InputEvent::class.java,
                    Int::class.javaPrimitiveType
                )
            }.getOrNull()
            if (method2 != null) {
                injectMethod = method2
                injectParamCount = 2
            } else {
                val method3 = service.javaClass.getMethod(
                    "injectInputEvent",
                    InputEvent::class.java,
                    Int::class.javaPrimitiveType,
                    Int::class.javaPrimitiveType
                )
                injectMethod = method3
                injectParamCount = 3
            }
            iInputManager = service
            KeyMapRuntimeBus.setEngineError(null)
            true
        }.onFailure {
            Log.w(TAG, "Failed binding IInputManager through Shizuku", it)
            KeyMapRuntimeBus.setEngineError("Lỗi kết nối cảm ứng: ${it.message}")
        }.getOrDefault(false)
    }

    private fun dispatchMotion(action: Int, downTime: Long, snapshot: List<Pair<Int, Pair<Float, Float>>>): Boolean {
        if (snapshot.isEmpty()) return false
        return runCatching {
            val count = snapshot.size
            val props = Array(count) { i ->
                MotionEvent.PointerProperties().apply {
                    id = snapshot[i].first
                    toolType = MotionEvent.TOOL_TYPE_FINGER
                }
            }
            val coords = Array(count) { i ->
                val (px, py) = snapshot[i].second
                MotionEvent.PointerCoords().apply {
                    x = px
                    y = py
                    pressure = 1.0f
                    size = 0.05f
                }
            }
            val now = SystemClock.uptimeMillis()
            val event = MotionEvent.obtain(
                downTime,
                now,
                action,
                count,
                props,
                coords,
                0, // metaState
                0, // buttonState
                1f, // xPrecision
                1f, // yPrecision
                0, // deviceId
                0, // edgeFlags
                InputDevice.SOURCE_TOUCHSCREEN,
                0 // flags
            )
            // Primary path: official Shizuku UserService running as uid=2000 shell
            val svcResult = ShizukuUserServiceClient.injectMotion(event)
            val res = if (svcResult != null) {
                svcResult
            } else if (ensureInputManager()) {
                // Backup path: ShizukuBinderWrapper reflection
                if (injectParamCount == 2) {
                    injectMethod?.invoke(iInputManager, event, 0) as? Boolean ?: false
                } else {
                    injectMethod?.invoke(iInputManager, event, 0, -1) as? Boolean ?: false
                }
            } else {
                false
            }
            event.recycle()
            if (!res) {
                KeyMapRuntimeBus.setEngineError("Hệ thống từ chối bơm chạm (injectInputEvent=false)")
            }
            res
        }.onFailure {
            Log.w(TAG, "injectMotion failed", it)
            KeyMapRuntimeBus.setEngineError("Lỗi bơm chạm: ${it.javaClass.simpleName}")
        }.getOrDefault(false)
    }

    /** Finds the lowest unused non-negative pointerId starting at [minId]. */
    fun nextFreePointerId(minId: Int = 5): Int = synchronized(pointerLock) {
        var candidate = minId.coerceAtLeast(0)
        while (activePointers.containsKey(candidate)) {
            candidate++
        }
        candidate
    }

    /** Multi-touch finger down for a dynamic logical pointerId. */
    fun pointerDown(pointerId: Int, px: Float, py: Float): Boolean {
        val id = pointerId.coerceAtLeast(0)
        val (action, downTime, snapshot) = synchronized(pointerLock) {
            val wasEmpty = activePointers.isEmpty()
            if (wasEmpty) {
                gestureDownTime = SystemClock.uptimeMillis()
            }
            val alreadyDown = activePointers.containsKey(id)
            activePointers[id] = px to py
            val list = activePointers.entries.map { it.key to it.value }
            val index = list.indexOfFirst { it.first == id }
            val act = when {
                alreadyDown -> MotionEvent.ACTION_MOVE
                wasEmpty -> MotionEvent.ACTION_DOWN
                else -> MotionEvent.ACTION_POINTER_DOWN or (index shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
            }
            Triple(act, gestureDownTime, list)
        }
        return dispatchMotion(action, downTime, snapshot)
    }

    /** Multi-touch finger move for an already active dynamic pointerId. */
    fun pointerMove(pointerId: Int, px: Float, py: Float): Boolean {
        val id = pointerId.coerceAtLeast(0)
        val (downTime, snapshot) = synchronized(pointerLock) {
            if (!activePointers.containsKey(id)) return false
            activePointers[id] = px to py
            gestureDownTime to activePointers.entries.map { it.key to it.value }
        }
        return dispatchMotion(MotionEvent.ACTION_MOVE, downTime, snapshot)
    }

    /** Multi-touch finger up for an active dynamic pointerId. */
    fun pointerUp(pointerId: Int): Boolean {
        val id = pointerId.coerceAtLeast(0)
        val payload = synchronized(pointerLock) {
            if (!activePointers.containsKey(id)) return false
            val listBefore = activePointers.entries.map { it.key to it.value }
            val index = listBefore.indexOfFirst { it.first == id }
            val downTime = gestureDownTime
            val action = if (listBefore.size == 1) {
                MotionEvent.ACTION_UP
            } else {
                MotionEvent.ACTION_POINTER_UP or (index shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
            }
            activePointers.remove(id)
            Triple(action, downTime, listBefore)
        }
        return dispatchMotion(payload.first, payload.second, payload.third)
    }

    /** Safely lifts every active virtual finger (e.g. when toggling F1 cursor or stopping overlay). */
    fun releaseAllPointers() {
        val ids = synchronized(pointerLock) { activePointers.keys.toList() }
        for (id in ids) {
            pointerUp(id)
        }
    }

    fun tryInjectTap(px: Float, py: Float, durationMs: Long = 40L, pointerId: Int = -1): Boolean {
        val id = if (pointerId >= 0) pointerId else nextFreePointerId(minId = 5)
        if (!pointerDown(id, px, py)) return false
        scope.launch {
            delay(durationMs.coerceIn(18L, 400L))
            pointerUp(id)
        }
        return true
    }

    fun tryInjectSwipe(
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        durationMs: Long = 160L,
        pointerId: Int = -1
    ): Boolean {
        val id = if (pointerId >= 0) pointerId else nextFreePointerId(minId = 5)
        if (!pointerDown(id, x1, y1)) return false
        scope.launch {
            val steps = (durationMs / 14L).toInt().coerceIn(4, 24)
            val stepDelay = (durationMs / steps).coerceAtLeast(8L)
            for (i in 1..steps) {
                val t = i.toFloat() / steps.toFloat()
                pointerMove(id, x1 + (x2 - x1) * t, y1 + (y2 - y1) * t)
                delay(stepDelay)
            }
            pointerUp(id)
        }
        return true
    }

    fun runMacroOnScreen(macro: MacroRecord, screenWidthPx: Float, screenHeightPx: Float): Boolean {
        if (!ensureInputManager()) return false
        macroJob?.cancel()
        val w = screenWidthPx.coerceAtLeast(1f)
        val h = screenHeightPx.coerceAtLeast(1f)
        macroJob = scope.launch {
            var loop = 0
            val maxLoops = if (macro.infiniteLoop) Int.MAX_VALUE else macro.repeatCount.coerceAtLeast(1)
            val speed = macro.speedMultiplier.coerceAtLeast(0.25f)
            while (loop < maxLoops) {
                loop++
                for (step in macro.steps) {
                    val waitMs = (step.delayMs / speed).toLong().coerceAtLeast(20L)
                    delay(waitMs)
                    val sx = w * (step.x / 100f)
                    val sy = h * (step.y / 100f)
                    when (step.type) {
                        MacroStepType.TAP -> tryInjectTap(sx, sy, step.durationMs.coerceIn(20L, 400L), pointerId = 9)
                        MacroStepType.SWIPE -> {
                            val ex = w * (step.endX / 100f)
                            val ey = h * (step.endY / 100f)
                            tryInjectSwipe(sx, sy, ex, ey, step.durationMs.coerceIn(40L, 800L), pointerId = 9)
                        }
                        MacroStepType.WAIT -> Unit
                        MacroStepType.KEY -> if (step.x > 0f || step.y > 0f) {
                            tryInjectTap(sx, sy, 45L, pointerId = 9)
                        }
                    }
                }
                if (loop < maxLoops) {
                    delay((macro.intervalMs / speed).toLong().coerceAtLeast(30L))
                }
            }
        }
        return true
    }

    fun stopMacro() {
        macroJob?.cancel()
        macroJob = null
    }
}
