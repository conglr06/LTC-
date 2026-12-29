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
import rikka.shizuku.SystemServiceHelper
import java.lang.reflect.Method

/**
 * Sole cross-app touch injector powered by Shizuku (shell uid=2000).
 * Injects low-latency MotionEvents directly via IInputManager.injectInputEvent without AccessibilityService.
 */
object ShizukuInputEngine {

    private const val TAG = "ShizukuInputEngine"
    const val REQ_CODE_SHIZUKU = 4109

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var iInputManager: Any? = null

    @Volatile
    private var injectMethod: Method? = null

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
        KeyMapRuntimeBus.setShizukuState(running = false, granted = false)
    }

    private val permissionResultListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == REQ_CODE_SHIZUKU) {
            val granted = grantResult == PackageManager.PERMISSION_GRANTED
            KeyMapRuntimeBus.setShizukuState(running = isBinderAlive(), granted = granted)
            if (granted) ensureInputManager()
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
        if (granted) ensureInputManager()
    }

    /** Returns true if a permission dialog was launched, false if Shizuku daemon is not running. */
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

    private fun ensureInputManager(): Boolean {
        if (iInputManager != null && injectMethod != null) return true
        if (!isReady()) return false
        return runCatching {
            val rawBinder: IBinder = SystemServiceHelper.getSystemService("input") ?: return false
            val wrapped = ShizukuBinderWrapper(rawBinder)
            val stubClass = Class.forName("android.hardware.input.IInputManager\$Stub")
            val asInterface = stubClass.getMethod("asInterface", IBinder::class.java)
            val service = asInterface.invoke(null, wrapped) ?: return false
            val method = service.javaClass.getMethod(
                "injectInputEvent",
                InputEvent::class.java,
                Int::class.javaPrimitiveType
            )
            iInputManager = service
            injectMethod = method
            true
        }.onFailure {
            Log.w(TAG, "Failed binding IInputManager through Shizuku", it)
        }.getOrDefault(false)
    }

    private fun injectMotionEvent(action: Int, x: Float, y: Float, downTime: Long): Boolean {
        if (!ensureInputManager()) return false
        return runCatching {
            val now = SystemClock.uptimeMillis()
            val event = MotionEvent.obtain(downTime, now, action, x, y, 0).apply {
                source = InputDevice.SOURCE_TOUCHSCREEN
            }
            val result = injectMethod?.invoke(iInputManager, event, 0) as? Boolean ?: false
            event.recycle()
            result
        }.onFailure {
            Log.w(TAG, "injectInputEvent error", it)
        }.getOrDefault(false)
    }

    fun tryInjectTap(px: Float, py: Float, durationMs: Long = 40L): Boolean {
        if (!ensureInputManager()) return false
        val downTime = SystemClock.uptimeMillis()
        if (!injectMotionEvent(MotionEvent.ACTION_DOWN, px, py, downTime)) return false
        scope.launch {
            delay(durationMs.coerceIn(15L, 400L))
            injectMotionEvent(MotionEvent.ACTION_UP, px, py, downTime)
        }
        return true
    }

    fun tryInjectSwipe(
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        durationMs: Long = 160L
    ): Boolean {
        if (!ensureInputManager()) return false
        val downTime = SystemClock.uptimeMillis()
        if (!injectMotionEvent(MotionEvent.ACTION_DOWN, x1, y1, downTime)) return false
        scope.launch {
            val steps = (durationMs / 16L).toInt().coerceIn(4, 24)
            val stepDelay = (durationMs / steps).coerceAtLeast(8L)
            for (i in 1..steps) {
                val t = i.toFloat() / steps.toFloat()
                val cx = x1 + (x2 - x1) * t
                val cy = y1 + (y2 - y1) * t
                injectMotionEvent(MotionEvent.ACTION_MOVE, cx, cy, downTime)
                delay(stepDelay)
            }
            injectMotionEvent(MotionEvent.ACTION_UP, x2, y2, downTime)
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
                        MacroStepType.TAP -> tryInjectTap(sx, sy, step.durationMs.coerceIn(20L, 400L))
                        MacroStepType.SWIPE -> {
                            val ex = w * (step.endX / 100f)
                            val ey = h * (step.endY / 100f)
                            tryInjectSwipe(sx, sy, ex, ey, step.durationMs.coerceIn(40L, 800L))
                        }
                        MacroStepType.WAIT -> Unit
                        MacroStepType.KEY -> if (step.x > 0f || step.y > 0f) {
                            tryInjectTap(sx, sy, 45L)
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
