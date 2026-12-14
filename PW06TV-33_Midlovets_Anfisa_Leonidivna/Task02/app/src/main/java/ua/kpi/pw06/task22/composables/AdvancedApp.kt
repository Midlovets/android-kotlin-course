package ua.kpi.pw06.task22.composables

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ua.kpi.pw06.task22.components.EnergyBarChart
import ua.kpi.pw06.task22.components.SelectableChip
import ua.kpi.pw06.task22.components.dailyBars
import ua.kpi.pw06.task22.components.systemColor
import ua.kpi.pw06.task22.model.Buildings
import ua.kpi.pw06.task22.model.StorageFormat
import ua.kpi.pw06.task22.model.SystemType
import ua.kpi.pw06.task22.model.isValidDate
import ua.kpi.pw06.task22.model.isoDaysAgo
import ua.kpi.pw06.task22.viewmodel.DataViewModel
import ua.kpi.pw06.task22.viewmodel.SortBy

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun AdvancedApp(vm: DataViewModel) {
    val state by vm.state.collectAsState()
    val f = state.filters
    val bars = remember(state.visible) { dailyBars(state.visible) }
    var selectedBar by remember(bars) { mutableStateOf<Int?>(null) }

    val total = state.visible.sumOf { it.kwh.toDouble() }.toFloat()
    val peak = state.visible.maxOfOrNull { it.peakKw } ?: 0f
    val avgPerDay = if (bars.isEmpty()) 0f else total / bars.size

    Column(
        modifier = Modifier
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Енергоаудит: аналітика з CSV/JSON", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

        // ---- storage
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Сховище (внутрішня пам’ять)", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    StorageFormat.entries.forEach {
                        SelectableChip(it.title, state.format == it, { vm.load(it) })
                    }
                    OutlinedButton(onClick = { vm.convert() }) {
                        Text("У ${if (state.format == StorageFormat.CSV) "JSON" else "CSV"}", fontSize = 12.sp)
                    }
                }
                Text(
                    "energy_records.${state.format.ext} · записів: ${state.all.size}" +
                        if (state.skipped > 0) " · пропущено: ${state.skipped}" else "",
                    fontSize = 13.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { vm.seedDemo() }) { Text("Демо-дані", fontSize = 13.sp) }
                    OutlinedButton(onClick = { vm.clearAll() }) { Text("Очистити", fontSize = 13.sp) }
                }
                state.message?.let {
                    Text(it, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        // ---- filters
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Період і фільтри", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = f.from, onValueChange = { vm.setFrom(it) },
                        label = { Text("Від (РРРР-ММ-ДД)") }, singleLine = true,
                        isError = f.from.isNotBlank() && !isValidDate(f.from),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = f.to, onValueChange = { vm.setTo(it) },
                        label = { Text("До (РРРР-ММ-ДД)") }, singleLine = true,
                        isError = f.to.isNotBlank() && !isValidDate(f.to),
                        modifier = Modifier.weight(1f)
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SelectableChip("7 днів", false, { vm.setPreset(7) })
                    SelectableChip("14 днів", false, { vm.setPreset(14) })
                    SelectableChip("Увесь період", false, { vm.setPreset(null) })
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SelectableChip("Усі будівлі", f.building == null, { vm.setBuilding(null) })
                    Buildings.all.forEach { SelectableChip(it, f.building == it, { vm.setBuilding(it) }) }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SystemType.entries.forEach {
                        SelectableChip(it.title, it in f.systems, { vm.toggleSystem(it) }, systemColor(it))
                    }
                }
            }
        }

        // ---- summary and chart
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Відібрано ${state.visible.size} із ${state.all.size} записів", fontSize = 13.sp)
                Text(
                    "Сума: %.1f кВт·год · у середньому за добу: %.1f · пік: %.1f кВт".format(total, avgPerDay, peak),
                    fontWeight = FontWeight.Bold, fontSize = 13.sp
                )
                if (bars.isEmpty()) {
                    Text("Немає даних за обраними умовами", fontSize = 13.sp)
                } else {
                    EnergyBarChart(bars, selectedBar, { selectedBar = it })
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(bars.first().date, fontSize = 11.sp)
                        Text(bars.last().date, fontSize = 11.sp)
                    }
                    selectedBar?.let { i ->
                        val b = bars[i]
                        Text(
                            "${b.date}: %.1f кВт·год — ".format(b.total) +
                                SystemType.entries.joinToString("; ") { "${it.title} %.0f".format(b.bySystem[it] ?: 0f) },
                            fontSize = 12.sp
                        )
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SystemType.entries.forEach {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(10.dp).background(systemColor(it), CircleShape))
                                Text("  ${it.title}", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }

        // ---- add record
        AddRecordCard(
            error = state.formError,
            onAdd = { d, b, s, k, p -> vm.addRecord(d, b, s, k, p) }
        )

        // ---- table
        Text("Записи", fontWeight = FontWeight.Bold, fontSize = 14.sp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SortBy.entries.forEach {
                SelectableChip(it.title, state.sortBy == it, { vm.setSort(it) })
            }
            SelectableChip(if (state.descending) "▼ за спаданням" else "▲ за зростанням", false, { vm.toggleDirection() })
        }
        state.visible.take(40).forEach { r ->
            Card(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.padding(10.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("${r.date} · ${r.building}", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Text(r.system.title, fontSize = 12.sp, color = systemColor(r.system))
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("%.1f кВт·год".format(r.kwh), fontSize = 13.sp)
                        Text("пік %.1f кВт".format(r.peakKw), fontSize = 12.sp)
                    }
                }
            }
        }
        if (state.visible.size > 40) {
            Text("Показано перші 40 із ${state.visible.size}", fontSize = 12.sp)
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun AddRecordCard(
    error: String?,
    onAdd: (String, String, SystemType?, String, String) -> Unit
) {
    var date by remember { mutableStateOf(isoDaysAgo(0)) }
    var building by remember { mutableStateOf(Buildings.all.first()) }
    var system by remember { mutableStateOf<SystemType?>(SystemType.LIGHTING) }
    var kwh by remember { mutableStateOf("") }
    var peak by remember { mutableStateOf("") }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Новий запис", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            OutlinedTextField(
                value = date, onValueChange = { date = it }, label = { Text("Дата (РРРР-ММ-ДД)") },
                singleLine = true, modifier = Modifier.fillMaxWidth()
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Buildings.all.forEach { SelectableChip(it, building == it, { building = it }) }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SystemType.entries.forEach {
                    SelectableChip(it.title, system == it, { system = it }, systemColor(it))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = kwh, onValueChange = { kwh = it }, label = { Text("кВт·год") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = peak, onValueChange = { peak = it }, label = { Text("Пік, кВт") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp) }
            Button(onClick = { onAdd(date, building, system, kwh, peak) }) { Text("Додати запис") }
        }
    }
}
