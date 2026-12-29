package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.example.MainActivity
import com.example.data.KeymapDatabase
import com.example.data.KeymapRepository
import com.example.input.KeyCodeMapper
import com.example.model.ControlNode
import com.example.model.ControlType
import com.example.model.KeymapScheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.abs

class OverlayControlService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var windowManager: WindowManager
    private lateinit var repository: KeymapRepository

    private var nodesLayer: FrameLayout? = null
    private var toolbarView: View? = null
    private var toolbarParams: WindowManager.LayoutParams? = null
    private var popupPanel: View? = null

    private var currentScheme: KeymapScheme? = null
    private var editMode = false
    private var toolbarExpanded = false
    private var activeGameName: String = "Game"
    private var selectedNodeId: String? = null

    // Theme hex constants matching Obsidian & Electric Cyan Studio
    private val colObsidian = Color.parseColor("#E60B0F14")
    private val colSurface = Color.parseColor("#F0131922")
    private val colSurfaceHigh = Color.parseColor("#FF1C2532")
    private val colOutline = Color.parseColor("#FF2D3B4E")
    private val colCyan = Color.parseColor("#FF00D4FF")
    private val colAmber = Color.parseColor("#FFFF8A3D")
    private val colEmerald = Color.parseColor("#FF4ADE80")
    private val colViolet = Color.parseColor("#FFB48EFF")
    private val colCrimson = Color.parseColor("#FFFF5263")
    private val colText = Color.parseColor("#FFEEF4FC")
    private val colMuted = Color.parseColor("#FF93A5BD")

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        repository = KeymapRepository(KeymapDatabase.getInstance(applicationContext).keymapDao())
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Vui lòng cấp quyền hiển thị trên ứng dụng khác", Toast.LENGTH_SHORT).show()
            stopSelf()
            return START_NOT_STICKY
        }

        startForeground(NOTIFICATION_ID, buildNotification())
        KeyMapRuntimeBus.setOverlayRunning(true)

        val schemeId = intent?.getStringExtra(EXTRA_SCHEME_ID)
        activeGameName = intent?.getStringExtra(EXTRA_GAME_NAME) ?: "Game"
        editMode = intent?.getBooleanExtra(EXTRA_EDIT_MODE, false) ?: false
        toolbarExpanded = editMode

        scope.launch {
            val loaded = if (schemeId != null) {
                repository.getSchemeById(schemeId)
            } else {
                KeyMapRuntimeBus.activeScheme.value ?: repository.schemes.first().firstOrNull { it.isActive }
                    ?: repository.schemes.first().firstOrNull()
            }
            currentScheme = loaded
            if (loaded != null) {
                KeyMapRuntimeBus.setActiveScheme(loaded)
            }
            attachOrRefreshOverlays()
        }

        // Keep syncing when UI edits scheme externally
        scope.launch {
            KeyMapRuntimeBus.activeScheme.collect { busScheme ->
                if (busScheme != null && busScheme.id == currentScheme?.id && !editMode) {
                    currentScheme = busScheme
                    renderNodes()
                }
            }
        }

        return START_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        renderNodes()
        toolbarView?.let { tv ->
            toolbarParams?.let { lp ->
                val (_, h) = screenSizePx()
                lp.y = lp.y.coerceIn(0, (h - dp(120)).coerceAtLeast(0))
                runCatching { windowManager.updateViewLayout(tv, lp) }
            }
        }
    }

    private fun overlayWindowType(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
    }

    private fun attachOrRefreshOverlays() {
        ensureNodesLayer()
        ensureToolbar()
        renderNodes()
        renderToolbarContent()
    }

    private fun ensureNodesLayer() {
        if (nodesLayer != null) {
            updateNodesLayerTouchability()
            return
        }
        val frame = FrameLayout(this)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayWindowType(),
            nodesWindowFlags(),
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        nodesLayer = frame
        windowManager.addView(frame, params)
    }

    private fun nodesWindowFlags(): Int {
        val base = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        return if (editMode) base else base or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
    }

    private fun updateNodesLayerTouchability() {
        val frame = nodesLayer ?: return
        val lp = frame.layoutParams as WindowManager.LayoutParams
        lp.flags = nodesWindowFlags()
        runCatching { windowManager.updateViewLayout(frame, lp) }
    }

    private fun renderNodes() {
        val frame = nodesLayer ?: return
        frame.removeAllViews()
        val scheme = currentScheme ?: return

        if (!scheme.showOverlayControls && !editMode) return

        val (screenW, screenH) = screenSizePx()
        val shortSide = minOf(screenW, screenH).toFloat()

        // Dim veil in Edit Mode so users clearly see they are mapping buttons over the game
        if (editMode) {
            frame.setBackgroundColor(Color.parseColor("#400B0F14"))
        } else {
            frame.setBackgroundColor(Color.TRANSPARENT)
        }

        scheme.controls.forEach { node ->
            if (!node.showOnOverlay && !editMode) return@forEach
            val nodePx = (shortSide * (node.radius * 2f)).toInt().coerceIn(dp(48), dp(148))
            val accent = accentForType(node.type)
            val isSelected = editMode && node.id == selectedNodeId

            val badge = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                alpha = if (editMode) 0.96f else scheme.overlayOpacity.coerceIn(0.1f, 1f)
                background = GradientDrawable().apply {
                    shape = if (node.type == ControlType.SWIPE || node.type == ControlType.TILT) {
                        GradientDrawable.RECTANGLE
                    } else {
                        GradientDrawable.OVAL
                    }
                    if (node.type == ControlType.SWIPE || node.type == ControlType.TILT) {
                        cornerRadius = dp(12).toFloat()
                    }
                    setColor(if (isSelected) Color.parseColor("#CC003B4D") else colObsidian)
                    setStroke(dp(if (isSelected) 3 else 2), if (isSelected) Color.WHITE else accent)
                }
            }

            val keyText = when (node.type) {
                ControlType.DPAD -> "${node.keyUp}\n${node.keyLeft} · ${node.keyRight}\n${node.keyDown}"
                ControlType.AIM_PAN_SHOOT -> {
                    val row2 = listOf(node.secondaryKey, node.cancelKey).filter { it.isNotBlank() }.joinToString("·")
                    if (row2.isNotEmpty()) "⌖ ${node.primaryKey}·${node.fireKey}\n$row2"
                    else "⌖\n${node.primaryKey}/${node.fireKey}"
                }
                ControlType.TILT -> "TILT\n${node.keyLeft}/${node.keyRight}"
                ControlType.TAP -> if (node.secondaryKey.isNotBlank()) "${node.primaryKey}\n/${node.secondaryKey}" else node.primaryKey.ifBlank { "?" }
                else -> node.primaryKey.ifBlank { "?" }
            }
            val tvKey = TextView(this).apply {
                text = keyText
                setTextColor(Color.WHITE)
                typeface = Typeface.MONOSPACE
                setTypeface(typeface, Typeface.BOLD)
                gravity = Gravity.CENTER
                setTextSize(
                    TypedValue.COMPLEX_UNIT_SP,
                    when (node.type) {
                        ControlType.DPAD -> 9f
                        ControlType.AIM_PAN_SHOOT -> 10f
                        else -> if (keyText.length > 4) 9.5f else 12f
                    }
                )
            }
            badge.addView(tvKey)

            if (editMode && node.type != ControlType.DPAD) {
                val tvLabel = TextView(this).apply {
                    text = node.label.take(10)
                    setTextColor(accent)
                    gravity = Gravity.CENTER
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 8f)
                }
                badge.addView(tvLabel)
            }

            val lp = FrameLayout.LayoutParams(nodePx, nodePx).apply {
                leftMargin = (screenW * (node.x / 100f) - nodePx / 2f).toInt()
                    .coerceIn(0, (screenW - nodePx).coerceAtLeast(0))
                topMargin = (screenH * (node.y / 100f) - nodePx / 2f).toInt()
                    .coerceIn(0, (screenH - nodePx).coerceAtLeast(0))
            }

            if (editMode) {
                var downRawX = 0f
                var downRawY = 0f
                var startLeft = 0
                var startTop = 0
                var moved = false
                badge.setOnTouchListener { v, ev ->
                    val currentLp = v.layoutParams as FrameLayout.LayoutParams
                    when (ev.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            downRawX = ev.rawX
                            downRawY = ev.rawY
                            startLeft = currentLp.leftMargin
                            startTop = currentLp.topMargin
                            moved = false
                            selectedNodeId = node.id
                            true
                        }
                        MotionEvent.ACTION_MOVE -> {
                            val dx = ev.rawX - downRawX
                            val dy = ev.rawY - downRawY
                            if (abs(dx) > 6 || abs(dy) > 6) moved = true
                            currentLp.leftMargin = (startLeft + dx.toInt())
                                .coerceIn(0, (screenW - nodePx).coerceAtLeast(0))
                            currentLp.topMargin = (startTop + dy.toInt())
                                .coerceIn(0, (screenH - nodePx).coerceAtLeast(0))
                            v.layoutParams = currentLp
                            true
                        }
                        MotionEvent.ACTION_UP -> {
                            val newXPct = ((currentLp.leftMargin + nodePx / 2f) / screenW.coerceAtLeast(1)) * 100f
                            val newYPct = ((currentLp.topMargin + nodePx / 2f) / screenH.coerceAtLeast(1)) * 100f
                            updateNodeInScheme(node.copy(x = newXPct.coerceIn(3f, 97f), y = newYPct.coerceIn(4f, 96f)))
                            if (!moved) {
                                showQuickNodeEditor(node.copy(x = newXPct, y = newYPct))
                            } else {
                                renderNodes()
                            }
                            true
                        }
                        else -> false
                    }
                }
            }

            frame.addView(badge, lp)
        }
    }

    private fun ensureToolbar() {
        if (toolbarView != null) return
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(10)
            y = dp(90)
        }
        toolbarView = container
        toolbarParams = params
        windowManager.addView(container, params)
    }

    private fun renderToolbarContent() {
        val container = toolbarView as? LinearLayout ?: return
        container.removeAllViews()

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6), dp(6), dp(6), dp(6))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(20).toFloat()
                setColor(colSurface)
                setStroke(dp(1), if (editMode) colAmber else colCyan)
            }
        }

        // Draggable glowing anchor icon (always visible)
        val anchor = TextView(this).apply {
            text = if (editMode) "✎" else "⌘"
            setTextColor(Color.parseColor("#FF002029"))
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(if (editMode) colAmber else colCyan)
            }
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36))
        }
        attachDragAndClick(anchor) {
            toolbarExpanded = !toolbarExpanded
            if (!toolbarExpanded) dismissPopup()
            renderToolbarContent()
        }
        card.addView(anchor)

        if (toolbarExpanded) {
            val scroll = HorizontalScrollView(this).apply {
                isHorizontalScrollBarEnabled = false
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            }
            val bar = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(6), 0, dp(2), 0)
            }

            // Edit / Lock toggle
            bar.addView(chipButton(
                label = if (editMode) "Khóa & Chơi" else "Sửa phím",
                color = if (editMode) colEmerald else colAmber
            ) {
                editMode = !editMode
                selectedNodeId = null
                dismissPopup()
                updateNodesLayerTouchability()
                if (!editMode) persistCurrentScheme(silent = true)
                renderNodes()
                renderToolbarContent()
            })

            // Add individual control button right over the game
            bar.addView(chipButton("+ Thêm nút", colCyan) {
                if (!editMode) {
                    editMode = true
                    updateNodesLayerTouchability()
                    renderNodes()
                    renderToolbarContent()
                }
                showAddControlPalette()
            })

            // Save scheme changes
            if (editMode) {
                bar.addView(chipButton("Lưu", colEmerald) {
                    persistCurrentScheme(silent = false)
                })
            }

            // Eye toggle
            val visible = currentScheme?.showOverlayControls ?: true
            bar.addView(chipButton(if (visible) "Ẩn" else "Hiện", colText) {
                val s = currentScheme ?: return@chipButton
                currentScheme = s.copy(showOverlayControls = !s.showOverlayControls)
                renderNodes()
                renderToolbarContent()
            })

            // Opacity cycle (30% / 60% / 88% / 100%)
            val pct = ((currentScheme?.overlayOpacity ?: 0.88f) * 100).toInt()
            bar.addView(chipButton("${pct}%", colMuted) {
                val s = currentScheme ?: return@chipButton
                val next = when {
                    s.overlayOpacity < 0.4f -> 0.6f
                    s.overlayOpacity < 0.7f -> 0.88f
                    s.overlayOpacity < 0.95f -> 1.0f
                    else -> 0.3f
                }
                currentScheme = s.copy(overlayOpacity = next)
                renderNodes()
                renderToolbarContent()
            })

            // Mapping ON/OFF toggle
            val enabled = KeyMapRuntimeBus.mappingEnabled.value
            bar.addView(chipButton(if (enabled) "Map: BẬT" else "Map: TẮT", if (enabled) colEmerald else colCrimson) {
                KeyMapRuntimeBus.setMappingEnabled(!enabled)
                renderToolbarContent()
            })

            // Open app
            bar.addView(chipButton("App", colCyan) {
                val launch = Intent(this, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                startActivity(launch)
            })

            // Stop overlay
            bar.addView(chipButton("✕", colCrimson) {
                persistCurrentScheme(silent = true)
                stopSelf()
            })

            scroll.addView(bar)
            card.addView(scroll)
        }

        container.addView(card)
    }

    private fun showAddControlPalette() {
        dismissPopup()
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(16).toFloat()
                setColor(colSurface)
                setStroke(dp(1), colCyan)
            }
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(TextView(this).apply {
            text = "Thêm nút lên màn hình game"
            setTextColor(colText)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        header.addView(chipButton("Đóng", colMuted) { dismissPopup() })
        panel.addView(header)

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(270), dp(250))
        }
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val sortedControls = ControlType.entries.sortedByDescending { it.isGroupedPrimary }
        sortedControls.forEach { type ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(10), dp(9), dp(10), dp(9))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(10).toFloat()
                    setColor(colSurfaceHigh)
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(6) }
                setOnClickListener {
                    addNewNode(type)
                    dismissPopup()
                }
            }
            val dot = View(this).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(accentForType(type))
                }
                layoutParams = LinearLayout.LayoutParams(dp(10), dp(10))
            }
            row.addView(dot)
            val txtCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(10), 0, 0, 0)
            }
            txtCol.addView(TextView(this).apply {
                text = type.titleVi
                setTextColor(colText)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                typeface = Typeface.DEFAULT_BOLD
            })
            txtCol.addView(TextView(this).apply {
                text = type.descriptionVi
                setTextColor(colMuted)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            })
            row.addView(txtCol)
            list.addView(row)
        }
        scroll.addView(list)
        panel.addView(scroll)
        showPopup(panel)
    }

    private fun showQuickNodeEditor(node: ControlNode) {
        dismissPopup()
        var current = node
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(16).toFloat()
                setColor(colSurface)
                setStroke(dp(1), accentForType(node.type))
            }
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(TextView(this).apply {
            text = "${current.type.titleVi} • [${current.primaryKey}]"
            setTextColor(colText)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        header.addView(chipButton("Đóng", colMuted) { dismissPopup() })
        panel.addView(header)

        // Size row
        val sizeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, dp(4))
        }
        sizeRow.addView(TextView(this).apply {
            text = "Kích thước:"
            setTextColor(colMuted)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        sizeRow.addView(chipButton("−", colCyan) {
            current = current.copy(radius = (current.radius - 0.015f).coerceAtLeast(0.04f))
            updateNodeInScheme(current)
            renderNodes()
        })
        sizeRow.addView(chipButton("+", colCyan) {
            current = current.copy(radius = (current.radius + 0.015f).coerceAtMost(0.22f))
            updateNodeInScheme(current)
            renderNodes()
        })
        panel.addView(sizeRow)

        // Quick key assign grid
        panel.addView(TextView(this).apply {
            text = "Chọn nhanh phím gán:"
            setTextColor(colMuted)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setPadding(0, dp(6), 0, dp(4))
        })

        val keysScroll = HorizontalScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(270), LinearLayout.LayoutParams.WRAP_CONTENT)
        }
        val keysRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val quickKeys = listOf("SPACE", "LMB", "RMB", "F1", "Q", "W", "E", "R", "A", "S", "D", "F", "G", "C", "Z", "X", "V", "TAB", "SHIFT", "CTRL", "ALT", "1", "2", "3", "4") +
            KeyCodeMapper.gamepadKeys
        quickKeys.forEach { k ->
            keysRow.addView(chipButton(k, if (current.primaryKey == k) colAmber else colText) {
                current = current.copy(primaryKey = k)
                updateNodeInScheme(current)
                persistCurrentScheme(silent = true)
                renderNodes()
                showQuickNodeEditor(current)
            })
        }
        keysScroll.addView(keysRow)
        panel.addView(keysScroll)

        // Delete & Save row
        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            setPadding(0, dp(10), 0, 0)
        }
        actions.addView(chipButton("Xóa nút", colCrimson) {
            val s = currentScheme ?: return@chipButton
            currentScheme = s.copy(controls = s.controls.filterNot { it.id == current.id })
            selectedNodeId = null
            persistCurrentScheme(silent = true)
            dismissPopup()
            renderNodes()
        })
        actions.addView(chipButton("Xong & Lưu", colEmerald) {
            persistCurrentScheme(silent = false)
            dismissPopup()
        })
        panel.addView(actions)

        showPopup(panel)
    }

    private fun showPopup(view: View) {
        dismissPopup()
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }
        popupPanel = view
        windowManager.addView(view, params)
    }

    private fun dismissPopup() {
        popupPanel?.let { runCatching { windowManager.removeView(it) } }
        popupPanel = null
    }

    private fun addNewNode(type: ControlType) {
        val scheme = currentScheme ?: return
        val count = scheme.controls.count { it.type == type }
        val offset = (count % 5) * 5f
        val newNode = ControlNode(
            id = UUID.randomUUID().toString(),
            type = type,
            label = if (count == 0) type.shortTitle else "${type.shortTitle} ${count + 1}",
            x = (50f + offset).coerceIn(15f, 85f),
            y = (50f + offset).coerceIn(18f, 82f),
            radius = type.defaultRadius,
            primaryKey = when (type) {
                ControlType.TAP -> listOf("E", "R", "F", "C", "V", "1", "2", "3").getOrElse(count) { "T" }
                ControlType.MOBA_SKILL -> listOf("Q", "W", "E", "R").getOrElse(count) { "U" }
                else -> type.defaultKey
            }
        )
        currentScheme = scheme.copy(controls = scheme.controls + newNode)
        selectedNodeId = newNode.id
        KeyMapRuntimeBus.setActiveScheme(currentScheme)
        renderNodes()
        persistCurrentScheme(silent = true)
        Toast.makeText(this, "Đã thêm ${type.titleVi} — kéo đến vị trí nút trên game", Toast.LENGTH_SHORT).show()
    }

    private fun updateNodeInScheme(updated: ControlNode) {
        val scheme = currentScheme ?: return
        currentScheme = scheme.copy(
            controls = scheme.controls.map { if (it.id == updated.id) updated else it },
            updatedAt = System.currentTimeMillis()
        )
        KeyMapRuntimeBus.setActiveScheme(currentScheme)
    }

    private fun persistCurrentScheme(silent: Boolean) {
        val scheme = currentScheme ?: return
        val stamped = scheme.copy(updatedAt = System.currentTimeMillis())
        currentScheme = stamped
        KeyMapRuntimeBus.setActiveScheme(stamped)
        scope.launch {
            repository.saveScheme(stamped)
            if (!silent) {
                Toast.makeText(this@OverlayControlService, "Đã lưu sơ đồ \"${stamped.name}\"", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun chipButton(label: String, color: Int, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            setTextColor(color)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(10), dp(7), dp(10), dp(7))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(10).toFloat()
                setColor(colSurfaceHigh)
                setStroke(dp(1), colOutline)
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginEnd = dp(5)
            }
            setOnClickListener { onClick() }
        }
    }

    private fun attachDragAndClick(handle: View, onClick: () -> Unit) {
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var moved = false
        handle.setOnTouchListener { _, ev ->
            val lp = toolbarParams ?: return@setOnTouchListener false
            val tv = toolbarView ?: return@setOnTouchListener false
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.rawX
                    downY = ev.rawY
                    startX = lp.x
                    startY = lp.y
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = ev.rawX - downX
                    val dy = ev.rawY - downY
                    if (abs(dx) > 8 || abs(dy) > 8) moved = true
                    lp.x = (startX + dx.toInt()).coerceAtLeast(0)
                    lp.y = (startY + dy.toInt()).coerceAtLeast(0)
                    runCatching { windowManager.updateViewLayout(tv, lp) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) onClick()
                    true
                }
                else -> false
            }
        }
    }

    private fun accentForType(type: ControlType): Int = when (type) {
        ControlType.TAP, ControlType.REPEATED_TAP, ControlType.DPAD, ControlType.MOBA_DPAD -> colCyan
        ControlType.AIM_PAN_SHOOT, ControlType.FREE_LOOK, ControlType.TILT -> colAmber
        ControlType.MOBA_SKILL, ControlType.SWIPE, ControlType.ZOOM, ControlType.EDGE_SCROLL, ControlType.SCROLL, ControlType.ROTATE -> colEmerald
        ControlType.SCRIPT -> colViolet
    }

    private fun screenSizePx(): Pair<Int, Int> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val b = windowManager.currentWindowMetrics.bounds
            b.width() to b.height()
        } else {
            val m = DisplayMetrics()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getRealMetrics(m)
            m.widthPixels to m.heightPixels
        }
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Thanh nổi KeyMap Studio",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Hiển thị khi thanh ánh xạ phím đang hoạt động trên game."
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this, 1,
            Intent(this, OverlayControlService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE
        )
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return builder
            .setContentTitle("KeyMap Studio đang chạy")
            .setContentText("Lớp phủ phím cho: $activeGameName")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentIntent(openIntent)
            .addAction(Notification.Action.Builder(null, "Dừng", stopIntent).build())
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        super.onDestroy()
        dismissPopup()
        nodesLayer?.let { runCatching { windowManager.removeView(it) } }
        toolbarView?.let { runCatching { windowManager.removeView(it) } }
        nodesLayer = null
        toolbarView = null
        KeyMapRuntimeBus.setOverlayRunning(false)
        scope.cancel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "com.example.ACTION_START_OVERLAY"
        const val ACTION_STOP = "com.example.ACTION_STOP_OVERLAY"
        const val EXTRA_SCHEME_ID = "extra_scheme_id"
        const val EXTRA_GAME_PACKAGE = "extra_game_package"
        const val EXTRA_GAME_NAME = "extra_game_name"
        const val EXTRA_EDIT_MODE = "extra_edit_mode"
        private const val CHANNEL_ID = "keymap_overlay_channel"
        private const val NOTIFICATION_ID = 5021
    }
}
