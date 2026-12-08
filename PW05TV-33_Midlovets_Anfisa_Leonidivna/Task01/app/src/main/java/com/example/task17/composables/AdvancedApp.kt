package com.example.task17.composables

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.task17.sensors.Level
import com.example.task17.sensors.SensorHub
import com.example.task17.sensors.SensorKind
import com.example.task17.sensors.formatValue

private enum class SortBy(val title: String) { TYPE("За типом"), VALUE("За значенням") }

private data class AuditRow(
    val kind: SensorKind,
    val value: Float?,
    val threshold: Float,
    val percent: Float,
    val exceeded: Boolean,
    val history: List<Float>
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdvancedApp(hub: SensorHub, modifier: Modifier = Modifier) {
    val state by hub.state.collectAsState()

    var selected by remember { mutableStateOf(setOf(SensorKind.LIGHT, SensorKind.TEMPERATURE, SensorKind.HUMIDITY)) }
    var thresholds by remember { mutableStateOf(SensorKind.entries.associateWith { it.defaultThreshold }) }
    var sortBy by remember { mutableStateOf(SortBy.TYPE) }
    var descending by remember { mutableStateOf(false) }
    var onlyExceeded by remember { mutableStateOf(false) }
    var percentRange by remember { mutableStateOf(0f..200f) }

    val allRows = SensorKind.entries
        .filter { it in selected }
        .map { kind ->
            val v = state.readings[kind]?.value
            val th = thresholds.getValue(kind)
            if (v == null) AuditRow(kind, null, th, -1f, false, emptyList())
            else AuditRow(kind, v, th, v / th * 100f, v > th, state.history[kind].orEmpty())
        }

    val filtered = allRows
        .filter { !onlyExceeded || it.exceeded }
        .filter { it.value == null || it.percent in percentRange }

    val sorted = when (sortBy) {
        SortBy.TYPE -> filtered.sortedBy { it.kind.ordinal }
        SortBy.VALUE -> filtered.sortedBy { it.percent }
    }.let { if (descending) it.reversed() else it }

    val alerts = allRows.filter { it.exceeded }

    LazyColumn(
        modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        item { Text("Панель моніторингу енергооб'єкта", style = MaterialTheme.typography.titleMedium) }

        item {
            if (alerts.isEmpty()) {
                Text("Пороги не перевищено", color = levelColor(Level.OK))
            } else {
                Text(
                    "⚠ Перевищено поріг: " + alerts.joinToString { it.kind.title },
                    color = levelColor(Level.BAD),
                    style = MaterialTheme.typography.titleSmall
                )
            }
        }

        item { Text("Сенсори для відображення:", style = MaterialTheme.typography.titleSmall) }
        item {
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SensorKind.entries.forEach { kind ->
                    FilterChip(
                        selected = kind in selected,
                        onClick = {
                            selected = if (kind in selected) selected - kind else selected + kind
                        },
                        label = { Text(kind.title) }
                    )
                }
            }
        }

        item { Text("Порогові значення для сповіщень:", style = MaterialTheme.typography.titleSmall) }
        SensorKind.entries.filter { it in selected }.forEach { kind ->
            item {
                val th = thresholds.getValue(kind)
                Column {
                    Text("${kind.title}: ${formatValue(kind, th)} ${kind.unit}", style = MaterialTheme.typography.bodyMedium)
                    Slider(
                        value = th,
                        onValueChange = { thresholds = thresholds + (kind to it) },
                        valueRange = kind.thresholdMin..kind.thresholdMax
                    )
                }
            }
        }

        item { Text("Фільтрація та сортування:", style = MaterialTheme.typography.titleSmall) }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = onlyExceeded, onCheckedChange = { onlyExceeded = it })
                Spacer(Modifier.width(8.dp))
                Text("Лише перевищення порогу")
            }
        }
        item {
            Text("Діапазон, % від порогу: ${percentRange.start.toInt()} – ${percentRange.endInclusive.toInt()}")
            RangeSlider(
                value = percentRange,
                onValueChange = { percentRange = it },
                valueRange = 0f..200f
            )
        }
        item {
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SortBy.entries.forEach { s ->
                    FilterChip(selected = sortBy == s, onClick = { sortBy = s }, label = { Text(s.title) })
                }
                FilterChip(
                    selected = descending,
                    onClick = { descending = !descending },
                    label = { Text(if (descending) "↓ спадання" else "↑ зростання") }
                )
            }
        }

        item {
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant).padding(6.dp)) {
                Text("Сенсор", Modifier.weight(2f), style = MaterialTheme.typography.labelLarge)
                Text("Значення", Modifier.weight(1.5f), style = MaterialTheme.typography.labelLarge)
                Text("% порогу", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                Text("Графік", Modifier.weight(1.5f), style = MaterialTheme.typography.labelLarge)
            }
        }
        if (sorted.isEmpty()) {
            item { Text("Немає рядків, що відповідають фільтрам") }
        }
        sorted.forEach { r ->
            item {
                val bg = if (r.exceeded) Color(0x33C62828) else Color.Transparent
                Row(
                    Modifier.fillMaxWidth().background(bg).padding(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(r.kind.title, Modifier.weight(2f), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        if (r.value == null) "немає даних" else "${formatValue(r.kind, r.value)} ${r.kind.unit}",
                        Modifier.weight(1.5f)
                    )
                    Text(if (r.value == null) "—" else "${r.percent.toInt()}%", Modifier.weight(1f))
                    Sparkline(
                        r.history,
                        if (r.exceeded) levelColor(Level.BAD)
                        else levelColor(Level.OK),
                        Modifier.weight(1.5f).height(28.dp)
                    )
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}
