package com.example.service

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import com.example.input.KeyCodeMapper
import com.example.model.ControlNode
import com.example.model.ControlType
import com.example.model.KeymapScheme
import java.util.Locale

/**
 * Panda Mouse Pro-style translucent floating panels for adding, binding, and tuning controls
 * directly over the active game window.
 */
object PandaOverlayPanels {

    private val colSurface = Color.parseColor("#F2111720")
    private val colCard = Color.parseColor("#FF19222E")
    private val colCardActive = Color.parseColor("#FF11303E")
    private val colOutline = Color.parseColor("#FF2A384A")
    private val colCyan = Color.parseColor("#FF00D4FF")
    private val colAmber = Color.parseColor("#FFFF8A3D")
    private val colEmerald = Color.parseColor("#FF4ADE80")
    private val colViolet = Color.parseColor("#FFB48EFF")
    private val colCrimson = Color.parseColor("#FFFF5263")
    private val colText = Color.parseColor("#FFEEF4FC")
    private val colMuted = Color.parseColor("#FF93A5BD")

    private fun dp(ctx: Context, v: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), ctx.resources.displayMetrics).toInt()

    fun accentForType(type: ControlType): Int = when (type) {
        ControlType.TAP, ControlType.REPEATED_TAP, ControlType.DPAD, ControlType.MOBA_DPAD -> colCyan
        ControlType.AIM_PAN_SHOOT, ControlType.FREE_LOOK, ControlType.TILT -> colAmber
        ControlType.MOBA_SKILL, ControlType.SWIPE, ControlType.ZOOM, ControlType.EDGE_SCROLL, ControlType.SCROLL, ControlType.ROTATE -> colEmerald
        ControlType.SCRIPT -> colViolet
    }

    private fun glyphForType(type: ControlType): String = when (type) {
        ControlType.TAP -> "A"
        ControlType.REPEATED_TAP -> "⚡"
        ControlType.DPAD -> "✚"
        ControlType.AIM_PAN_SHOOT -> "⌖"
        ControlType.FREE_LOOK -> "◉"
        ControlType.MOBA_DPAD -> "◎"
        ControlType.MOBA_SKILL -> "✦"
        ControlType.SWIPE -> "⇢"
        ControlType.ZOOM -> "⊕"
        ControlType.EDGE_SCROLL -> "↔"
        ControlType.SCROLL -> "⇅"
        ControlType.ROTATE -> "↻"
        ControlType.TILT -> "⬌"
        ControlType.SCRIPT -> "▸"
    }

    private fun panelBackground(ctx: Context, borderColor: Int): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(ctx, 18).toFloat()
            setColor(colSurface)
            setStroke(dp(ctx, 1), borderColor)
        }

    private fun pillChip(
        ctx: Context,
        label: String,
        textColor: Int,
        bgColor: Int = colCard,
        strokeColor: Int = colOutline,
        onClick: () -> Unit
    ): TextView = TextView(ctx).apply {
        text = label
        setTextColor(textColor)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        setPadding(dp(ctx, 11), dp(ctx, 7), dp(ctx, 11), dp(ctx, 7))
        background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(ctx, 10).toFloat()
            setColor(bgColor)
            setStroke(dp(ctx, 1), strokeColor)
        }
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { marginEnd = dp(ctx, 6) }
        setOnClickListener { onClick() }
    }

    /** Panda-style compact 3-column tile picker for adding buttons directly on top of the game. */
    fun buildAddPalettePanel(
        ctx: Context,
        currentCount: Int,
        onPick: (ControlType) -> Unit,
        onDismiss: () -> Unit
    ): View {
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 14), dp(ctx, 12))
            background = panelBackground(ctx, colCyan)
        }

        val header = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(ctx, 8))
        }
        header.addView(TextView(ctx).apply {
            text = "Thêm phím ($currentCount nút • không giới hạn)"
            setTextColor(colText)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        header.addView(pillChip(ctx, "✕", colMuted) { onDismiss() })
        root.addView(header)

        val ordered = listOf(
            ControlType.TAP,
            ControlType.DPAD,
            ControlType.AIM_PAN_SHOOT,
            ControlType.FREE_LOOK,
            ControlType.REPEATED_TAP,
            ControlType.SCRIPT,
            ControlType.MOBA_SKILL,
            ControlType.SWIPE,
            ControlType.ZOOM,
            ControlType.MOBA_DPAD,
            ControlType.EDGE_SCROLL,
            ControlType.SCROLL,
            ControlType.ROTATE,
            ControlType.TILT
        )

        val scroll = ScrollView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(dp(ctx, 300), dp(ctx, 250))
        }
        val gridCol = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }

        ordered.chunked(3).forEach { chunk ->
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(ctx, 8) }
            }
            for (i in 0 until 3) {
                val type = chunk.getOrNull(i)
                if (type == null) {
                    row.addView(View(ctx).apply {
                        layoutParams = LinearLayout.LayoutParams(0, dp(ctx, 1), 1f)
                    })
                    continue
                }
                val accent = accentForType(type)
                val tile = LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setPadding(dp(ctx, 6), dp(ctx, 10), dp(ctx, 6), dp(ctx, 9))
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = dp(ctx, 12).toFloat()
                        setColor(colCard)
                        setStroke(dp(ctx, 1), colOutline)
                    }
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        if (i < 2) marginEnd = dp(ctx, 8)
                    }
                    setOnClickListener {
                        onPick(type)
                        onDismiss()
                    }
                }
                tile.addView(TextView(ctx).apply {
                    text = glyphForType(type)
                    setTextColor(Color.parseColor("#FF07131A"))
                    gravity = Gravity.CENTER
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                    typeface = Typeface.DEFAULT_BOLD
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(accent)
                    }
                    layoutParams = LinearLayout.LayoutParams(dp(ctx, 32), dp(ctx, 32))
                })
                tile.addView(TextView(ctx).apply {
                    text = type.shortTitle
                    setTextColor(colText)
                    gravity = Gravity.CENTER
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                    typeface = Typeface.DEFAULT_BOLD
                    setPadding(0, dp(ctx, 5), 0, 0)
                })
                row.addView(tile)
            }
            gridCol.addView(row)
        }

        scroll.addView(gridCol)
        root.addView(scroll)
        return root
    }

    /** Panda-style Key Bind & Tune Card with live OTG physical key capture, dual-key merge, size & sens sliders. */
    fun buildKeyBindEditorPanel(
        ctx: Context,
        initialNode: ControlNode,
        listenPrimary: Boolean,
        listenSecondary: Boolean,
        onSelectCaptureSlot: (isSecondary: Boolean) -> Unit,
        onNodeChanged: (ControlNode) -> Unit,
        onDuplicate: (ControlNode) -> Unit,
        onDelete: (ControlNode) -> Unit,
        onDismiss: () -> Unit
    ): View {
        var current = initialNode
        val accent = accentForType(current.type)
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 14), dp(ctx, 12))
            background = panelBackground(ctx, accent)
            layoutParams = LinearLayout.LayoutParams(dp(ctx, 310), LinearLayout.LayoutParams.WRAP_CONTENT)
        }

        // Header
        val header = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(TextView(ctx).apply {
            text = current.type.titleVi
            setTextColor(colText)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        header.addView(pillChip(ctx, "✕", colMuted) { onDismiss() })
        root.addView(header)

        // Primary & Secondary key capture slots
        val slotRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(ctx, 10), 0, dp(ctx, 6))
        }
        val primaryLabel = if (listenPrimary) "Nhấn phím OTG…" else current.primaryKey.ifBlank { "Gán phím" }
        slotRow.addView(
            buildKeySlot(ctx, "Phím chính", primaryLabel, listenPrimary, accent) {
                onSelectCaptureSlot(false)
            }
        )
        if (current.type == ControlType.TAP || current.type == ControlType.AIM_PAN_SHOOT || current.type == ControlType.REPEATED_TAP) {
            val secTitle = if (current.type == ControlType.AIM_PAN_SHOOT) "Ngắm ADS" else "Phím phụ"
            val secLabel = if (listenSecondary) "Nhấn phím OTG…" else current.secondaryKey.ifBlank { "Trống" }
            slotRow.addView(
                buildKeySlot(ctx, secTitle, secLabel, listenSecondary, colCyan) {
                    onSelectCaptureSlot(true)
                }
            )
        }
        root.addView(slotRow)

        // Quick-pick key chips
        val keysScroll = HorizontalScrollView(ctx).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(dp(ctx, 290), LinearLayout.LayoutParams.WRAP_CONTENT)
                .apply { topMargin = dp(ctx, 4) }
        }
        val keysRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        val quickKeys = listOf("F1", "LMB", "RMB", "SPACE", "SHIFT", "CTRL", "ALT", "Q", "W", "E", "R", "A", "S", "D", "F", "G", "C", "Z", "X", "V", "TAB", "1", "2", "3", "4") +
            KeyCodeMapper.gamepadKeys
        val activeTarget = if (listenSecondary) current.secondaryKey else current.primaryKey
        quickKeys.forEach { k ->
            val selected = activeTarget == k
            keysRow.addView(
                pillChip(
                    ctx = ctx,
                    label = k,
                    textColor = if (selected) Color.parseColor("#FF07131A") else colText,
                    bgColor = if (selected) accent else colCard,
                    strokeColor = if (selected) accent else colOutline
                ) {
                    current = if (listenSecondary) current.copy(secondaryKey = k) else current.copy(primaryKey = k)
                    onNodeChanged(current)
                }
            )
        }
        if (listenSecondary && current.secondaryKey.isNotBlank()) {
            keysRow.addView(pillChip(ctx, "Bỏ phụ", colCrimson) {
                current = current.copy(secondaryKey = "")
                onNodeChanged(current)
            })
        }
        keysScroll.addView(keysRow)
        root.addView(keysScroll)

        // Size slider
        root.addView(
            buildLabeledSeek(
                ctx = ctx,
                title = "Kích thước nút",
                valueText = "${(current.radius * 1000).toInt()}%",
                progress = ((current.radius - 0.04f) / 0.16f * 100).toInt().coerceIn(0, 100),
                accent = accent
            ) { p, labelTv ->
                val newR = 0.04f + (p / 100f) * 0.16f
                labelTv.text = "${(newR * 1000).toInt()}%"
                current = current.copy(radius = newR)
                onNodeChanged(current)
            }
        )

        // Sensitivity X/Y sliders for FPS Aim & Free Look
        if (current.type == ControlType.AIM_PAN_SHOOT || current.type == ControlType.FREE_LOOK) {
            root.addView(
                buildLabeledSeek(
                    ctx = ctx,
                    title = "Độ nhạy ngang (X)",
                    valueText = String.format(Locale.US, "%.2fx", current.sensitivityX),
                    progress = ((current.sensitivityX - 0.3f) / 3.7f * 100).toInt().coerceIn(0, 100),
                    accent = colAmber
                ) { p, labelTv ->
                    val valX = 0.3f + (p / 100f) * 3.7f
                    labelTv.text = String.format(Locale.US, "%.2fx", valX)
                    current = current.copy(sensitivityX = valX)
                    onNodeChanged(current)
                }
            )
            root.addView(
                buildLabeledSeek(
                    ctx = ctx,
                    title = "Độ nhạy dọc (Y)",
                    valueText = String.format(Locale.US, "%.2fx", current.sensitivityY),
                    progress = ((current.sensitivityY - 0.3f) / 3.7f * 100).toInt().coerceIn(0, 100),
                    accent = colAmber
                ) { p, labelTv ->
                    val valY = 0.3f + (p / 100f) * 3.7f
                    labelTv.text = String.format(Locale.US, "%.2fx", valY)
                    current = current.copy(sensitivityY = valY)
                    onNodeChanged(current)
                }
            )
        }

        // Actions
        val actions = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            setPadding(0, dp(ctx, 10), 0, 0)
        }
        actions.addView(pillChip(ctx, "Nhân bản", colCyan) {
            onDuplicate(current)
            onDismiss()
        })
        actions.addView(pillChip(ctx, "Xóa nút", colCrimson) {
            onDelete(current)
            onDismiss()
        })
        actions.addView(
            pillChip(
                ctx = ctx,
                label = "Xong",
                textColor = Color.parseColor("#FF052010"),
                bgColor = colEmerald,
                strokeColor = colEmerald
            ) { onDismiss() }
        )
        root.addView(actions)
        return root
    }

    /** GG Mouse Pro 3-style scrollable Overlay Settings Card with sensitivity X/Y, acceleration, ADS, presets & USB OTG status. */
    fun buildSettingsPanel(
        ctx: Context,
        scheme: KeymapScheme?,
        shizukuReady: Boolean,
        readerActive: Boolean,
        otgMouseConnected: Boolean,
        eventCount: Long,
        engineError: String?,
        onSchemeChanged: (KeymapScheme) -> Unit,
        onToggleMapping: () -> Unit,
        onToggleTouchPassThrough: () -> Unit,
        onAimSensXChanged: (Float) -> Unit,
        onAimSensYChanged: (Float) -> Unit,
        onMouseAccelChanged: (Int) -> Unit,
        onAdsMultChanged: (Float) -> Unit,
        onCursorSpeedChanged: (Float) -> Unit,
        onApplySensitivityPreset: (x: Float, y: Float, accel: Int, ads: Float) -> Unit,
        onClearAllNodes: () -> Unit,
        onDismiss: () -> Unit
    ): View {
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 14), dp(ctx, 12))
            background = panelBackground(ctx, colCyan)
            layoutParams = LinearLayout.LayoutParams(dp(ctx, 316), LinearLayout.LayoutParams.WRAP_CONTENT)
        }

        val header = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(ctx, 6))
        }
        header.addView(TextView(ctx).apply {
            text = "Cài đặt & Chỉnh nhạy"
            setTextColor(colText)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        header.addView(pillChip(ctx, "✕", colMuted) { onDismiss() })
        root.addView(header)

        val scroll = ScrollView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(ctx, 270)
            )
        }
        val body = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
        }

        // Quick toggle chips row
        val toggleRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, dp(ctx, 6))
        }
        val showOverlay = scheme?.showOverlayControls ?: true
        val mappingOn = KeyMapRuntimeBus.mappingEnabled.value
        val nodeCount = scheme?.controls?.size ?: 0
        toggleRow.addView(
            pillChip(
                ctx = ctx,
                label = if (showOverlay) "Hiện phím: BẬT" else "Hiện phím: TẮT",
                textColor = if (showOverlay) colCyan else colMuted,
                strokeColor = if (showOverlay) colCyan else colOutline
            ) {
                if (scheme != null) onSchemeChanged(scheme.copy(showOverlayControls = !showOverlay))
            }
        )
        toggleRow.addView(
            pillChip(
                ctx = ctx,
                label = if (mappingOn) "Map: BẬT" else "Map: TẮT",
                textColor = if (mappingOn) colEmerald else colCrimson,
                strokeColor = if (mappingOn) colEmerald else colCrimson
            ) { onToggleMapping() }
        )
        body.addView(toggleRow)

        val clearRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, dp(ctx, 8))
        }
        val ptEnabled = KeyMapRuntimeBus.touchPassThroughEnabled.value
        val ptActive = KeyMapRuntimeBus.touchPassThroughActive.value
        clearRow.addView(
            pillChip(
                ctx = ctx,
                label = if (ptEnabled) {
                    if (ptActive) "Xuyên lớp phủ (Shizuku): BẬT" else "Xuyên lớp phủ: BẬT (≤78%)"
                } else {
                    "Xuyên lớp phủ: TẮT"
                },
                textColor = if (ptEnabled) colEmerald else colMuted,
                bgColor = if (ptEnabled) colCardActive else colCard,
                strokeColor = if (ptEnabled) colEmerald else colOutline
            ) { onToggleTouchPassThrough() }
        )
        clearRow.addView(
            pillChip(
                ctx = ctx,
                label = if (nodeCount > 0) "Xóa ($nodeCount)" else "0 nút",
                textColor = if (nodeCount > 0) colCrimson else colMuted,
                strokeColor = if (nodeCount > 0) colCrimson else colOutline
            ) {
                if (nodeCount > 0) onClearAllNodes()
            }
        )
        body.addView(clearRow)

        // One-tap GG Mouse Pro 3 sensitivity presets
        body.addView(TextView(ctx).apply {
            text = "Mức nhạy gợi ý (GG Mouse Pro)"
            setTextColor(colText)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(ctx, 2), 0, dp(ctx, 5))
        })
        val presetRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, dp(ctx, 4))
        }
        presetRow.addView(pillChip(ctx, "Êm", colCyan) {
            onApplySensitivityPreset(1.00f, 0.90f, 4, 0.55f)
        })
        presetRow.addView(pillChip(ctx, "Free Fire (Chuẩn)", colEmerald, colCardActive, colEmerald) {
            onApplySensitivityPreset(1.35f, 1.20f, 6, 0.65f)
        })
        presetRow.addView(pillChip(ctx, "Nhanh (Kéo tâm)", colAmber) {
            onApplySensitivityPreset(1.85f, 1.70f, 8, 0.80f)
        })
        body.addView(presetRow)

        // Global Aim Sensitivity X
        val sensX = KeyMapRuntimeBus.aimSensX.value
        body.addView(
            buildLabeledSeek(
                ctx = ctx,
                title = "Nhạy ngang (X - xoay trái/phải)",
                valueText = String.format(Locale.US, "%.2fx", sensX),
                progress = ((sensX - 0.2f) / 3.8f * 100).toInt().coerceIn(0, 100),
                accent = colAmber
            ) { p, tv ->
                val v = 0.2f + (p / 100f) * 3.8f
                tv.text = String.format(Locale.US, "%.2fx", v)
                onAimSensXChanged(v)
            }
        )

        // Global Aim Sensitivity Y
        val sensY = KeyMapRuntimeBus.aimSensY.value
        body.addView(
            buildLabeledSeek(
                ctx = ctx,
                title = "Nhạy dọc (Y - kéo tâm lên)",
                valueText = String.format(Locale.US, "%.2fx", sensY),
                progress = ((sensY - 0.2f) / 3.8f * 100).toInt().coerceIn(0, 100),
                accent = colAmber
            ) { p, tv ->
                val v = 0.2f + (p / 100f) * 3.8f
                tv.text = String.format(Locale.US, "%.2fx", v)
                onAimSensYChanged(v)
            }
        )

        // Mouse Acceleration (0..10)
        val accel = KeyMapRuntimeBus.mouseAccel.value
        body.addView(
            buildLabeledSeek(
                ctx = ctx,
                title = "Gia tốc chuột (gợi ý: 6–8)",
                valueText = "$accel / 10",
                progress = (accel * 10).coerceIn(0, 100),
                accent = colViolet
            ) { p, tv ->
                val v = ((p + 5) / 10).coerceIn(0, 10)
                tv.text = "$v / 10"
                onMouseAccelChanged(v)
            }
        )

        // Scoped / ADS Sensitivity multiplier (RMB)
        val ads = KeyMapRuntimeBus.adsSensMultiplier.value
        body.addView(
            buildLabeledSeek(
                ctx = ctx,
                title = "Nhạy khi ngắm ADS (giữ RMB)",
                valueText = String.format(Locale.US, "%.0f%%", ads * 100f),
                progress = ((ads - 0.25f) / 1.25f * 100).toInt().coerceIn(0, 100),
                accent = colEmerald
            ) { p, tv ->
                val v = 0.25f + (p / 100f) * 1.25f
                tv.text = String.format(Locale.US, "%.0f%%", v * 100f)
                onAdsMultChanged(v)
            }
        )

        // OTG cursor speed slider
        val curSpeed = KeyMapRuntimeBus.cursorSpeed.value
        body.addView(
            buildLabeledSeek(
                ctx = ctx,
                title = "Tốc độ con trỏ chuột (khi mở F1)",
                valueText = String.format(Locale.US, "%.2fx", curSpeed),
                progress = ((curSpeed - 0.6f) / 2.9f * 100).toInt().coerceIn(0, 100),
                accent = colCyan
            ) { p, tv ->
                val v = 0.6f + (p / 100f) * 2.9f
                tv.text = String.format(Locale.US, "%.2fx", v)
                onCursorSpeedChanged(v)
            }
        )

        // Overlay opacity slider
        val opacity = scheme?.overlayOpacity ?: 0.85f
        body.addView(
            buildLabeledSeek(
                ctx = ctx,
                title = "Độ mờ phím",
                valueText = "${(opacity * 100).toInt()}%",
                progress = ((opacity - 0.1f) / 0.9f * 100).toInt().coerceIn(0, 100),
                accent = colCyan
            ) { p, tv ->
                val v = 0.1f + (p / 100f) * 0.9f
                tv.text = "${(v * 100).toInt()}%"
                if (scheme != null) onSchemeChanged(scheme.copy(overlayOpacity = v))
            }
        )

        // Live compact diagnostic footer
        val statusBox = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(ctx, 10), dp(ctx, 8), dp(ctx, 10), dp(ctx, 8))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(ctx, 10).toFloat()
                setColor(colCard)
                setStroke(dp(ctx, 1), colOutline)
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(ctx, 10) }
        }
        val statusColor = if (shizukuReady && readerActive) colEmerald else colAmber
        statusBox.addView(TextView(ctx).apply {
            text = "Shizuku: ${if (shizukuReady) "OK" else "Chưa bật"} • OTG ngoài: ${if (otgMouseConnected) "Đã cắm" else "Chưa cắm"}"
            setTextColor(statusColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            typeface = Typeface.DEFAULT_BOLD
        })
        statusBox.addView(TextView(ctx).apply {
            val ptText = if (KeyMapRuntimeBus.touchPassThroughActive.value) "Đã mở (Shizuku)"
            else if (KeyMapRuntimeBus.touchPassThroughEnabled.value) "Đang bật (alpha ≤78%)"
            else "Đang tắt"
            text = "Chạm xuyên lớp phủ: $ptText"
            setTextColor(if (KeyMapRuntimeBus.touchPassThroughEnabled.value) colEmerald else colMuted)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.8f)
            setPadding(0, dp(ctx, 2), 0, 0)
        })
        statusBox.addView(TextView(ctx).apply {
            text = "Chỉ nhận cáp OTG ngoài (USB) • Bỏ qua phím ảo máy"
            setTextColor(colCyan)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.8f)
            setPadding(0, dp(ctx, 2), 0, 0)
        })
        statusBox.addView(TextView(ctx).apply {
            text = "Bộ đọc: ${if (readerActive) "Đang chạy ($eventCount sự kiện)" else "Đang chờ OTG"} • F1 ẩn/hiện chuột"
            setTextColor(colMuted)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.8f)
            setPadding(0, dp(ctx, 2), 0, 0)
        })
        if (!engineError.isNullOrBlank()) {
            statusBox.addView(TextView(ctx).apply {
                text = "Chi tiết: $engineError"
                setTextColor(colCrimson)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.8f)
                setPadding(0, dp(ctx, 3), 0, 0)
            })
        }
        body.addView(statusBox)
        scroll.addView(body)
        root.addView(scroll)
        return root
    }

    private fun buildKeySlot(
        ctx: Context,
        title: String,
        value: String,
        active: Boolean,
        accent: Int,
        onClick: () -> Unit
    ): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        setPadding(dp(ctx, 10), dp(ctx, 8), dp(ctx, 10), dp(ctx, 8))
        background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(ctx, 12).toFloat()
            setColor(if (active) colCardActive else colCard)
            setStroke(dp(ctx, if (active) 2 else 1), if (active) accent else colOutline)
        }
        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginEnd = dp(ctx, 6)
        }
        setOnClickListener { onClick() }
        addView(TextView(ctx).apply {
            text = title
            setTextColor(colMuted)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
        })
        addView(TextView(ctx).apply {
            text = value
            setTextColor(if (active) accent else colText)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.MONOSPACE
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, dp(ctx, 2), 0, 0)
        })
    }

    private fun buildLabeledSeek(
        ctx: Context,
        title: String,
        valueText: String,
        progress: Int,
        accent: Int,
        onChanged: (progress: Int, valueTv: TextView) -> Unit
    ): LinearLayout {
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(ctx, 8), 0, 0)
        }
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        row.addView(TextView(ctx).apply {
            text = title
            setTextColor(colMuted)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        val valueTv = TextView(ctx).apply {
            text = valueText
            setTextColor(accent)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            typeface = Typeface.MONOSPACE
            setTypeface(typeface, Typeface.BOLD)
        }
        row.addView(valueTv)
        col.addView(row)

        col.addView(SeekBar(ctx).apply {
            max = 100
            this.progress = progress
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, p: Int, fromUser: Boolean) {
                    if (fromUser) onChanged(p, valueTv)
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        })
        return col
    }
}
