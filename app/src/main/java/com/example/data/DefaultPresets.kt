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
                description = "Khóa chuột + Bắn + Ngắm chung 1 nút; WASD, Chạy nhanh (SHIFT) và Góc soi (ALT) tách riêng.",
                backdrop = SchemeBackdrop.FPS_ARENA,
                aspect = CanvasAspect.LANDSCAPE_16_9,
                overlayOpacity = 0.88f,
                showOverlayControls = true,
                isActive = true,
                updatedAt = now,
                controls = listOf(
                    ControlNode(
                        id = "fps_dpad",
                        type = ControlType.DPAD,
                        label = "WASD",
                        x = 16f, y = 70f,
                        radius = 0.14f,
                        primaryKey = "WASD",
                        keyUp = "W", keyDown = "S", keyLeft = "A", keyRight = "D",
                        modifierKey = "",
                        categoryTag = "Di chuyển"
                    ),
                    ControlNode(
                        id = "fps_sprint",
                        type = ControlType.TAP,
                        label = "Chạy nhanh",
                        x = 22f, y = 44f,
                        radius = 0.065f,
                        primaryKey = "SHIFT",
                        categoryTag = "Di chuyển"
                    ),
                    ControlNode(
                        id = "fps_aim",
                        type = ControlType.AIM_PAN_SHOOT,
                        label = "Chuột + Bắn + ADS",
                        x = 69f, y = 46f,
                        radius = 0.095f,
                        primaryKey = "F1",
                        fireKey = "LMB",
                        secondaryKey = "RMB",
                        cancelKey = "",
                        sensitivityX = 1.45f,
                        sensitivityY = 1.15f,
                        tweaks = 16450,
                        categoryTag = "Chiến đấu"
                    ),
                    ControlNode(
                        id = "fps_freelook",
                        type = ControlType.FREE_LOOK,
                        label = "Góc soi",
                        x = 78f, y = 20f,
                        radius = 0.068f,
                        primaryKey = "ALT",
                        sensitivityX = 1.25f,
                        sensitivityY = 1.0f,
                        categoryTag = "Camera"
                    ),
                    ControlNode(
                        id = "fps_jump_crouch",
                        type = ControlType.TAP,
                        label = "Nhảy / Ngồi",
                        x = 89f, y = 72f,
                        primaryKey = "SPACE",
                        secondaryKey = "C",
                        categoryTag = "Di chuyển"
                    ),
                    ControlNode(
                        id = "fps_reload_prone",
                        type = ControlType.TAP,
                        label = "Nạp đạn / Nằm",
                        x = 86f, y = 33f,
                        primaryKey = "R",
                        secondaryKey = "Z",
                        categoryTag = "Vũ khí"
                    ),
                    ControlNode(
                        id = "fps_loot",
                        type = ControlType.REPEATED_TAP,
                        label = "Nhặt & Auto-Tap",
                        x = 60f, y = 65f,
                        primaryKey = "F",
                        secondaryKey = "G",
                        tapsPerSec = 14f,
                        repeatCount = 6,
                        categoryTag = "Tương tác"
                    ),
                    ControlNode(
                        id = "fps_medkit",
                        type = ControlType.TAP,
                        label = "Hồi máu",
                        x = 34f, y = 85f,
                        primaryKey = "4",
                        categoryTag = "Vật phẩm"
                    ),
                    ControlNode(
                        id = "fps_bag_map",
                        type = ControlType.TAP,
                        label = "Balo / Bản đồ",
                        x = 12f, y = 24f,
                        primaryKey = "TAB",
                        secondaryKey = "M",
                        categoryTag = "Hệ thống"
                    ),
                    ControlNode(
                        id = "fps_script_jumpshot",
                        type = ControlType.SCRIPT,
                        label = "Combo Keo / Bắn",
                        x = 49f, y = 84f,
                        primaryKey = "Q",
                        scriptBody = "tap 89 72\nwait 65\ntap 69 46\nwait 90\ntap 82 84",
                        categoryTag = "Combo"
                    )
                )
            ),
            KeymapScheme(
                id = "preset_moba_5v5",
                name = "MOBA 5v5 (Chuyên nghiệp)",
                gameGenre = "MOBA",
                description = "Tối ưu cho tướng định hướng: MOBA D-Pad chuột phải, 4 chiêu Skill Pad và cuộn bản đồ.",
                backdrop = SchemeBackdrop.MOBA_LANE,
                aspect = CanvasAspect.LANDSCAPE_16_9,
                overlayOpacity = 0.88f,
                showOverlayControls = true,
                isActive = false,
                updatedAt = now - 3600_000L,
                controls = listOf(
                    ControlNode(
                        id = "moba_move",
                        type = ControlType.MOBA_DPAD,
                        label = "MOBA Move",
                        x = 16f, y = 72f,
                        radius = 0.14f,
                        primaryKey = "RMB",
                        categoryTag = "Di chuyển"
                    ),
                    ControlNode(
                        id = "moba_attack",
                        type = ControlType.TAP,
                        label = "Đánh thường",
                        x = 89f, y = 76f,
                        radius = 0.08f,
                        primaryKey = "A",
                        categoryTag = "Chiến đấu"
                    ),
                    ControlNode(
                        id = "moba_s1",
                        type = ControlType.MOBA_SKILL,
                        label = "Chiêu 1",
                        x = 73f, y = 82f,
                        radius = 0.08f,
                        primaryKey = "Q",
                        cancelKey = "SPACE",
                        mobaCastMode = MobaCastMode.QUICK,
                        categoryTag = "Kỹ năng"
                    ),
                    ControlNode(
                        id = "moba_s2",
                        type = ControlType.MOBA_SKILL,
                        label = "Chiêu 2",
                        x = 78f, y = 61f,
                        radius = 0.08f,
                        primaryKey = "W",
                        cancelKey = "SPACE",
                        mobaCastMode = MobaCastMode.MANUAL,
                        categoryTag = "Kỹ năng"
                    ),
                    ControlNode(
                        id = "moba_s3",
                        type = ControlType.MOBA_SKILL,
                        label = "Chiêu cuối",
                        x = 90f, y = 49f,
                        radius = 0.09f,
                        primaryKey = "E",
                        cancelKey = "SPACE",
                        mobaCastMode = MobaCastMode.AUTO,
                        categoryTag = "Kỹ năng"
                    ),
                    ControlNode(
                        id = "moba_recall",
                        type = ControlType.TAP,
                        label = "Biến về",
                        x = 43f, y = 88f,
                        primaryKey = "B",
                        categoryTag = "Phụ trợ"
                    ),
                    ControlNode(
                        id = "moba_spell1",
                        type = ControlType.TAP,
                        label = "Phép 1",
                        x = 53f, y = 88f,
                        primaryKey = "D",
                        categoryTag = "Phụ trợ"
                    ),
                    ControlNode(
                        id = "moba_spell2",
                        type = ControlType.TAP,
                        label = "Phép 2",
                        x = 62f, y = 88f,
                        primaryKey = "F",
                        categoryTag = "Phụ trợ"
                    ),
                    ControlNode(
                        id = "moba_edge",
                        type = ControlType.EDGE_SCROLL,
                        label = "Cuộn biên",
                        x = 50f, y = 14f,
                        radius = 0.07f,
                        primaryKey = "EDGE",
                        edgeMargin = 7f,
                        speed = 1.6f,
                        categoryTag = "Camera"
                    ),
                    ControlNode(
                        id = "moba_zoom",
                        type = ControlType.ZOOM,
                        label = "Zoom Map",
                        x = 14f, y = 20f,
                        radius = 0.09f,
                        primaryKey = "I",
                        secondaryKey = "O",
                        zoomAmplitude = 50f,
                        categoryTag = "Camera"
                    )
                )
            ),
            KeymapScheme(
                id = "preset_action_rpg",
                name = "Action RPG (Phiêu lưu)",
                gameGenre = "RPG",
                description = "Sơ đồ khám phá thế giới mở: WASD, xoay camera, cuộn chuột zoom, đổi nhân vật 1–4.",
                backdrop = SchemeBackdrop.RPG_CLIFF,
                aspect = CanvasAspect.LANDSCAPE_16_9,
                overlayOpacity = 0.85f,
                showOverlayControls = true,
                isActive = false,
                updatedAt = now - 7200_000L,
                controls = listOf(
                    ControlNode(
                        id = "rpg_dpad",
                        type = ControlType.DPAD,
                        label = "Di chuyển",
                        x = 16f, y = 72f,
                        radius = 0.14f,
                        primaryKey = "WASD",
                        keyUp = "W", keyDown = "S", keyLeft = "A", keyRight = "D"
                    ),
                    ControlNode(
                        id = "rpg_aim",
                        type = ControlType.AIM_PAN_SHOOT,
                        label = "Xoay Camera",
                        x = 58f, y = 48f,
                        primaryKey = "F1",
                        fireKey = "LMB"
                    ),
                    ControlNode(
                        id = "rpg_e",
                        type = ControlType.TAP,
                        label = "Kỹ năng E",
                        x = 76f, y = 78f,
                        primaryKey = "E"
                    ),
                    ControlNode(
                        id = "rpg_q",
                        type = ControlType.TAP,
                        label = "Nộ Q",
                        x = 67f, y = 76f,
                        primaryKey = "Q"
                    ),
                    ControlNode(
                        id = "rpg_dash",
                        type = ControlType.TAP,
                        label = "Lướt",
                        x = 89f, y = 78f,
                        primaryKey = "SHIFT"
                    ),
                    ControlNode(
                        id = "rpg_jump",
                        type = ControlType.TAP,
                        label = "Nhảy",
                        x = 89f, y = 60f,
                        primaryKey = "SPACE"
                    ),
                    ControlNode(
                        id = "rpg_scroll",
                        type = ControlType.SCROLL,
                        label = "Zoom góc nhìn",
                        x = 50f, y = 26f,
                        primaryKey = "MWHEEL"
                    ),
                    ControlNode(
                        id = "rpg_swipe",
                        type = ControlType.SWIPE,
                        label = "Đổi nhanh",
                        x = 88f, y = 30f,
                        primaryKey = "V",
                        swipeDirection = SwipeDirection.LEFT,
                        swipeDistance = 26f
                    ),
                    ControlNode(
                        id = "rpg_p1",
                        type = ControlType.TAP,
                        label = "Tướng 1",
                        x = 92f, y = 18f,
                        primaryKey = "1"
                    )
                )
            ),
            KeymapScheme(
                id = "preset_racing_tilt",
                name = "Đua xe & Tilt (Cảm biến)",
                gameGenre = "Đua xe",
                description = "Mô phỏng nghiêng máy A/D, phanh drift, nitro SPACE và xoay góc nhìn camera.",
                backdrop = SchemeBackdrop.GRID_DARK,
                aspect = CanvasAspect.LANDSCAPE_20_9,
                overlayOpacity = 0.90f,
                showOverlayControls = true,
                isActive = false,
                updatedAt = now - 10800_000L,
                controls = listOf(
                    ControlNode(
                        id = "race_tilt",
                        type = ControlType.TILT,
                        label = "Đánh lái Tilt",
                        x = 22f, y = 66f,
                        radius = 0.12f,
                        primaryKey = "A/D",
                        keyLeft = "A",
                        keyRight = "D",
                        tiltAngle = 55f
                    ),
                    ControlNode(
                        id = "race_brake",
                        type = ControlType.TAP,
                        label = "Phanh / Drift",
                        x = 74f, y = 78f,
                        primaryKey = "S"
                    ),
                    ControlNode(
                        id = "race_nitro",
                        type = ControlType.REPEATED_TAP,
                        label = "Nitro Boost",
                        x = 89f, y = 68f,
                        primaryKey = "SPACE",
                        tapsPerSec = 8f,
                        repeatCount = 4
                    ),
                    ControlNode(
                        id = "race_rotate",
                        type = ControlType.ROTATE,
                        label = "Xoay Camera",
                        x = 50f, y = 30f,
                        primaryKey = "J",
                        secondaryKey = "K"
                    )
                )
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
