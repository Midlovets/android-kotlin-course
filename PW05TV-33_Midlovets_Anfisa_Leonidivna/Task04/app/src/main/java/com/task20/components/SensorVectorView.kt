package com.task20.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun SensorVectorView(
    ax: Float,
    ay: Float,
    gz: Float,
    accelColor: Color,
    gyroColor: Color,
    scale: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier) {
        val c = Offset(size.width / 2, size.height / 2)
        val radius = min(size.width, size.height) / 2 * 0.85f

        // Grid rings & crosshairs
        for (k in 1..3) {
            drawCircle(Color(0xFFCBD5E1), radius * k / 3f, c, style = Stroke(width = 1.5f))
        }
        drawLine(Color(0xFF94A3B8), Offset(c.x - radius, c.y), Offset(c.x + radius, c.y), 1.5f)
        drawLine(Color(0xFF94A3B8), Offset(c.x, c.y - radius), Offset(c.x, c.y + radius), 1.5f)

        // Gyroscope arc
        val sweep = -(gz / 3f).coerceIn(-1f, 1f) * 180f
        val gr = radius * 0.7f
        drawArc(
            gyroColor, startAngle = -90f, sweepAngle = sweep, useCenter = false,
            topLeft = Offset(c.x - gr, c.y - gr), size = Size(gr * 2, gr * 2),
            style = Stroke(width = 10f, cap = StrokeCap.Round)
        )

        // Accelerometer vector
        val k = radius / 9.81f * scale
        val end = Offset(
            (c.x - ax * k).coerceIn(c.x - radius, c.x + radius),
            (c.y + ay * k).coerceIn(c.y - radius, c.y + radius)
        )
        arrow(c, end, accelColor)
        drawCircle(Color(0xFF1E293B), 7f, c)
    }
}

private fun DrawScope.arrow(from: Offset, to: Offset, color: Color) {
    drawLine(color, from, to, strokeWidth = 8f, cap = StrokeCap.Round)
    val angle = atan2(to.y - from.y, to.x - from.x)
    val head = 30f
    for (da in listOf(2.5f, -2.5f)) {
        drawLine(
            color, to,
            Offset(to.x + head * cos(angle + da), to.y + head * sin(angle + da)),
            strokeWidth = 8f, cap = StrokeCap.Round
        )
    }
}
