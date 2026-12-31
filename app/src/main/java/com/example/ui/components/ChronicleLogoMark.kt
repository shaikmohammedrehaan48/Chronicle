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
 * Vector-exact Canvas rendering of the Chronicle monogram logo ("C" + halo arc + moment dot),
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
        // Map adaptive safe-zone coordinates (21..87 -> 66 units) onto canvas size with slight breathing margin.
        val z = if (drawBackground) 0.78f else 0.94f
        fun mx(x: Float): Float = ((54f + (x - 54f) * z) - 21f) / 66f * s
        fun my(y: Float): Float = ((54f + (y - 54f) * z) - 21f) / 66f * s
        val unit = s / 66f * z

        val cx = mx(51.5f)
        val cy = my(54.0f)

        // Subtle outer framing halo arc
        val haloR = 29.0f * unit
        drawArc(
            color = Color(option.subtleRingHex),
            startAngle = 62f,
            sweepAngle = 236f,
            useCenter = false,
            topLeft = Offset(cx - haloR, cy - haloR),
            size = Size(haloR * 2f, haloR * 2f),
            style = Stroke(width = 1.6f * unit, cap = StrokeCap.Round)
        )

        // Bold geometric "C" monogram
        val cR = 20.5f * unit
        drawArc(
            color = Color(option.primaryGlyphHex),
            startAngle = 46f,
            sweepAngle = 268f,
            useCenter = false,
            topLeft = Offset(cx - cR, cy - cR),
            size = Size(cR * 2f, cR * 2f),
            style = Stroke(width = 9.0f * unit, cap = StrokeCap.Round)
        )

        // Accent moment / logged-day dot
        drawCircle(
            color = Color(option.accentHex),
            radius = 5.6f * unit,
            center = Offset(mx(71.0f), my(54.0f))
        )
    }
}
