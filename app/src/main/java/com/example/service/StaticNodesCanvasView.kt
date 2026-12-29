package com.example.service

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.TypedValue
import android.view.View
import com.example.model.ControlType
import com.example.model.KeymapScheme

/**
 * Ultra-lightweight single-View canvas renderer for Play Mode.
 * Draws hundreds or thousands of keymapping nodes smoothly in a single pass
 * instead of allocating thousands of Android View objects.
 */
class StaticNodesCanvasView(context: Context) : View(context) {

    private var scheme: KeymapScheme? = null

    private val density = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 1f, resources.displayMetrics)
    private val rect = RectF()

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#DD0B0F14")
        style = Paint.Style.FILL
    }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * density
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }

    fun setScheme(newScheme: KeymapScheme?) {
        scheme = newScheme
        postInvalidateOnAnimation()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val s = scheme ?: return
        if (!s.showOverlayControls) return

        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val shortSide = minOf(w, h)
        val alphaInt = (s.overlayOpacity.coerceIn(0.1f, 1f) * 255).toInt()
        val minPx = 44f * density
        val maxPx = 148f * density

        fillPaint.alpha = (alphaInt * 0.85f).toInt().coerceIn(20, 235)
        textPaint.alpha = alphaInt

        for (node in s.controls) {
            if (!node.showOnOverlay) continue
            val sizePx = (shortSide * (node.radius * 2f)).coerceIn(minPx, maxPx)
            val half = sizePx / 2f
            val cx = (w * (node.x / 100f)).coerceIn(half, (w - half).coerceAtLeast(half))
            val cy = (h * (node.y / 100f)).coerceIn(half, (h - half).coerceAtLeast(half))

            strokePaint.color = PandaOverlayPanels.accentForType(node.type)
            strokePaint.alpha = alphaInt

            if (node.type == ControlType.SWIPE || node.type == ControlType.TILT) {
                rect.set(cx - half, cy - half, cx + half, cy + half)
                val r = 12f * density
                canvas.drawRoundRect(rect, r, r, fillPaint)
                canvas.drawRoundRect(rect, r, r, strokePaint)
            } else {
                canvas.drawCircle(cx, cy, half, fillPaint)
                canvas.drawCircle(cx, cy, half, strokePaint)
            }

            val label = when (node.type) {
                ControlType.DPAD -> "${node.keyUp}\n${node.keyLeft}·${node.keyRight}\n${node.keyDown}"
                ControlType.AIM_PAN_SHOOT -> {
                    val extras = listOf(node.fireKey, node.secondaryKey).filter { it.isNotBlank() }.joinToString("·")
                    "⌖ ${node.primaryKey}\n$extras"
                }
                ControlType.FREE_LOOK -> "◉\n${node.primaryKey}"
                ControlType.TAP -> if (node.secondaryKey.isNotBlank()) "${node.primaryKey}\n/${node.secondaryKey}" else node.primaryKey.ifBlank { "?" }
                else -> node.primaryKey.ifBlank { "?" }
            }
            val lines = label.split('\n')
            val sp = when (node.type) {
                ControlType.DPAD -> 8.5f
                ControlType.AIM_PAN_SHOOT -> 9f
                else -> if (label.length > 4) 9f else 11f
            }
            textPaint.textSize = sp * density
            val lineHeight = textPaint.fontSpacing
            val startY = cy - ((lines.size - 1) * lineHeight) / 2f - (textPaint.descent() + textPaint.ascent()) / 2f
            for (idx in lines.indices) {
                canvas.drawText(lines[idx], cx, startY + idx * lineHeight, textPaint)
            }
        }
    }
}
