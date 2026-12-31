package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.util.AppIconOption

/**
 * Vector-exact Canvas rendering of the Chronicle "Calendar-Grid C" monogram logo
 * (bold rounded "C" cradling a 2x2 day grid with 1 highlighted accent "today" circle),
 * kept in lockstep with the adaptive launcher icon drawables.
 */
@Composable
fun ChronicleLogoMark(
    option: AppIconOption,
    modifier: Modifier = Modifier,
    drawBackground: Boolean = true
) {
    Canvas(modifier = modifier) {
        val s = size.minDimension
        if (drawBackground) {
            drawRoundRect(
                color = Color(option.bgColorHex),
                cornerRadius = CornerRadius(s * 0.24f, s * 0.24f)
            )
        }
        val z = if (drawBackground) 0.80f else 0.94f
        fun mx(x: Float): Float = ((54f + (x - 54f) * z) - 21f) / 66f * s
        fun my(y: Float): Float = ((54f + (y - 54f) * z) - 21f) / 66f * s
        val unit = s / 66f * z

        val cx = mx(54.0f)
        val cy = my(54.0f)

        // Bold geometric "C" ring
        val cR = 23.5f * unit
        drawArc(
            color = Color(option.primaryGlyphHex),
            startAngle = 44f,
            sweepAngle = 272f,
            useCenter = false,
            topLeft = Offset(cx - cR, cy - cR),
            size = Size(cR * 2f, cR * 2f),
            style = Stroke(width = 8.2f * unit, cap = StrokeCap.Round)
        )

        // 2x2 calendar day grid inside the C
        val half = 4.3f * unit
        val tileSize = Size(half * 2f, half * 2f)
        val tileCorner = CornerRadius(2.2f * unit, 2.2f * unit)

        drawRoundRect(
            color = Color(option.subtleRingHex),
            topLeft = Offset(mx(48.0f) - half, my(47.5f) - half),
            size = tileSize,
            cornerRadius = tileCorner
        )
        drawCircle(
            color = Color(option.accentHex),
            radius = half,
            center = Offset(mx(61.0f), my(47.5f))
        )
        drawRoundRect(
            color = Color(option.subtleRingHex),
            topLeft = Offset(mx(48.0f) - half, my(60.5f) - half),
            size = tileSize,
            cornerRadius = tileCorner
        )
        drawRoundRect(
            color = Color(option.primaryGlyphHex),
            topLeft = Offset(mx(61.0f) - half, my(60.5f) - half),
            size = tileSize,
            cornerRadius = tileCorner
        )
    }
}
