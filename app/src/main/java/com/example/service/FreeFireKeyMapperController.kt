package com.example.service

import com.example.model.ControlNode
import com.example.model.ControlType
import com.example.model.KeymapScheme
import com.example.model.SwipeDirection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.sqrt

/**
 * Real-time gameplay controller translating OTG hardware keys & mouse deltas
 * into simultaneous multi-touch pointers via ShizukuInputEngine.
 *
 * Modes toggled by F1:
 *  - Cursor Mode (aimLocked = false): custom visible mouse arrow moves freely and LMB clicks/drags at cursor.
 *  - Aim Mode (aimLocked = true): cursor hides, mouse movement pans camera infinitely, LMB fires, RMB aims/scopes.
 */
class FreeFireKeyMapperController(
    private val getScreenSize: () -> Pair<Int, Int>,
    private val isOtgMouseConnected: () -> Boolean,
    private val onCursorStateChanged: (xPx: Float, yPx: Float, aimLocked: Boolean, hasOtgMouse: Boolean) -> Unit,
    private val onModeToast: (String) -> Unit
) {
    @Volatile
    var onKeyBindCapture: ((String) -> Unit)? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val heldKeys = mutableSetOf<String>()
    private val heldNodePointers = mutableMapOf<String, Int>()
    private val repeatJobs = mutableMapOf<String, Job>()
    private var scriptJob: Job? = null

    @Volatile
    private var activeScheme: KeymapScheme? = null

    @Volatile
    private var nodesByKey: Map<String, List<ControlNode>> = emptyMap()

    @Volatile
    private var aimLocked: Boolean = false // Starts in Cursor Mode so menus work right away

    @Volatile
    private var cursorX: Float = 480f

    @Volatile
    private var cursorY: Float = 270f

    @Volatile
    private var aimPointerActive = false
    private var aimX = 0f
    private var aimY = 0f

    @Volatile
    private var freeLookHeld = false
    private var freeLookActive = false
    private var freeLookX = 0f
    private var freeLookY = 0f

    @Volatile
    private var dpadActive = false
    private var dpadCurrentNodeId: String? = null

    @Volatile
    private var cursorClickDown = false

    @Volatile
    private var adsActive = false

    private val pointerLock = Any()

    // Dedicated pointer slots (0..4) for core controls; generic keys allocate dynamically from 5+
    companion object {
        private const val PTR_DPAD = 0
        private const val PTR_AIM = 1
        private const val PTR_FIRE = 2
        private const val PTR_FREELOOK = 3
        private const val PTR_CURSOR_CLICK = 4
        private const val FIRST_GENERIC_PTR = 5
    }

    private val usedGenericPtrs = mutableSetOf<Int>()

    fun setScheme(scheme: KeymapScheme?) {
        activeScheme = scheme
        nodesByKey = if (scheme == null) {
            emptyMap()
        } else {
            val map = HashMap<String, MutableList<ControlNode>>()
            for (node in scheme.controls) {
                listOf(node.primaryKey, node.secondaryKey, node.cancelKey, node.gamepadButton).forEach { raw ->
                    if (raw.isNotBlank()) {
                        map.getOrPut(raw.uppercase()) { ArrayList() }.add(node)
                    }
                }
            }
            map
        }
    }

    fun resetCursorToCenter() {
        val (w, h) = getScreenSize()
        cursorX = w / 2f
        cursorY = h / 2f
        onCursorStateChanged(cursorX, cursorY, aimLocked, isOtgMouseConnected())
    }

    fun refreshCursorVisibility() {
        val connected = isOtgMouseConnected()
        if (!connected && aimLocked) {
            aimLocked = false
            KeyMapRuntimeBus.setAimLocked(false)
            releaseCameraAndCursorPointers()
        }
        onCursorStateChanged(cursorX, cursorY, aimLocked, connected)
    }

    fun isAimLocked(): Boolean = aimLocked

    fun toggleAimLock(sourceLabel: String = "F1") {
        val connected = isOtgMouseConnected()
        aimLocked = !aimLocked
        KeyMapRuntimeBus.setAimLocked(aimLocked)
        releaseCameraAndCursorPointers()
        val (w, h) = getScreenSize()
        if (!aimLocked) {
            cursorX = w / 2f
            cursorY = h / 2f
            if (connected) onModeToast("[$sourceLabel] Hiện chuột")
        } else {
            onModeToast("[$sourceLabel] Khóa tâm & Chơi")
        }
        onCursorStateChanged(cursorX, cursorY, aimLocked, connected)
    }

    fun handleKey(rawLabel: String, isDown: Boolean) {
        val capture = onKeyBindCapture
        if (capture != null) {
            if (isDown) {
                onKeyBindCapture = null
                capture(rawLabel.uppercase())
            }
            return
        }
        if (!KeyMapRuntimeBus.mappingEnabled.value) return
        val label = rawLabel.uppercase()
        val scheme = activeScheme ?: return

        // Global F1 (or the AIM_PAN_SHOOT node's bound toggle key) switches Cursor <-> Aim mode
        val aimNode = scheme.controls.firstOrNull { it.type == ControlType.AIM_PAN_SHOOT }
        val aimToggleKey = aimNode?.primaryKey?.uppercase().orEmpty().ifBlank { "F1" }
        if (label == aimToggleKey || label == "F1") {
            if (isDown && !heldKeys.contains(label)) {
                heldKeys.add(label)
                toggleAimLock(label)
            } else if (!isDown) {
                heldKeys.remove(label)
            }
            return
        }

        if (isDown) {
            if (!heldKeys.add(label)) return
        } else {
            heldKeys.remove(label)
        }

        // Handle cursor click directly in Cursor Mode (so user can click menus, lobby, loot, bag)
        if (!aimLocked && label == "LMB") {
            if (isDown) {
                cursorClickDown = true
                ShizukuInputEngine.pointerDown(PTR_CURSOR_CLICK, cursorX, cursorY)
            } else {
                cursorClickDown = false
                ShizukuInputEngine.pointerUp(PTR_CURSOR_CLICK)
            }
            return
        }

        // Handle Free Look (ALT) independent camera drag
        val freeLookNode = scheme.controls.firstOrNull {
            it.type == ControlType.FREE_LOOK && it.primaryKey.equals(label, ignoreCase = true)
        }
        if (freeLookNode != null) {
            freeLookHeld = isDown
            if (!isDown && freeLookActive) {
                freeLookActive = false
                ShizukuInputEngine.pointerUp(PTR_FREELOOK)
            }
            return
        }

        // Handle D-Pad (WASD)
        val dpadNode = scheme.controls.firstOrNull { it.type == ControlType.DPAD }
        if (dpadNode != null && isDpadKey(dpadNode, label)) {
            updateDpad(dpadNode)
            return
        }

        // Handle LMB Fire button when in Aim Mode
        if (aimLocked && label == "LMB") {
            val fireNode = scheme.controls.firstOrNull {
                it.type != ControlType.AIM_PAN_SHOOT &&
                    (it.primaryKey.equals("LMB", ignoreCase = true) ||
                        it.secondaryKey.equals("LMB", ignoreCase = true))
            }
            val targetNode = fireNode ?: aimNode
            if (targetNode != null) {
                val (px, py) = nodeToPx(targetNode)
                if (isDown) ShizukuInputEngine.pointerDown(PTR_FIRE, px, py)
                else ShizukuInputEngine.pointerUp(PTR_FIRE)
                KeyMapRuntimeBus.setLastDispatchedAction(if (isDown) "Bắn [LMB]" else null)
            }
            return
        }

        // Handle RMB (ADS / Scope) in Aim Mode: always engages ADS sensitivity multiplier + optional tap node
        if (label == "RMB" && aimLocked) {
            adsActive = isDown
            val rmbNode = scheme.controls.firstOrNull {
                it.type != ControlType.AIM_PAN_SHOOT &&
                    (it.primaryKey.equals("RMB", ignoreCase = true) ||
                        it.secondaryKey.equals("RMB", ignoreCase = true))
            }
            if (rmbNode != null) {
                val (px, py) = nodeToPx(rmbNode)
                if (isDown) handleNodeDown("rmb_ads", px, py)
                else handleNodeUp("rmb_ads")
                KeyMapRuntimeBus.setLastDispatchedAction(if (isDown) "Ngắm ADS [RMB]" else null)
                return
            } else if (aimNode?.secondaryKey.equals("RMB", ignoreCase = true)) {
                val (px, py) = nodeToPx(aimNode!!)
                val adsX = (px + getScreenSize().first * 0.08f).coerceIn(12f, getScreenSize().first - 12f)
                if (isDown) handleNodeDown("aim_ads", adsX, py)
                else handleNodeUp("aim_ads")
                KeyMapRuntimeBus.setLastDispatchedAction(if (isDown) "Ngắm ADS [RMB]" else null)
                return
            }
        }

        // O(1) lookup supports hundreds or thousands of mapped buttons with zero lag
        val matched = nodesByKey[label].orEmpty()
        for (node in matched) {
            when (node.type) {
                ControlType.REPEATED_TAP -> {
                    if (isDown) startRepeatedTap(node) else stopRepeatedTap(node.id)
                }
                ControlType.SWIPE -> {
                    if (isDown) performSwipe(node)
                }
                ControlType.SCRIPT -> {
                    if (isDown) runScript(node)
                }
                ControlType.TAP, ControlType.MOBA_SKILL -> {
                    val (px, py) = nodeToPx(node)
                    if (isDown) {
                        handleNodeDown(node.id, px, py)
                        KeyMapRuntimeBus.setLastDispatchedAction("${node.label} [$label]")
                    } else {
                        handleNodeUp(node.id)
                    }
                }
                else -> Unit
            }
        }
    }

    fun handleMouseDelta(dx: Int, dy: Int) {
        if (!KeyMapRuntimeBus.mappingEnabled.value) return
        val (w, h) = getScreenSize()
        val scheme = activeScheme
        val aimNode = scheme?.controls?.firstOrNull { it.type == ControlType.AIM_PAN_SHOOT }

        // 1. Free Look (ALT held) takes priority for independent camera eye pan
        if (freeLookHeld) {
            val flNode = scheme?.controls?.firstOrNull { it.type == ControlType.FREE_LOOK } ?: return
            val sensX = flNode.sensitivityX.coerceIn(0.3f, 4f) * 1.8f
            val sensY = flNode.sensitivityY.coerceIn(0.3f, 4f) * 1.8f
            if (!freeLookActive) {
                val (sx, sy) = nodeToPx(flNode)
                freeLookX = sx
                freeLookY = sy
                freeLookActive = ShizukuInputEngine.pointerDown(PTR_FREELOOK, freeLookX, freeLookY)
            }
            if (freeLookActive) {
                freeLookX = (freeLookX + dx * sensX).coerceIn(10f, w - 10f)
                freeLookY = (freeLookY + dy * sensY).coerceIn(10f, h - 10f)
                ShizukuInputEngine.pointerMove(PTR_FREELOOK, freeLookX, freeLookY)
            }
            return
        }

        // 2. Cursor Mode: glide custom mouse arrow overlay smoothly across screen (only when OTG mouse connected)
        if (!aimLocked) {
            val cursorSpeed = KeyMapRuntimeBus.cursorSpeed.value.coerceIn(0.6f, 3.5f)
            cursorX = (cursorX + dx * cursorSpeed).coerceIn(2f, (w - 4).toFloat().coerceAtLeast(2f))
            cursorY = (cursorY + dy * cursorSpeed).coerceIn(2f, (h - 4).toFloat().coerceAtLeast(2f))
            if (cursorClickDown) {
                ShizukuInputEngine.pointerMove(PTR_CURSOR_CLICK, cursorX, cursorY)
            }
            onCursorStateChanged(cursorX, cursorY, false, isOtgMouseConnected())
            return
        }

        // 3. GG Mouse Pro 3-style Aim/Pan/Shoot Mode: smooth acceleration + ADS scaling + 360° auto-recenter
        val mag = sqrt((dx * dx + dy * dy).toFloat())
        val accelLevel = KeyMapRuntimeBus.mouseAccel.value.coerceIn(0, 10)
        val accelFactor = 1f + (mag / 18f).coerceAtMost(1.25f) * (accelLevel * 0.08f)
        val adsMult = if (adsActive) KeyMapRuntimeBus.adsSensMultiplier.value.coerceIn(0.25f, 1.5f) else 1.0f

        val nodeMultX = (aimNode?.sensitivityX ?: 1.0f).coerceIn(0.25f, 3.0f)
        val nodeMultY = (aimNode?.sensitivityY ?: 1.0f).coerceIn(0.25f, 3.0f)
        val sensX = KeyMapRuntimeBus.aimSensX.value.coerceIn(0.2f, 4.0f) * nodeMultX * accelFactor * adsMult * 1.45f
        val sensY = KeyMapRuntimeBus.aimSensY.value.coerceIn(0.2f, 4.0f) * nodeMultY * accelFactor * adsMult * 1.32f

        val anchorX = w * ((aimNode?.x ?: 69f) / 100f)
        val anchorY = h * ((aimNode?.y ?: 46f) / 100f)

        // Generous inner safe zone prevents bezel drop during fast 180° turns or upward headshot drags
        val marginX = w * 0.16f
        val marginY = h * 0.18f

        if (!aimPointerActive) {
            aimX = anchorX
            aimY = anchorY
            aimPointerActive = ShizukuInputEngine.pointerDown(PTR_AIM, aimX, aimY)
        }
        if (aimPointerActive) {
            val nextX = aimX + dx * sensX
            val nextY = aimY + dy * sensY
            if (nextX < marginX || nextX > w - marginX || nextY < marginY || nextY > h - marginY) {
                ShizukuInputEngine.pointerUp(PTR_AIM)
                aimX = anchorX
                aimY = anchorY
                aimPointerActive = ShizukuInputEngine.pointerDown(PTR_AIM, aimX, aimY)
            } else {
                aimX = nextX
                aimY = nextY
                ShizukuInputEngine.pointerMove(PTR_AIM, aimX, aimY)
            }
        }
    }

    fun handleMouseWheel(delta: Int) {
        if (!KeyMapRuntimeBus.mappingEnabled.value || aimLocked) return
        val dy = if (delta > 0) -160f else 160f
        ShizukuInputEngine.tryInjectSwipe(
            cursorX,
            cursorY,
            cursorX,
            (cursorY + dy).coerceIn(20f, getScreenSize().second - 20f),
            durationMs = 110L
        )
    }

    fun releaseAll() {
        heldKeys.clear()
        freeLookHeld = false
        freeLookActive = false
        aimPointerActive = false
        dpadActive = false
        cursorClickDown = false
        adsActive = false
        repeatJobs.values.forEach { it.cancel() }
        repeatJobs.clear()
        scriptJob?.cancel()
        synchronized(pointerLock) {
            heldNodePointers.clear()
            usedGenericPtrs.clear()
        }
        ShizukuInputEngine.releaseAllPointers()
    }

    private fun releaseCameraAndCursorPointers() {
        adsActive = false
        if (aimPointerActive) {
            aimPointerActive = false
            ShizukuInputEngine.pointerUp(PTR_AIM)
        }
        if (freeLookActive) {
            freeLookActive = false
            ShizukuInputEngine.pointerUp(PTR_FREELOOK)
        }
        if (cursorClickDown) {
            cursorClickDown = false
            ShizukuInputEngine.pointerUp(PTR_CURSOR_CLICK)
        }
        ShizukuInputEngine.pointerUp(PTR_FIRE)
    }

    private fun updateDpad(node: ControlNode) {
        var vx = 0f
        var vy = 0f
        if (node.keyUp.isNotBlank() && heldKeys.contains(node.keyUp.uppercase())) vy -= 1f
        if (node.keyDown.isNotBlank() && heldKeys.contains(node.keyDown.uppercase())) vy += 1f
        if (node.keyLeft.isNotBlank() && heldKeys.contains(node.keyLeft.uppercase())) vx -= 1f
        if (node.keyRight.isNotBlank() && heldKeys.contains(node.keyRight.uppercase())) vx += 1f

        if (vx == 0f && vy == 0f) {
            if (dpadActive) {
                dpadActive = false
                dpadCurrentNodeId = null
                ShizukuInputEngine.pointerUp(PTR_DPAD)
            }
            return
        }

        val len = sqrt(vx * vx + vy * vy)
        val nx = vx / len
        val ny = vy / len

        val (w, h) = getScreenSize()
        val cx = w * (node.x / 100f)
        val cy = h * (node.y / 100f)
        val radiusPx = (minOf(w, h) * node.radius.coerceIn(0.08f, 0.24f)) * 0.85f
        val tx = (cx + nx * radiusPx).coerceIn(8f, w - 8f)
        val ty = (cy + ny * radiusPx).coerceIn(8f, h - 8f)

        if (!dpadActive || dpadCurrentNodeId != node.id) {
            dpadCurrentNodeId = node.id
            // Touch center first, then slide to edge so Free Fire's joystick latches reliably
            dpadActive = ShizukuInputEngine.pointerDown(PTR_DPAD, cx, cy)
            if (dpadActive) {
                scope.launch {
                    delay(12L)
                    if (dpadActive) ShizukuInputEngine.pointerMove(PTR_DPAD, tx, ty)
                }
            }
        } else {
            ShizukuInputEngine.pointerMove(PTR_DPAD, tx, ty)
        }
    }

    private fun handleNodeDown(key: String, px: Float, py: Float) {
        val ptrId = synchronized(pointerLock) {
            heldNodePointers[key] ?: run {
                var candidate = FIRST_GENERIC_PTR
                while (usedGenericPtrs.contains(candidate)) {
                    candidate++
                }
                usedGenericPtrs.add(candidate)
                heldNodePointers[key] = candidate
                candidate
            }
        }
        ShizukuInputEngine.pointerDown(ptrId, px, py)
    }

    private fun handleNodeUp(key: String) {
        val ptrId = synchronized(pointerLock) {
            val id = heldNodePointers.remove(key)
            if (id != null) usedGenericPtrs.remove(id)
            id
        } ?: return
        ShizukuInputEngine.pointerUp(ptrId)
    }

    private fun startRepeatedTap(node: ControlNode) {
        repeatJobs[node.id]?.cancel()
        val (px, py) = nodeToPx(node)
        val intervalMs = (1000f / node.tapsPerSec.coerceIn(2f, 25f)).toLong().coerceAtLeast(40L)
        repeatJobs[node.id] = scope.launch {
            while (true) {
                ShizukuInputEngine.tryInjectTap(px, py, durationMs = (intervalMs / 2).coerceAtLeast(22L))
                delay(intervalMs)
            }
        }
    }

    private fun stopRepeatedTap(nodeId: String) {
        repeatJobs.remove(nodeId)?.cancel()
    }

    private fun performSwipe(node: ControlNode) {
        val (w, h) = getScreenSize()
        val (sx, sy) = nodeToPx(node)
        val dist = minOf(w, h) * (node.swipeDistance / 100f)
        val (ex, ey) = when (node.swipeDirection) {
            SwipeDirection.UP -> sx to (sy - dist)
            SwipeDirection.DOWN -> sx to (sy + dist)
            SwipeDirection.LEFT -> (sx - dist) to sy
            SwipeDirection.RIGHT -> (sx + dist) to sy
        }
        ShizukuInputEngine.tryInjectSwipe(
            sx, sy,
            ex.coerceIn(10f, w - 10f),
            ey.coerceIn(10f, h - 10f),
            durationMs = 150L
        )
    }

    private fun runScript(node: ControlNode) {
        scriptJob?.cancel()
        val (w, h) = getScreenSize()
        scriptJob = scope.launch {
            val lines = node.scriptBody.lines()
            for (raw in lines) {
                val parts = raw.trim().split(Regex("\\s+"))
                if (parts.isEmpty() || parts[0].isBlank()) continue
                when (parts[0].lowercase()) {
                    "tap" -> {
                        val tx = parts.getOrNull(1)?.toFloatOrNull() ?: node.x
                        val ty = parts.getOrNull(2)?.toFloatOrNull() ?: node.y
                        ShizukuInputEngine.tryInjectTap(w * tx / 100f, h * ty / 100f, 38L)
                    }
                    "wait" -> {
                        val ms = parts.getOrNull(1)?.toLongOrNull() ?: 60L
                        delay(ms.coerceIn(10L, 3000L))
                    }
                    "swipe" -> {
                        val x1 = parts.getOrNull(1)?.toFloatOrNull() ?: 50f
                        val y1 = parts.getOrNull(2)?.toFloatOrNull() ?: 50f
                        val x2 = parts.getOrNull(3)?.toFloatOrNull() ?: 60f
                        val y2 = parts.getOrNull(4)?.toFloatOrNull() ?: 50f
                        val dur = parts.getOrNull(5)?.toLongOrNull() ?: 140L
                        ShizukuInputEngine.tryInjectSwipe(
                            w * x1 / 100f, h * y1 / 100f,
                            w * x2 / 100f, h * y2 / 100f,
                            dur
                        )
                    }
                }
            }
        }
    }

    private fun isDpadKey(node: ControlNode, label: String): Boolean {
        return (node.keyUp.isNotBlank() && node.keyUp.equals(label, true)) ||
            (node.keyDown.isNotBlank() && node.keyDown.equals(label, true)) ||
            (node.keyLeft.isNotBlank() && node.keyLeft.equals(label, true)) ||
            (node.keyRight.isNotBlank() && node.keyRight.equals(label, true))
    }

    private fun matchesNodeKey(node: ControlNode, label: String): Boolean {
        return (node.primaryKey.isNotBlank() && node.primaryKey.equals(label, true)) ||
            (node.secondaryKey.isNotBlank() && node.secondaryKey.equals(label, true)) ||
            (node.cancelKey.isNotBlank() && node.cancelKey.equals(label, true)) ||
            (node.gamepadButton.isNotBlank() && node.gamepadButton.equals(label, true))
    }

    private fun nodeToPx(node: ControlNode): Pair<Float, Float> {
        val (w, h) = getScreenSize()
        return (w * (node.x / 100f)).coerceIn(8f, w - 8f) to (h * (node.y / 100f)).coerceIn(8f, h - 8f)
    }
}
