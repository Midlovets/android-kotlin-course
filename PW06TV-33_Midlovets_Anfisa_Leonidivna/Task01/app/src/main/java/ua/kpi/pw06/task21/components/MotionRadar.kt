package ua.kpi.pw06.task21.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import ua.kpi.pw06.task21.sensors.MotionHub
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Custom radar: the arrow shows the horizontal projection of gravity (it points to the lower edge
 * of the device), the outer arc shows rotation around the Z axis measured by the gyroscope.
 */
@Composable
fun MotionRadar(
    ax: Float,
    ay: Float,
    gz: Float,
    accelColor: Color,
    gyroColor: Color,
    scale: Float,
    modifier: Modifier = Modifier
) {
    val vx by animateFloatAsState(-ax, tween(150), label = "vx")
    val vy by animateFloatAsState(ay, tween(150), label = "vy")
    val sweep by animateFloatAsState((gz * 40f * scale).coerceIn(-180f, 180f), tween(150), label = "sweep")
    val ringColor = MaterialTheme.colorScheme.outlineVariant

    Canvas(modifier = modifier.aspectRatio(1f)) {
        val c = center
        val radius = size.minDimension / 2f - 10.dp.toPx()
        val hair = 1.dp.toPx()

        for (i in 1..3) {
            drawCircle(color = ringColor, radius = radius * i / 3f, center = c, style = Stroke(hair))
        }
        drawLine(ringColor, Offset(c.x - radius, c.y), Offset(c.x + radius, c.y), strokeWidth = hair)
        drawLine(ringColor, Offset(c.x, c.y - radius), Offset(c.x, c.y + radius), strokeWidth = hair)

        drawArc(
            color = gyroColor,
            startAngle = -90f,
            sweepAngle = sweep,
            useCenter = false,
            topLeft = Offset(c.x - radius, c.y - radius),
            size = Size(radius * 2f, radius * 2f),
            style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
        )

        val k = radius / MotionHub.GRAVITY * scale
        var dx = vx * k
        var dy = vy * k
        val len = hypot(dx, dy)
        if (len > radius) {
            dx *= radius / len
            dy *= radius / len
        }
        val tip = Offset(c.x + dx, c.y + dy)
        drawLine(color = accelColor, start = c, end = tip, strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round)
        if (len > 8f) {
            val angle = atan2(dy, dx)
            val head = 12.dp.toPx()
            for (side in listOf(-1f, 1f)) {
                drawLine(
                    color = accelColor,
                    start = tip,
                    end = Offset(tip.x - head * cos(angle + side * 0.5f), tip.y - head * sin(angle + side * 0.5f)),
                    strokeWidth = 4.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
        drawCircle(color = accelColor, radius = 5.dp.toPx(), center = c)
    }
}
