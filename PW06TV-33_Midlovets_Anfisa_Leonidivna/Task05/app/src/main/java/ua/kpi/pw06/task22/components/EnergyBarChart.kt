package ua.kpi.pw06.task22.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import ua.kpi.pw06.task22.model.EnergyRecord
import ua.kpi.pw06.task22.model.SystemType

/** Total consumption of one day split by system. */
data class DayBar(val date: String, val bySystem: Map<SystemType, Float>) {
    val total: Float get() = bySystem.values.sum()
}

fun dailyBars(records: List<EnergyRecord>): List<DayBar> =
    records.groupBy { it.date }.toSortedMap().map { (date, rs) ->
        DayBar(
            date,
            rs.groupBy { it.system }.mapValues { (_, v) -> v.sumOf { it.kwh.toDouble() }.toFloat() }
        )
    }

/** Stacked bar chart drawn on Canvas; bars grow from zero whenever the data set changes. */
@Composable
fun EnergyBarChart(
    bars: List<DayBar>,
    selectedIndex: Int?,
    onSelect: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    var target by remember(bars) { mutableFloatStateOf(0f) }
    LaunchedEffect(bars) { target = 1f }
    val progress by animateFloatAsState(target, tween(600), label = "grow")

    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val selectColor = MaterialTheme.colorScheme.primary
    val maxTotal = (bars.maxOfOrNull { it.total } ?: 1f).coerceAtLeast(1f) * 1.1f

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(200.dp)
            .pointerInput(bars) {
                detectTapGestures { pos ->
                    if (bars.isEmpty()) return@detectTapGestures
                    val i = (pos.x / (size.width.toFloat() / bars.size)).toInt().coerceIn(0, bars.size - 1)
                    onSelect(if (i == selectedIndex) null else i)
                }
            }
    ) {
        for (k in 0..4) {
            val y = size.height * k / 4f
            drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
        }
        if (bars.isEmpty()) return@Canvas
        val slot = size.width / bars.size
        val barW = slot * 0.7f
        bars.forEachIndexed { i, bar ->
            val x = i * slot + (slot - barW) / 2f
            var bottom = size.height
            for (s in SystemType.entries) {
                val h = (bar.bySystem[s] ?: 0f) / maxTotal * size.height * progress
                if (h <= 0f) continue
                drawRect(systemColor(s), Offset(x, bottom - h), Size(barW, h))
                bottom -= h
            }
            if (i == selectedIndex) {
                drawRect(
                    selectColor, Offset(x - 2.dp.toPx(), bottom - 2.dp.toPx()),
                    Size(barW + 4.dp.toPx(), size.height - bottom + 2.dp.toPx()),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx())
                )
            }
        }
    }
}
