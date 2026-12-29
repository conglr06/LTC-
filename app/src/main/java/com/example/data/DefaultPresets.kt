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

object DefaultPresets {

    fun createDefaultSchemes(): List<KeymapScheme> {
        val now = System.currentTimeMillis()
        return listOf(
            KeymapScheme(
                id = "preset_fps_br",
                name = "Free Fire / FPS",
                gameGenre = "FPS",
                description = "Khởi đầu trống (0 nút). Bấm + trong thanh nổi để tự thêm đủ 14 loại nút.",
                backdrop = SchemeBackdrop.FPS_ARENA,
                aspect = CanvasAspect.LANDSCAPE_16_9,
                overlayOpacity = 0.88f,
                showOverlayControls = true,
                isActive = true,
                updatedAt = now,
                controls = emptyList()
            ),
            KeymapScheme(
                id = "preset_moba_5v5",
                name = "MOBA 5v5",
                gameGenre = "MOBA",
                description = "Khởi đầu trống (0 nút). Bấm + trong thanh nổi để tự thêm đủ 14 loại nút.",
                backdrop = SchemeBackdrop.MOBA_LANE,
                aspect = CanvasAspect.LANDSCAPE_16_9,
                overlayOpacity = 0.88f,
                showOverlayControls = true,
                isActive = false,
                updatedAt = now - 3600_000L,
                controls = emptyList()
            ),
            KeymapScheme(
                id = "preset_action_rpg",
                name = "Action RPG",
                gameGenre = "RPG",
                description = "Khởi đầu trống (0 nút). Bấm + trong thanh nổi để tự thêm đủ 14 loại nút.",
                backdrop = SchemeBackdrop.RPG_CLIFF,
                aspect = CanvasAspect.LANDSCAPE_16_9,
                overlayOpacity = 0.85f,
                showOverlayControls = true,
                isActive = false,
                updatedAt = now - 7200_000L,
                controls = emptyList()
            ),
            KeymapScheme(
                id = "preset_racing_tilt",
                name = "Đua xe & Tilt",
                gameGenre = "Đua xe",
                description = "Khởi đầu trống (0 nút). Bấm + trong thanh nổi để tự thêm đủ 14 loại nút.",
                backdrop = SchemeBackdrop.GRID_DARK,
                aspect = CanvasAspect.LANDSCAPE_20_9,
                overlayOpacity = 0.90f,
                showOverlayControls = true,
                isActive = false,
                updatedAt = now - 10800_000L,
                controls = emptyList()
            )
        )
    }

    fun createDefaultMacros(): List<MacroRecord> {
        val now = System.currentTimeMillis()
        return listOf(
            MacroRecord(
                id = "macro_jump_shot",
                name = "Combo Nhảy Bắn + Ngồi",
                triggerKey = "F5",
                repeatCount = 1,
                infiniteLoop = false,
                speedMultiplier = 1.0f,
                intervalMs = 150L,
                stopOnLoop = true,
                createdAt = now,
                steps = listOf(
                    MacroStep("ms_1", MacroStepType.TAP, x = 91f, y = 70f, delayMs = 60L, durationMs = 50L, keyLabel = "SPACE"),
                    MacroStep("ms_2", MacroStepType.WAIT, delayMs = 110L),
                    MacroStep("ms_3", MacroStepType.TAP, x = 68f, y = 44f, delayMs = 40L, durationMs = 90L, keyLabel = "LMB"),
                    MacroStep("ms_4", MacroStepType.TAP, x = 82f, y = 84f, delayMs = 80L, durationMs = 50L, keyLabel = "C")
                )
            ),
            MacroRecord(
                id = "macro_loot_sweep",
                name = "Quét nhặt đồ 3 ô liên tiếp",
                triggerKey = "F6",
                repeatCount = 2,
                infiniteLoop = false,
                speedMultiplier = 1.5f,
                intervalMs = 200L,
                stopOnLoop = true,
                createdAt = now - 600_000L,
                steps = listOf(
                    MacroStep("ms_5", MacroStepType.TAP, x = 58f, y = 55f, delayMs = 50L, durationMs = 40L),
                    MacroStep("ms_6", MacroStepType.SWIPE, x = 58f, y = 68f, endX = 58f, endY = 44f, delayMs = 120L, durationMs = 180L),
                    MacroStep("ms_7", MacroStepType.TAP, x = 58f, y = 62f, delayMs = 80L, durationMs = 40L)
                )
            )
        )
    }
}
