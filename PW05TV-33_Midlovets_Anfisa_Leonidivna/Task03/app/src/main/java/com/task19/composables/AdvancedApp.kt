package com.task19.composables

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.task19.charts.ChartMode
import com.task19.charts.EnergyChart
import com.task19.data.EnergyRepository
import com.task19.data.movingAverage
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private enum class Interval(val title: String, val xTitle: String) {
    HOURS("Години", "Година доби"),
    DAYS("Дні", "День"),
    WEEKS("Тижні", "Тиждень")
}

/**
 * ПРОСУНУТИЙ РІВЕНЬ: комбінований графік (стовпчики + лінія тренду) для одного набору даних.
 *  - вибір часового інтервалу (години / дні / тижні);
 *  - масштабування: щипок двома пальцями (pinch) + панорамування, а також кнопки «+», «−»;
 *  - додаткові показники: середнє, пік, мінімум, сума, коефіцієнт нерівномірності;
 *  - «живе» оновлення через StateFlow (перемикач).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdvancedApp(modifier: Modifier = Modifier) {
    val data by EnergyRepository.data.collectAsState()
    var interval by remember { mutableStateOf(Interval.HOURS) }
    var zoom by remember { mutableStateOf(1f) }
    var startFrac by remember { mutableStateOf(0f) }
    var selected by remember { mutableStateOf<Int?>(null) }
    var live by remember { mutableStateOf(false) }

    // «Живі» дані: поки перемикач увімкнено, раз на 2 с змінюємо StateFlow
    LaunchedEffect(live) {
        if (live) {
            while (true) {
                delay(2000)
                EnergyRepository.tick()
            }
        }
    }

    fun applyZoom(z: Float) {
        zoom = z.coerceIn(1f, 6f)
        startFrac = startFrac.coerceIn(0f, 1f - 1f / zoom)
        selected = null
    }

    val series = when (interval) {
        Interval.HOURS -> data.hourly
        Interval.DAYS -> data.daily
        Interval.WEEKS -> data.weekly
    }
    val n = series.values.size
    val trendFull = movingAverage(series.values, 3)

    // видиме вікно даних відповідно до масштабу та зсуву
    val visible = (n / zoom).roundToInt().coerceIn(minOf(3, n), n)
    val start = (startFrac * n).roundToInt().coerceIn(0, n - visible)
    val vals = series.values.subList(start, start + visible)
    val labs = series.labels.subList(start, start + visible)
    val trend = trendFull.subList(start, start + visible)

    // додаткові показники для видимого діапазону
    val sum = vals.sum()
    val avg = sum / vals.size
    val peakIdx = vals.indices.maxByOrNull { vals[it] } ?: 0
    val minV = vals.minOrNull() ?: 0f

    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("Комбінований графік енергоспоживання", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))

        // вибір інтервалу
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Interval.values().forEach { i ->
                FilterChip(
                    selected = interval == i,
                    onClick = { interval = i; zoom = 1f; startFrac = 0f; selected = null },
                    label = { Text(i.title) }
                )
            }
        }
        Spacer(Modifier.height(4.dp))

        // керування масштабом та оновленням
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { applyZoom(zoom / 1.5f) }) { Text("−") }
            OutlinedButton(onClick = { applyZoom(zoom * 1.5f) }) { Text("+") }
            OutlinedButton(onClick = { applyZoom(1f); startFrac = 0f }) { Text("1:1") }
            Button(onClick = { EnergyRepository.regenerate(); selected = null }) { Text("Оновити") }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(checked = live, onCheckedChange = { live = it })
            Spacer(Modifier.width(8.dp))
            Text("Живе оновлення даних")
        }
        Text("Масштаб: ×${String.format("%.1f", zoom)}  ·  щипок/перетягування по графіку", style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(4.dp))

        // графік: pinch-zoom + pan
        EnergyChart(
            values = vals,
            labels = labs,
            mode = ChartMode.COMBINED,
            trend = trend,
            xTitle = interval.xTitle,
            yTitle = "кВт·год",
            selectedIndex = selected,
            onSelect = { selected = it },
            showAverage = true,
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, gestureZoom, _ ->
                        zoom = (zoom * gestureZoom).coerceIn(1f, 6f)
                        startFrac = (startFrac - pan.x / size.width / zoom).coerceIn(0f, 1f - 1f / zoom)
                        selected = null
                    }
                }
        )

        // легенда
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            LegendItem(Color(0xFF1E88E5), "Споживання")
            LegendItem(Color(0xFFE53935), "Тренд (ковзне середнє)")
            LegendItem(Color(0xFF2E7D32), "Середнє")
        }

        Spacer(Modifier.height(8.dp))
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(Modifier.padding(12.dp)) {
                Text("Показники видимого діапазону", style = MaterialTheme.typography.titleSmall)
                Text("Середнє: ${String.format("%.1f", avg)} кВт·год")
                Text("Пік: ${String.format("%.1f", vals[peakIdx])} кВт·год (${labs[peakIdx]})")
                Text("Мінімум: ${String.format("%.1f", minV)} кВт·год")
                Text("Сума: ${String.format("%.0f", sum)} кВт·год")
                Text("Пік / середнє: ${String.format("%.2f", vals[peakIdx] / avg)} (чим ближче до 1, тим рівномірніше навантаження)")
            }
        }
    }
}

@Composable
private fun LegendItem(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).background(color))
        Spacer(Modifier.width(4.dp))
        Text(text, style = MaterialTheme.typography.bodySmall)
    }
}
