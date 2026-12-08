package com.task19.charts

import android.graphics.Paint as AndroidPaint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.round

/** Тип графіка: лінійний / стовпчиковий / комбінований (стовпчики + лінія тренду). */
enum class ChartMode { LINE, BAR, COMBINED }

/** Відступи області побудови графіка (у dp), спільні для малювання та обробки дотиків. */
private fun plotRect(width: Float, height: Float, d: Density): Rect = with(d) {
    Rect(
        left = 46.dp.toPx(),
        top = 22.dp.toPx(),
        right = width - 12.dp.toPx(),
        bottom = height - 40.dp.toPx()
    )
}

/** «Гарна» шкала осі Y: повертає (мінімум, максимум, крок). */
private fun niceScale(minV: Float, maxV: Float, ticks: Int = 4): Triple<Float, Float, Float> {
    val range = (maxV - minV).coerceAtLeast(1e-3f)
    val rough = range / ticks
    val mag = 10.0.pow(floor(log10(rough.toDouble()))).toFloat()
    val norm = rough / mag
    val step = mag * when {
        norm <= 1f -> 1f
        norm <= 2f -> 2f
        norm <= 5f -> 5f
        else -> 10f
    }
    val lo = floor(minV / step) * step
    var hi = ceil(maxV / step) * step
    if (hi <= lo) hi = lo + step
    return Triple(lo, hi, step)
}

private fun fmt(v: Float): String = if (kotlin.math.abs(v) >= 100f) String.format("%.0f", v) else String.format("%.1f", v)

/**
 * Власний графік на Canvas (без сторонніх бібліотек).
 *  - LINE: лінія по values;
 *  - BAR: стовпчики по values;
 *  - COMBINED: стовпчики по values + лінія по trend.
 * Дотик на стовпчик/точку викликає onSelect(index) — малюється підказка (tooltip).
 */
