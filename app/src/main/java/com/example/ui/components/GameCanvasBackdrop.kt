package com.example.ui.components

import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import com.example.model.SchemeBackdrop
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.TacticalAmber

@Composable
fun GameCanvasBackdrop(
    backdrop: SchemeBackdrop,
    customUri: String?,
    showGrid: Boolean,
    snapActiveX: Boolean = false,
    snapActiveY: Boolean = false,
    dimAmount: Float = 0.28f,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(
                Brush.linearGradient(
                    listOf(ObsidianBg, SlateSurface, ObsidianBg)
                )
            )
    ) {
        when {
            backdrop == SchemeBackdrop.CUSTOM_URI && !customUri.isNullOrBlank() -> {
                AsyncImage(
                    model = Uri.parse(customUri),
                    contentDescription = "Ảnh nền game tùy chỉnh",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            backdrop.drawableRes != null -> {
                val resId = backdrop.drawableRes
                val previewPainter = if (LocalInspectionMode.current) painterResource(resId) else null
                AsyncImage(
                    model = resId,
                    contentDescription = backdrop.labelVi,
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            else -> {
                // Blueprint dark tactical background
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF152230), ObsidianBg),
                            center = Offset(size.width * 0.5f, size.height * 0.45f),
                            radius = maxOf(size.width, size.height) * 0.72f
                        )
                    )
                }
            }
        }

        // Subtle vignette overlay for keycap legibility
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            ObsidianBg.copy(alpha = dimAmount + 0.12f),
                            ObsidianBg.copy(alpha = dimAmount * 0.6f),
                            ObsidianBg.copy(alpha = dimAmount + 0.18f)
                        )
                    )
                )
        )

        if (showGrid || snapActiveX || snapActiveY) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                if (showGrid) {
                    val gridColor = Color.White.copy(alpha = 0.08f)
                    val majorColor = ElectricCyan.copy(alpha = 0.14f)
                    for (i in 1..9) {
                        val fx = w * (i / 10f)
                        val fy = h * (i / 10f)
                        val isCenter = i == 5
                        drawLine(
                            color = if (isCenter) majorColor else gridColor,
                            start = Offset(fx, 0f),
                            end = Offset(fx, h),
                            strokeWidth = if (isCenter) 1.5f else 1f
                        )
                        drawLine(
                            color = if (isCenter) majorColor else gridColor,
                            start = Offset(0f, fy),
                            end = Offset(w, fy),
                            strokeWidth = if (isCenter) 1.5f else 1f
                        )
                    }
                }
                val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                if (snapActiveX) {
                    drawLine(
                        color = TacticalAmber.copy(alpha = 0.9f),
                        start = Offset(w / 2f, 0f),
                        end = Offset(w / 2f, h),
                        strokeWidth = 2.5f,
                        pathEffect = dash
                    )
                }
                if (snapActiveY) {
                    drawLine(
                        color = TacticalAmber.copy(alpha = 0.9f),
                        start = Offset(0f, h / 2f),
                        end = Offset(w, h / 2f),
                        strokeWidth = 2.5f,
                        pathEffect = dash
                    )
                }
            }
        }
    }
}
