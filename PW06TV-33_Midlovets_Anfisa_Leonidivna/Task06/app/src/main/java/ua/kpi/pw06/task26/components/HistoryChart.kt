package ua.kpi.pw06.task26.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ua.kpi.pw06.task26.model.MAX_POINTS
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

private fun indexAt(x: Float, width: Int, count: Int): Int {
    if (count == 0 || width == 0) return -1
    val step = width / (MAX_POINTS - 1f)
    val back = ((width - x) / step).roundToInt()
    return (count - 1 - back).coerceIn(0, count - 1)
}

/**
 * Line chart of the last [MAX_POINTS] values. The newest point is on the right.
 * Tap or drag to read a value; the selection follows its time stamp while the chart scrolls.
 */
@Composable
fun HistoryChart(
    values: List<Float>,
    times: List<Long>,
    color: Color,
    fixedMax: Float?,
    unit: String,
    modifier: Modifier = Modifier
) {
    var selectedTime by remember { mutableStateOf<Long?>(null) }
    val timesNow by rememberUpdatedState(times)
    val selected = selectedTime?.let { t -> times.indexOf(t).takeIf { it >= 0 } }

    val grid = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    val cursor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
    val lineColor by animateColorAsState(color, tween(400), label = "chartColor")
    val maxY = fixedMax ?: max(10f, (values.maxOrNull() ?: 0f) * 1.2f)

    fun pick(x: Float, width: Int) {
        val i = indexAt(x, width, timesNow.size)
        selectedTime = if (i >= 0) timesNow[i] else null
    }

    Column(modifier) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(160.dp)
                .pointerInput(Unit) { detectTapGestures { pick(it.x, size.width) } }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { pick(it.x, size.width) }
                    ) { change, _ -> pick(change.position.x, size.width) }
                }
        ) {
            val w = size.width
            val h = size.height
            val step = w / (MAX_POINTS - 1f)
            for (k in 0..4) {
                val y = h * k / 4f
                drawLine(grid, Offset(0f, y), Offset(w, y), 1f)
            }
            if (values.size >= 2) {
                fun px(i: Int) = w - (values.size - 1 - i) * step
                fun py(v: Float) = h - (v / maxY).coerceIn(0f, 1f) * h
                val line = Path()
                values.forEachIndexed { i, v ->
                    if (i == 0) line.moveTo(px(i), py(v)) else line.lineTo(px(i), py(v))
                }
                val area = Path().apply {
                    addPath(line)
                    lineTo(px(values.lastIndex), h)
                    lineTo(px(0), h)
                    close()
                }
                drawPath(area, Brush.verticalGradient(listOf(lineColor.copy(alpha = 0.35f), lineColor.copy(alpha = 0f))))
                drawPath(line, lineColor, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                selected?.let {
                    drawLine(cursor, Offset(px(it), 0f), Offset(px(it), h), 1.5.dp.toPx())
                    drawCircle(lineColor, 5.dp.toPx(), Offset(px(it), py(values[it])))
                }
            }
        }
        val latest = times.lastOrNull() ?: 0L
        Text(
            text = selected?.let {
                String.format(Locale.getDefault(), "%.1f %s · %d с тому", values[it], unit, (latest - times[it]) / 1000)
            } ?: "Торкніться графіка або проведіть пальцем, щоб побачити значення",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
        )
        Text(
            text = String.format(Locale.getDefault(), "Шкала: 0–%.0f %s · вікно %d вимірювань", maxY, unit, MAX_POINTS),
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
        )
    }
}
