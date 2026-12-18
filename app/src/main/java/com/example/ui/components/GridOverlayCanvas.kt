package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.GridStyle
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun GridOverlayCanvas(
    rows: Int,
    cols: Int,
    thicknessDp: Float,
    opacity: Float,
    style: GridStyle,
    showCoordinates: Boolean,
    lineColor: Color = Color(0xFFF2A93B),
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val safeRows = rows.coerceIn(2, 16)
    val safeCols = cols.coerceIn(2, 16)
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f) }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val strokePx = thicknessDp.dp.toPx().coerceAtLeast(1f)
        val alpha = opacity.coerceIn(0.05f, 1f)
        val color = lineColor.copy(alpha = alpha)
        val minorColor = lineColor.copy(alpha = alpha * 0.5f)

        val actualRows = if (style == GridStyle.THIRDS) 3 else safeRows
        val actualCols = if (style == GridStyle.THIRDS) 3 else safeCols
        val cellW = w / actualCols
        val cellH = h / actualRows

        // Subtle outer border frame
        drawLine(color, Offset(0f, 0f), Offset(w, 0f), strokeWidth = strokePx * 1.1f)
        drawLine(color, Offset(0f, h), Offset(w, h), strokeWidth = strokePx * 1.1f)
        drawLine(color, Offset(0f, 0f), Offset(0f, h), strokeWidth = strokePx * 1.1f)
        drawLine(color, Offset(w, 0f), Offset(w, h), strokeWidth = strokePx * 1.1f)

        when (style) {
            GridStyle.DOTTED -> {
                for (r in 1 until actualRows) {
                    val y = r * cellH
                    for (c in 1 until actualCols) {
                        val x = c * cellW
                        drawCircle(
                            color = color,
                            radius = (strokePx * 1.9f).coerceAtLeast(3f),
                            center = Offset(x, y)
                        )
                    }
                }
            }
            GridStyle.DIAGONAL -> {
                for (c in 1 until actualCols) {
                    drawLine(color, Offset(c * cellW, 0f), Offset(c * cellW, h), strokeWidth = strokePx)
                }
                for (r in 1 until actualRows) {
                    drawLine(color, Offset(0f, r * cellH), Offset(w, r * cellH), strokeWidth = strokePx)
                }
                // Cross diagonals for symmetrical landmark alignment
                drawLine(minorColor, Offset(0f, 0f), Offset(w, h), strokeWidth = strokePx * 0.9f, pathEffect = dashEffect)
                drawLine(minorColor, Offset(w, 0f), Offset(0f, h), strokeWidth = strokePx * 0.9f, pathEffect = dashEffect)
            }
            GridStyle.STANDARD, GridStyle.THIRDS -> {
                for (c in 1 until actualCols) {
                    val x = c * cellW
                    val isCenter = actualCols % 2 == 0 && c == actualCols / 2
                    drawLine(
                        color = if (isCenter) color else minorColor.copy(alpha = alpha * 0.85f),
                        start = Offset(x, 0f),
                        end = Offset(x, h),
                        strokeWidth = if (isCenter) strokePx * 1.25f else strokePx
                    )
                }
                for (r in 1 until actualRows) {
                    val y = r * cellH
                    val isCenter = actualRows % 2 == 0 && r == actualRows / 2
                    drawLine(
                        color = if (isCenter) color else minorColor.copy(alpha = alpha * 0.85f),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = if (isCenter) strokePx * 1.25f else strokePx
                    )
                }
            }
        }

        if (showCoordinates) {
            val labelStyle = TextStyle(
                color = lineColor.copy(alpha = (alpha + 0.15f).coerceAtMost(0.95f)),
                fontSize = 10.sp,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold
            )
            val colsToLabel = actualCols.coerceAtMost(12)
            val rowsToLabel = actualRows.coerceAtMost(12)
            for (c in 0 until colsToLabel) {
                val colLabel = ('A' + c).toString()
                val measured = textMeasurer.measure(colLabel, style = labelStyle)
                val x = c * cellW + 6.dp.toPx()
                val y = 4.dp.toPx()
                if (x + measured.size.width < w) {
                    drawText(measured, topLeft = Offset(x, y))
                }
            }
            for (r in 0 until rowsToLabel) {
                val rowLabel = (r + 1).toString()
                val measured = textMeasurer.measure(rowLabel, style = labelStyle)
                val x = 6.dp.toPx()
                val y = r * cellH + (if (r == 0) 18.dp.toPx() else 4.dp.toPx())
                if (y + measured.size.height < h) {
                    drawText(measured, topLeft = Offset(x, y))
                }
            }
        }
    }
}
