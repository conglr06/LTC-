package com.example.service

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.os.IBinder
import android.util.Log
import android.view.MotionEvent
import rikka.shizuku.Shizuku

/**
 * Client wrapper managing lifecycle of the official Shizuku UserService (KeyMapShellService).
 */
object ShizukuUserServiceClient {

    private const val TAG = "ShizukuUserSvcClient"

    @Volatile
    private var service: IKeyMapShellService? = null

    @Volatile
    private var bound = false

    @Volatile
    private var userArgs: Shizuku.UserServiceArgs? = null

    private var eventCount = 0L

    private var onKeyHandler: ((String, Boolean) -> Unit)? = null
    private var onMouseDeltaHandler: ((Int, Int) -> Unit)? = null
    private var onMouseWheelHandler: ((Int) -> Unit)? = null

    private val callbackStub = object : IKeyMapInputCallback.Stub() {
        override fun onKeyEvent(keyLabel: String?, isDown: Boolean) {
            if (keyLabel == null) return
            eventCount++
            if (eventCount % 8L == 1L) KeyMapRuntimeBus.setReaderState(true, eventCount)
            onKeyHandler?.invoke(keyLabel, isDown)
        }

        override fun onMouseDelta(dx: Int, dy: Int) {
            eventCount++
            if (eventCount % 20L == 1L) KeyMapRuntimeBus.setReaderState(true, eventCount)
            onMouseDeltaHandler?.invoke(dx, dy)
        }

        override fun onMouseWheel(delta: Int) {
            onMouseWheelHandler?.invoke(delta)
        }

        override fun onStatusChanged(active: Boolean, deviceCount: Int, lastError: String?) {
            KeyMapRuntimeBus.setReaderState(active, eventCount)
            if (!lastError.isNullOrBlank()) {
                KeyMapRuntimeBus.setEngineError(lastError)
            } else if (active) {
                KeyMapRuntimeBus.setEngineError(null)
            }
        }
    }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            if (binder == null || !binder.pingBinder()) return
            val svc = IKeyMapShellService.Stub.asInterface(binder)
            service = svc
            bound = true
            runCatching {
                svc.registerCallback(callbackStub)
                svc.startReader()
                KeyMapRuntimeBus.setEngineError(null)
                Log.i(TAG, "UserService connected: ${svc.diagnostics}")
            }.onFailure {
                Log.w(TAG, "UserService init call failed", it)
                KeyMapRuntimeBus.setEngineError("UserService lỗi khởi tạo: ${it.javaClass.simpleName}")
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            service = null
            bound = false
            KeyMapRuntimeBus.setReaderState(false, eventCount)
        }
    }

    fun isBound(): Boolean = bound && service != null

    fun bind(
        context: Context,
        onKey: (String, Boolean) -> Unit,
        onMouseDelta: (Int, Int) -> Unit,
        onMouseWheel: (Int) -> Unit
    ): Boolean {
        onKeyHandler = onKey
        onMouseDeltaHandler = onMouseDelta
        onMouseWheelHandler = onMouseWheel

        if (isBound()) {
            runCatching {
                service?.registerCallback(callbackStub)
                service?.startReader()
            }
            return true
        }
        if (!ShizukuInputEngine.isReady()) return false

        return runCatching {
            val args = Shizuku.UserServiceArgs(
                ComponentName(context.packageName, KeyMapShellService::class.java.name)
            )
                .daemon(false)
                .processNameSuffix("kmshell")
                .debuggable(false)
                .version(2)
                .tag("keymap_shell_svc")
            userArgs = args
            Shizuku.bindUserService(args, connection)
            true
        }.onFailure {
            Log.w(TAG, "bindUserService failed", it)
            KeyMapRuntimeBus.setEngineError("UserService không khởi chạy được: ${it.javaClass.simpleName}")
        }.getOrDefault(false)
    }

    fun injectMotion(event: MotionEvent): Boolean? {
        val svc = service ?: return null
        return runCatching { svc.injectMotion(event) }.getOrNull()
    }

    fun getDiagnostics(): String? = runCatching { service?.diagnostics }.getOrNull()

    fun unbind() {
        runCatching { service?.stopReader() }
        val args = userArgs
        if (args != null) {
            runCatching { Shizuku.unbindUserService(args, connection, true) }
        }
        service = null
        bound = false
        onKeyHandler = null
        onMouseDeltaHandler = null
        onMouseWheelHandler = null
        KeyMapRuntimeBus.setReaderState(false, eventCount)
    }
}
