package com.example.model

import androidx.annotation.DrawableRes
import com.example.R

enum class ControlCategory(val labelVi: String) {
    BASIC("Cơ bản"),
    COMBAT("FPS & Chiến đấu"),
    MOBA("MOBA"),
    CAMERA("Camera & Cử chỉ"),
    ADVANCED("Tự động hóa")
}

enum class ControlType(
    val titleVi: String,
    val shortTitle: String,
    val descriptionVi: String,
    val category: ControlCategory,
    val defaultKey: String,
    val defaultRadius: Float = 0.06f,
    val isGroupedPrimary: Boolean = false
) {
    TAP(
        titleVi = "Nút chạm (Chính + Phụ)",
        shortTitle = "Tap / Kép",
        descriptionVi = "1 nút gộp tối đa 2 phím liên quan (vd: Nhảy SPACE / Ngồi C)",
        category = ControlCategory.BASIC,
        defaultKey = "SPACE",
        isGroupedPrimary = true
    ),
    REPEATED_TAP(
        titleVi = "Chạm lặp (Auto-Tap)",
        shortTitle = "Auto Tap",
        descriptionVi = "Gộp chạm thường & chạm nhanh liên tục (nhặt đồ, bắn nhanh)",
        category = ControlCategory.BASIC,
        defaultKey = "F",
        isGroupedPrimary = true
    ),
    DPAD(
        titleVi = "D-Pad (WASD)",
        shortTitle = "WASD",
        descriptionVi = "Di chuyển 8 hướng bằng WASD (nút chạy nhanh SHIFT tách riêng)",
        category = ControlCategory.BASIC,
        defaultKey = "WASD",
        defaultRadius = 0.14f,
        isGroupedPrimary = true
    ),
    AIM_PAN_SHOOT(
        titleVi = "Tâm bắn + Khóa chuột FPS",
        shortTitle = "Aim/Chuột",
        descriptionVi = "Gộp khóa chuột (F1), bắn (LMB) & ngắm (RMB) — Góc soi tách riêng",
        category = ControlCategory.COMBAT,
        defaultKey = "F1",
        defaultRadius = 0.095f,
        isGroupedPrimary = true
    ),
    FREE_LOOK(
        titleVi = "Góc soi (Free Look)",
        shortTitle = "Góc soi",
        descriptionVi = "Nút mắt quan sát xoay góc nhìn tự do tách riêng",
        category = ControlCategory.COMBAT,
        defaultKey = "ALT",
        defaultRadius = 0.068f,
        isGroupedPrimary = true
    ),
    MOBA_DPAD(
        titleVi = "MOBA D-Pad",
        shortTitle = "MOBA Move",
        descriptionVi = "Di chuyển tướng bằng chuột phải quanh tâm hero",
        category = ControlCategory.MOBA,
        defaultKey = "RMB",
        defaultRadius = 0.135f
    ),
    MOBA_SKILL(
        titleVi = "MOBA Skill + Hủy chiêu",
        shortTitle = "Skill Pad",
        descriptionVi = "Gộp tung chiêu định hướng và phím hủy chiêu (SPACE)",
        category = ControlCategory.MOBA,
        defaultKey = "Q",
        defaultRadius = 0.095f,
        isGroupedPrimary = true
    ),
    SWIPE(
        titleVi = "Vuốt / Cử chỉ",
        shortTitle = "Vuốt",
        descriptionVi = "Vuốt theo hướng chỉ định để đổi góc hoặc lướt",
        category = ControlCategory.CAMERA,
        defaultKey = "V",
        defaultRadius = 0.08f
    ),
    ZOOM(
        titleVi = "Zoom (Phóng / Thu)",
        shortTitle = "Zoom",
        descriptionVi = "Gộp phóng to (I) và thu nhỏ (O) 2 ngón vào 1 nút",
        category = ControlCategory.CAMERA,
        defaultKey = "I",
        defaultRadius = 0.10f
    ),
    EDGE_SCROLL(
        titleVi = "Edge Scroll",
        shortTitle = "Edge",
        descriptionVi = "Kéo bản đồ khi đưa con trỏ sát cạnh khung hình",
        category = ControlCategory.CAMERA,
        defaultKey = "EDGE",
        defaultRadius = 0.07f
    ),
    SCROLL(
        titleVi = "Scroll (Wheel)",
        shortTitle = "Cuộn",
        descriptionVi = "Cuộn lên/xuống bằng con lăn chuột hoặc phím",
        category = ControlCategory.CAMERA,
        defaultKey = "MWHEEL",
        defaultRadius = 0.07f
    ),
    ROTATE(
        titleVi = "Rotate (Xoay 2 chiều)",
        shortTitle = "Xoay",
        descriptionVi = "Gộp xoay trái/phải 2 ngón vào 1 nút",
        category = ControlCategory.CAMERA,
        defaultKey = "J",
        defaultRadius = 0.095f
    ),
    TILT(
        titleVi = "Tilt (Nghiêng trái/phải)",
        shortTitle = "Tilt",
        descriptionVi = "Gộp nghiêng máy A/D cho game đua xe",
        category = ControlCategory.ADVANCED,
        defaultKey = "A/D",
        defaultRadius = 0.10f
    ),
    SCRIPT(
        titleVi = "Combo / Script / Macro",
        shortTitle = "Combo",
        descriptionVi = "Gộp nhiều thao tác (đặt keo, nhảy bắn, đổi súng) vào 1 phím",
        category = ControlCategory.ADVANCED,
        defaultKey = "Q",
        defaultRadius = 0.068f,
        isGroupedPrimary = true
    )
}

