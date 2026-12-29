package com.example.service

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.util.TypedValue
import android.view.View

/**
 * Panda Mouse Pro-style custom in-game mouse cursor overlay.
 * - Hidden completely when no physical OTG mouse is connected.
 * - Shows a crisp cyan-rimmed vector arrow automatically when OTG mouse is plugged in (F1 off).
 * - Switches to a tiny tactical center dot when F1 locks camera aim (Aim/Shoot mode).
 */
class MouseCursorView(context: Context) : View(context) {

    private var cursorX: Float = 400f
    private var cursorY: Float = 240f
    private var aimLocked: Boolean = false
    private var otgConnected: Boolean = false

    private val scale = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        1f,
        resources.displayMetrics
    )

    private val arrowPath = Path()

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF00D4FF")
        style = Paint.Style.STROKE
        strokeWidth = 2.1f * scale
        strokeJoin = Paint.Join.ROUND
    }

    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#AA000000")
        style = Paint.Style.STROKE
        strokeWidth = 4.5f * scale
        strokeJoin = Paint.Join.ROUND
    }

    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#DDFF8A3D")
        style = Paint.Style.FILL
    }

    private val dotRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#AAFFFFFF")
        style = Paint.Style.STROKE
        strokeWidth = 1.25f * scale
    }

    fun updateCursor(x: Float, y: Float, locked: Boolean, hasOtgMouse: Boolean) {
        cursorX = x
        cursorY = y
        aimLocked = locked
        otgConnected = hasOtgMouse
        postInvalidateOnAnimation()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (!otgConnected) return

        if (aimLocked) {
            val cx = width / 2f
            val cy = height / 2f
            canvas.drawCircle(cx, cy, 3.0f * scale, dotPaint)
            canvas.drawCircle(cx, cy, 6.2f * scale, dotRingPaint)
            return
        }

        val s = 1.18f * scale
        arrowPath.reset()
        arrowPath.moveTo(cursorX, cursorY)
        arrowPath.lineTo(cursorX, cursorY + 21f * s)
        arrowPath.lineTo(cursorX + 5.8f * s, cursorY + 16.0f * s)
        arrowPath.lineTo(cursorX + 9.8f * s, cursorY + 23.2f * s)
        arrowPath.lineTo(cursorX + 12.6f * s, cursorY + 21.7f * s)
        arrowPath.lineTo(cursorX + 8.6f * s, cursorY + 14.5f * s)
        arrowPath.lineTo(cursorX + 15.2f * s, cursorY + 14.5f * s)
        arrowPath.close()

        canvas.drawPath(arrowPath, shadowPaint)
        canvas.drawPath(arrowPath, fillPaint)
        canvas.drawPath(arrowPath, strokePaint)
    }
}