@Composable
fun EnergyChart(
    values: List<Float>,
    labels: List<String>,
    mode: ChartMode,
    modifier: Modifier = Modifier,
    xTitle: String = "",
    yTitle: String = "кВт·год",
    selectedIndex: Int? = null,
    onSelect: (Int?) -> Unit = {},
    trend: List<Float>? = null,
    showAverage: Boolean = false,
    barColor: Color = Color(0xFF1E88E5),
    selectedColor: Color = Color(0xFF0D47A1),
    lineColor: Color = Color(0xFFE53935)
) {
    // актуальні значення для обробника дотиків (pointerInput створюється один раз)
    val currentN by rememberUpdatedState(values.size)
    val currentSelected by rememberUpdatedState(selectedIndex)
    val currentOnSelect by rememberUpdatedState(onSelect)

    val textPaint = remember {
        AndroidPaint().apply { isAntiAlias = true; color = android.graphics.Color.DKGRAY }
    }
    val tipPaint = remember {
        AndroidPaint().apply { isAntiAlias = true; color = android.graphics.Color.WHITE }
    }

    Canvas(
        modifier.pointerInput(Unit) {
            detectTapGestures { tap ->
                val n = currentN
                if (n == 0) return@detectTapGestures
                val r = plotRect(size.width.toFloat(), size.height.toFloat(), this)
                if (tap.x < r.left || tap.x > r.right) {
                    currentOnSelect(null)
                    return@detectTapGestures
                }
                val idx = ((tap.x - r.left) / (r.width / n)).toInt().coerceIn(0, n - 1)
                currentOnSelect(if (idx == currentSelected) null else idx)
            }
        }
    ) {
        val n = values.size
        val r = plotRect(size.width, size.height, this)
        if (n == 0 || r.width <= 0f || r.height <= 0f) return@Canvas
        val native = drawContext.canvas.nativeCanvas

        fun drawLabel(text: String, x: Float, y: Float, paint: AndroidPaint, align: AndroidPaint.Align, sizeSp: Float) {
            paint.textSize = sizeSp.sp.toPx()
            paint.textAlign = align
            native.drawText(text, x, y, paint)
        }

        // ---- масштаб осі Y ----
        val lineSeries: List<Float>? = if (mode == ChartMode.LINE) values else trend
        val allValues = if (mode == ChartMode.LINE) values else values + (trend ?: emptyList())
        val dataMin = if (mode == ChartMode.LINE) (values.minOrNull() ?: 0f) else 0f
        val dataMax = allValues.maxOrNull() ?: 1f
        val (lo, hi, step) = niceScale(dataMin, dataMax)
        fun yOf(v: Float) = r.bottom - (v - lo) / (hi - lo) * r.height

        // ---- сітка та підписи осі Y ----
        val tickCount = round((hi - lo) / step).toInt()
        for (i in 0..tickCount) {
            val v = lo + i * step
            val y = yOf(v)
            drawLine(Color(0xFFDDDDDD), Offset(r.left, y), Offset(r.right, y), strokeWidth = 1f)
            val tick = if (step >= 1f) String.format("%.0f", v) else String.format("%.1f", v)
            drawLabel(tick, r.left - 6.dp.toPx(), y + 4.dp.toPx(), textPaint, AndroidPaint.Align.RIGHT, 11f)
        }
        // осі
        drawLine(Color.DarkGray, Offset(r.left, r.top), Offset(r.left, r.bottom), strokeWidth = 2f)
        drawLine(Color.DarkGray, Offset(r.left, r.bottom), Offset(r.right, r.bottom), strokeWidth = 2f)

        val slot = r.width / n
        fun cx(i: Int) = r.left + slot * (i + 0.5f)

        // ---- підписи осі X (з пропуском, щоб не накладались) ----
        val longest = labels.maxOfOrNull { it.length } ?: 1
        val perLabel = (longest * 6f + 12f).dp.toPx()
        val maxLabels = max(1, (r.width / perLabel).toInt())
        val every = max(1, ceil(n.toFloat() / maxLabels).toInt())
        var i = 0
        while (i < n) {
            drawLabel(labels.getOrElse(i) { "" }, cx(i), r.bottom + 16.dp.toPx(), textPaint, AndroidPaint.Align.CENTER, 11f)
            i += every
        }

        // ---- стовпчики ----
        if (mode != ChartMode.LINE) {
            val bw = (slot * 0.6f).coerceAtLeast(2f)
            values.forEachIndexed { idx, v ->
                val top = yOf(v)
                val color = if (idx == selectedIndex) selectedColor else barColor.copy(alpha = 0.85f)
                drawRect(color, topLeft = Offset(cx(idx) - bw / 2, top), size = Size(bw, r.bottom - top))
                if (slot > 34.dp.toPx()) {
                    drawLabel(fmt(v), cx(idx), top - 4.dp.toPx(), textPaint, AndroidPaint.Align.CENTER, 10f)
                }
            }
        }

        // ---- лінія (основна або тренд) ----
        if (lineSeries != null && lineSeries.isNotEmpty()) {
            val path = Path()
            val m = minOf(lineSeries.size, n)
            for (idx in 0 until m) {
                val p = Offset(cx(idx), yOf(lineSeries[idx]))
                if (idx == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
            }
            drawPath(path, lineColor, style = Stroke(width = 2.5f.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            if (m <= 30) {
                for (idx in 0 until m) {
                    val rad = if (idx == selectedIndex) 5.dp.toPx() else 3.dp.toPx()
                    drawCircle(lineColor, rad, Offset(cx(idx), yOf(lineSeries[idx])))
                }
            }
        }

        // ---- середнє значення (пунктир) ----
        if (showAverage) {
            val avg = values.average().toFloat()
            val y = yOf(avg)
            drawLine(
                Color(0xFF2E7D32), Offset(r.left, y), Offset(r.right, y), strokeWidth = 2f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))
            )
            drawLabel("сер. ${fmt(avg)}", r.right - 2.dp.toPx(), y - 4.dp.toPx(), textPaint, AndroidPaint.Align.RIGHT, 10f)
        }

        // ---- підказка (tooltip) ----
        val sel = selectedIndex
        if (sel != null && sel in 0 until n) {
            var text = "${labels.getOrElse(sel) { "" }}: ${fmt(values[sel])} $yTitle"
            if (mode == ChartMode.COMBINED) trend?.getOrNull(sel)?.let { text += " · тренд ${fmt(it)}" }
            tipPaint.textSize = 11.sp.toPx()
            val w = tipPaint.measureText(text) + 16.dp.toPx()
            val h = 24.dp.toPx()
            val topValue = max(values[sel], if (mode == ChartMode.COMBINED) (trend?.getOrNull(sel) ?: 0f) else 0f)
            val x = (cx(sel) - w / 2).coerceIn(r.left, max(r.left, r.right - w))
            val y = (yOf(topValue) - h - 8.dp.toPx()).coerceAtLeast(2.dp.toPx())
            drawRoundRect(Color(0xE6333333), Offset(x, y), Size(w, h), CornerRadius(6.dp.toPx()))
            drawLabel(text, x + 8.dp.toPx(), y + h * 0.68f, tipPaint, AndroidPaint.Align.LEFT, 11f)
        }

        // ---- назви осей ----
        drawLabel(yTitle, 4.dp.toPx(), 12.dp.toPx(), textPaint, AndroidPaint.Align.LEFT, 11f)
        if (xTitle.isNotEmpty()) {
            drawLabel(xTitle, r.right, size.height - 4.dp.toPx(), textPaint, AndroidPaint.Align.RIGHT, 11f)
        }
    }
}