enum class MobaCastMode(val labelVi: String) {
    QUICK("Tung nhanh"),
    MANUAL("Thủ công"),
    AUTO("Tự động")
}

enum class SwipeDirection(val labelVi: String, val arrow: String) {
    UP("Lên", "↑"),
    DOWN("Xuống", "↓"),
    LEFT("Trái", "←"),
    RIGHT("Phải", "→")
}

enum class CanvasAspect(val labelVi: String, val ratio: Float) {
    LANDSCAPE_16_9("16:9 Ngang", 16f / 9f),
    LANDSCAPE_20_9("20:9 Rộng", 20f / 9f),
    PORTRAIT_9_16("9:16 Dọc", 9f / 16f)
}

enum class SchemeBackdrop(
    val labelVi: String,
    @DrawableRes val drawableRes: Int?
) {
    FPS_ARENA("Đấu trường FPS", R.drawable.img_backdrop_fps),
    MOBA_LANE("Bản đồ MOBA", R.drawable.img_backdrop_moba),
    RPG_CLIFF("Thế giới RPG", R.drawable.img_backdrop_rpg),
    GRID_DARK("Lưới tối kỹ thuật", null),
    CUSTOM_URI("Ảnh từ thư viện", null)
}

data class ControlNode(
    val id: String,
    val type: ControlType,
    val label: String,
    val x: Float, // 0f..100f percent
    val y: Float, // 0f..100f percent
    val radius: Float = type.defaultRadius, // 0.04f..0.24f fraction of shorter side
    val primaryKey: String = type.defaultKey,
    val secondaryKey: String = "",
    val keyUp: String = "W",
    val keyDown: String = "S",
    val keyLeft: String = "A",
    val keyRight: String = "D",
    val modifierKey: String = "SHIFT",
    val fireKey: String = "LMB",
    val cancelKey: String = "SPACE",
    val gamepadButton: String = "",
    val sensitivityX: Float = 1.0f,
    val sensitivityY: Float = 0.85f,
    val repeatCount: Int = 5,
    val tapsPerSec: Float = 10f,
    val holdMode: Boolean = false,
    val speed: Float = 1.0f,
    val activationDelayMs: Int = 0,
    val mobaCastMode: MobaCastMode = MobaCastMode.QUICK,
    val swipeDirection: SwipeDirection = SwipeDirection.RIGHT,
    val swipeDistance: Float = 22f,
    val zoomAmplitude: Float = 45f,
    val edgeMargin: Float = 6f,
    val tiltAngle: Float = 45f,
    val tweaks: Int = 16450,
    val scriptBody: String = "tap 50 50\nwait 120\ntap 75 75",
    val showOnOverlay: Boolean = true,
    val categoryTag: String = ""
)

data class KeymapScheme(
    val id: String,
    val name: String,
    val gameGenre: String,
    val description: String,
    val backdrop: SchemeBackdrop,
    val customBackdropUri: String? = null,
    val aspect: CanvasAspect = CanvasAspect.LANDSCAPE_16_9,
    val overlayOpacity: Float = 0.88f,
    val showOverlayControls: Boolean = true,
    val isActive: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis(),
    val controls: List<ControlNode> = emptyList()
)

enum class MacroStepType(val labelVi: String) {
    TAP("Chạm"),
    SWIPE("Vuốt"),
    WAIT("Chờ"),
    KEY("Phím")
}

data class MacroStep(
    val id: String,
    val type: MacroStepType,
    val x: Float = 50f,
    val y: Float = 50f,
    val endX: Float = 50f,
    val endY: Float = 50f,
    val delayMs: Long = 100L,
    val durationMs: Long = 80L,
    val keyLabel: String = ""
)

data class MacroRecord(
    val id: String,
    val name: String,
    val triggerKey: String = "F5",
    val repeatCount: Int = 1,
    val infiniteLoop: Boolean = false,
    val speedMultiplier: Float = 1.0f,
    val intervalMs: Long = 200L,
    val stopOnLoop: Boolean = true,
    val steps: List<MacroStep> = emptyList(),
    val createdAt: Long = System.currentTimeMillis()
)

enum class SimColorRole {
    CYAN, AMBER, EMERALD, VIOLET, CRIMSON
}

data class SimulationEvent(
    val id: Long,
    val timestampMs: Long,
    val source: String,
    val controlLabel: String,
    val detail: String,
    val x: Float,
    val y: Float,
    val endX: Float? = null,
    val endY: Float? = null,
    val colorRole: SimColorRole = SimColorRole.CYAN
)

data class TouchRipple(
    val id: Long,
    val x: Float,
    val y: Float,
    val endX: Float? = null,
    val endY: Float? = null,
    val label: String,
    val colorRole: SimColorRole,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class GameApp(
    val packageName: String,
    val displayName: String,
    val linkedSchemeId: String? = null,
    val lastLaunchedAt: Long = 0L,
    val addedAt: Long = System.currentTimeMillis()
)

enum class AppDestination(val route: String) {
    GAMES("games"),
    EDITOR("editor"),
    SCHEMES("schemes"),
    MACROS("macros")
}
