package com.example.data

import com.example.model.CanvasAspect
import com.example.model.ControlNode
import com.example.model.ControlType
import com.example.model.KeymapScheme
import com.example.model.MacroRecord
import com.example.model.MacroStep
import com.example.model.MacroStepType
import com.example.model.MobaCastMode
import com.example.model.SchemeBackdrop
import com.example.model.SwipeDirection
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

object KeymapJsonCodec {

    fun encodeControls(controls: List<ControlNode>): String {
        val arr = JSONArray()
        controls.forEach { arr.put(controlToJson(it)) }
        return arr.toString()
    }

    fun decodeControls(json: String): List<ControlNode> {
        if (json.isBlank()) return emptyList()
        val arr = JSONArray(json)
        val result = mutableListOf<ControlNode>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            result.add(jsonToControl(obj))
        }
        return result
    }

    fun encodeMacroSteps(steps: List<MacroStep>): String {
        val arr = JSONArray()
        steps.forEach { step ->
            arr.put(
                JSONObject().apply {
                    put("id", step.id)
                    put("type", step.type.name)
                    put("x", step.x.toDouble())
                    put("y", step.y.toDouble())
                    put("endX", step.endX.toDouble())
                    put("endY", step.endY.toDouble())
                    put("delayMs", step.delayMs)
                    put("durationMs", step.durationMs)
                    put("keyLabel", step.keyLabel)
                }
            )
        }
        return arr.toString()
    }

    fun decodeMacroSteps(json: String): List<MacroStep> {
        if (json.isBlank()) return emptyList()
        val arr = JSONArray(json)
        val list = mutableListOf<MacroStep>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val type = runCatching {
                MacroStepType.valueOf(obj.optString("type", MacroStepType.TAP.name))
            }.getOrDefault(MacroStepType.TAP)
            list.add(
                MacroStep(
                    id = obj.optString("id", UUID.randomUUID().toString()),
                    type = type,
                    x = obj.optDouble("x", 50.0).toFloat(),
                    y = obj.optDouble("y", 50.0).toFloat(),
                    endX = obj.optDouble("endX", 50.0).toFloat(),
                    endY = obj.optDouble("endY", 50.0).toFloat(),
                    delayMs = obj.optLong("delayMs", 100L),
                    durationMs = obj.optLong("durationMs", 80L),
                    keyLabel = obj.optString("keyLabel", "")
                )
            )
        }
        return list
    }

    /** Export BlueStacks 5-style structured JSON config for a scheme (or list of schemes). */
    fun exportSchemeToPrettyJson(scheme: KeymapScheme): String {
        val root = JSONObject().apply {
            put(
                "MetaData",
                JSONObject().apply {
                    put("Format", "KeyMapStudio-BS5-v1")
                    put("ParserVersion", "17")
                    put("UpdateVersion", "5.21")
                    put("ExportedAt", System.currentTimeMillis())
                }
            )
            val controlsJson = JSONArray()
            scheme.controls.forEach { controlsJson.put(controlToJson(it)) }
            val schemeObj = JSONObject().apply {
                put("Id", scheme.id)
                put("Name", scheme.name)
                put("Genre", scheme.gameGenre)
                put("Description", scheme.description)
                put("Backdrop", scheme.backdrop.name)
                put("Aspect", scheme.aspect.name)
                put("OverlayOpacity", scheme.overlayOpacity.toDouble())
                put("ShowOverlayControls", scheme.showOverlayControls)
                put("GameControls", controlsJson)
            }
            put("ControlSchemes", JSONArray().put(schemeObj))
        }
        return root.toString(2)
    }

    /** Import scheme from KeyMapStudio JSON or relaxed BlueStacks-style GameControls JSON. */
    fun importSchemeFromJson(rawJson: String): Result<KeymapScheme> {
        return runCatching {
            val trimmed = rawJson.trim()
            require(trimmed.startsWith("{")) { "Nội dung không phải JSON hợp lệ." }
            val root = JSONObject(trimmed)
            val schemeObj = when {
                root.has("ControlSchemes") -> {
                    val arr = root.getJSONArray("ControlSchemes")
                    require(arr.length() > 0) { "Không tìm thấy ControlSchemes trong tệp JSON." }
                    arr.getJSONObject(0)
                }
                else -> root
            }

            val name = schemeObj.optString("Name", schemeObj.optString("name", "Sơ đồ nhập"))
                .ifBlank { "Sơ đồ nhập" }
            val genre = schemeObj.optString("Genre", schemeObj.optString("genre", "Tùy chỉnh"))
            val desc = schemeObj.optString("Description", schemeObj.optString("description", "Đã nhập từ tệp JSON"))
            val backdrop = runCatching {
                SchemeBackdrop.valueOf(schemeObj.optString("Backdrop", SchemeBackdrop.FPS_ARENA.name))
            }.getOrDefault(SchemeBackdrop.FPS_ARENA)
            val safeBackdrop = if (backdrop == SchemeBackdrop.CUSTOM_URI) SchemeBackdrop.GRID_DARK else backdrop
            val aspect = runCatching {
                CanvasAspect.valueOf(schemeObj.optString("Aspect", CanvasAspect.LANDSCAPE_16_9.name))
            }.getOrDefault(CanvasAspect.LANDSCAPE_16_9)

            val controlsArr = schemeObj.optJSONArray("GameControls")
                ?: schemeObj.optJSONArray("controls")
                ?: JSONArray()
            val controls = mutableListOf<ControlNode>()
            for (i in 0 until controlsArr.length()) {
                val item = controlsArr.optJSONObject(i) ?: continue
                controls.add(jsonToControl(item))
            }

            KeymapScheme(
                id = UUID.randomUUID().toString(),
                name = name,
                gameGenre = genre,
                description = desc,
                backdrop = safeBackdrop,
                aspect = aspect,
                overlayOpacity = schemeObj.optDouble("OverlayOpacity", 0.88).toFloat().coerceIn(0.1f, 1f),
                showOverlayControls = schemeObj.optBoolean("ShowOverlayControls", true),
                isActive = false,
                updatedAt = System.currentTimeMillis(),
                controls = controls
            )
        }
    }

    private fun controlToJson(node: ControlNode): JSONObject = JSONObject().apply {
        put("id", node.id)
        put("Type", node.type.name)
        put("Label", node.label)
        put("X", node.x.toDouble())
        put("Y", node.y.toDouble())
        put("Radius", node.radius.toDouble())
        put("Key", node.primaryKey)
        put("KeySecondary", node.secondaryKey)
        put("KeyUp", node.keyUp)
        put("KeyDown", node.keyDown)
        put("KeyLeft", node.keyLeft)
        put("KeyRight", node.keyRight)
        put("KeyModifier", node.modifierKey)
        put("KeyFire", node.fireKey)
        put("KeyCancel", node.cancelKey)
        put("GamepadButton", node.gamepadButton)
        put("SensitivityX", node.sensitivityX.toDouble())
        put("SensitivityY", node.sensitivityY.toDouble())
        put("RepeatCount", node.repeatCount)
        put("TapsPerSec", node.tapsPerSec.toDouble())
        put("HoldMode", node.holdMode)
        put("Speed", node.speed.toDouble())
        put("ActivationDelayMs", node.activationDelayMs)
        put("MobaCastMode", node.mobaCastMode.name)
        put("SwipeDirection", node.swipeDirection.name)
        put("SwipeDistance", node.swipeDistance.toDouble())
        put("ZoomAmplitude", node.zoomAmplitude.toDouble())
        put("EdgeMargin", node.edgeMargin.toDouble())
        put("TiltAngle", node.tiltAngle.toDouble())
        put("Tweaks", node.tweaks)
        put("ScriptBody", node.scriptBody)
        put("ShowOnOverlay", node.showOnOverlay)
        put("CategoryTag", node.categoryTag)
    }

    private fun jsonToControl(obj: JSONObject): ControlNode {
        val rawType = obj.optString("Type", obj.optString("type", "TAP"))
        val type = mapBlueStacksType(rawType)
        val castMode = runCatching {
            MobaCastMode.valueOf(obj.optString("MobaCastMode", MobaCastMode.QUICK.name))
        }.getOrDefault(MobaCastMode.QUICK)
        val swipeDir = runCatching {
            SwipeDirection.valueOf(obj.optString("SwipeDirection", SwipeDirection.RIGHT.name))
        }.getOrDefault(SwipeDirection.RIGHT)

        return ControlNode(
            id = obj.optString("id", UUID.randomUUID().toString()).ifBlank { UUID.randomUUID().toString() },
            type = type,
            label = obj.optString("Label", obj.optString("label", type.shortTitle)).ifBlank { type.shortTitle },
            x = obj.optDouble("X", obj.optDouble("x", 50.0)).toFloat().coerceIn(3f, 97f),
            y = obj.optDouble("Y", obj.optDouble("y", 50.0)).toFloat().coerceIn(4f, 96f),
            radius = obj.optDouble("Radius", type.defaultRadius.toDouble()).toFloat().coerceIn(0.04f, 0.24f),
            primaryKey = obj.optString("Key", obj.optString("key", type.defaultKey)),
            secondaryKey = obj.optString("KeySecondary", ""),
            keyUp = obj.optString("KeyUp", "W"),
            keyDown = obj.optString("KeyDown", "S"),
            keyLeft = obj.optString("KeyLeft", "A"),
            keyRight = obj.optString("KeyRight", "D"),
            modifierKey = obj.optString("KeyModifier", "SHIFT"),
            fireKey = obj.optString("KeyFire", "LMB"),
            cancelKey = obj.optString("KeyCancel", "SPACE"),
            gamepadButton = obj.optString("GamepadButton", ""),
            sensitivityX = obj.optDouble("SensitivityX", 1.0).toFloat().coerceIn(0.1f, 10f),
            sensitivityY = obj.optDouble("SensitivityY", 0.85).toFloat().coerceIn(0.1f, 10f),
            repeatCount = obj.optInt("RepeatCount", 5).coerceIn(1, 50),
            tapsPerSec = obj.optDouble("TapsPerSec", 10.0).toFloat().coerceIn(1f, 40f),
            holdMode = obj.optBoolean("HoldMode", false),
            speed = obj.optDouble("Speed", 1.0).toFloat().coerceIn(0.2f, 5f),
            activationDelayMs = obj.optInt("ActivationDelayMs", 0).coerceIn(0, 1000),
            mobaCastMode = castMode,
            swipeDirection = swipeDir,
            swipeDistance = obj.optDouble("SwipeDistance", 22.0).toFloat().coerceIn(5f, 60f),
            zoomAmplitude = obj.optDouble("ZoomAmplitude", 45.0).toFloat().coerceIn(10f, 100f),
            edgeMargin = obj.optDouble("EdgeMargin", 6.0).toFloat().coerceIn(1f, 20f),
            tiltAngle = obj.optDouble("TiltAngle", 45.0).toFloat().coerceIn(10f, 90f),
            tweaks = obj.optInt("Tweaks", 16450),
            scriptBody = obj.optString("ScriptBody", "tap 50 50\nwait 120\ntap 75 75"),
            showOnOverlay = obj.optBoolean("ShowOnOverlay", true),
            categoryTag = obj.optString("CategoryTag", "")
        )
    }

    /** Maps both internal enum names and classic BlueStacks 5 .cfg type strings. */
    private fun mapBlueStacksType(raw: String): ControlType {
        runCatching { return ControlType.valueOf(raw.uppercase()) }
        return when (raw.lowercase()) {
            "tap", "tapspot" -> ControlType.TAP
            "taprepeat", "repeatedtap" -> ControlType.REPEATED_TAP
            "dpad" -> ControlType.DPAD
            "pan", "aim", "aimpanshoot" -> ControlType.AIM_PAN_SHOOT
            "freelook" -> ControlType.FREE_LOOK
            "mobadpad" -> ControlType.MOBA_DPAD
            "mobaskill", "mobaskillpad" -> ControlType.MOBA_SKILL
            "swipe" -> ControlType.SWIPE
            "zoom" -> ControlType.ZOOM
            "edgescroll" -> ControlType.EDGE_SCROLL
            "scroll" -> ControlType.SCROLL
            "rotate" -> ControlType.ROTATE
            "tilt" -> ControlType.TILT
            "script", "macro" -> ControlType.SCRIPT
            else -> ControlType.TAP
        }
    }

    fun exportMacroToJson(macro: MacroRecord): String = JSONObject().apply {
        put("id", macro.id)
        put("Name", macro.name)
        put("TriggerKey", macro.triggerKey)
        put("RepeatCount", macro.repeatCount)
        put("InfiniteLoop", macro.infiniteLoop)
        put("SpeedMultiplier", macro.speedMultiplier.toDouble())
        put("IntervalMs", macro.intervalMs)
        put("StopOnLoop", macro.stopOnLoop)
        put("Steps", JSONArray(encodeMacroSteps(macro.steps)))
    }.toString(2)
}
