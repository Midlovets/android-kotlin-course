package ua.kpi.pw06.task24.composables

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ua.kpi.pw06.task24.components.PdfPreviewDialog
import ua.kpi.pw06.task24.model.EnergyObjects
import ua.kpi.pw06.task24.model.ReportSection
import ua.kpi.pw06.task24.model.SystemType
import ua.kpi.pw06.task24.model.isoDaysAgo
import ua.kpi.pw06.task24.viewmodel.ReportViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdvancedApp(vm: ReportViewModel) {
    val state by vm.state.collectAsState()

    Column(
        modifier = Modifier
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Енергоаудит: PDF-звіт", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Параметри звіту", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    EnergyObjects.all.forEach { Chip(it, state.objectName == it) { vm.setObject(it) } }
                }
                OutlinedTextField(
                    value = state.author, onValueChange = { vm.setAuthor(it) },
                    label = { Text("Автор звіту") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = state.notes, onValueChange = { vm.setNotes(it) },
                    label = { Text("Примітки аудитора (потраплять у висновки)") },
                    minLines = 2, modifier = Modifier.fillMaxWidth()
                )
                Text("Розділи", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                ReportSection.entries.forEach { s ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = s in state.sections, onCheckedChange = { vm.toggleSection(s) })
                        Text(s.title, fontSize = 14.sp)
                    }
                }
            }
        }

        DataCard(vm)

        Button(onClick = { vm.generate() }, enabled = !state.generating, modifier = Modifier.fillMaxWidth()) {
            Text(if (state.generating) "Формування…" else "Сформувати PDF")
        }
        state.message?.let { Text(it, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary) }

        Text("Сформовані звіти", fontWeight = FontWeight.Bold, fontSize = 14.sp)
        if (state.reports.isEmpty()) Text("Ще немає звітів", fontSize = 13.sp)
        state.reports.forEach { f ->
            Card(Modifier.fillMaxWidth().clickable { vm.openPreview(f) }) {
                Column(Modifier.padding(10.dp)) {
                    Text(f.name, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Text(
                        "%.0f КБ · ".format(f.length() / 1024.0) +
                            SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(f.lastModified())),
                        fontSize = 12.sp
                    )
                }
            }
        }
    }

    state.preview?.let { f ->
        PdfPreviewDialog(
            file = f,
            onClose = { vm.openPreview(null) },
            onDelete = { vm.delete(f) },
            onMessage = { vm.showMessage(it) }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DataCard(vm: ReportViewModel) {
    val state by vm.state.collectAsState()
    var date by remember { mutableStateOf(isoDaysAgo(0)) }
    var system by remember { mutableStateOf<SystemType?>(SystemType.LIGHTING) }
    var kwh by remember { mutableStateOf("") }
    var peak by remember { mutableStateOf("") }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Дані для звіту: записів ${state.rows.size}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { vm.seedDemo() }) { Text("Демо-дані", fontSize = 13.sp) }
                OutlinedButton(onClick = { vm.clearRows() }) { Text("Очистити", fontSize = 13.sp) }
            }
            OutlinedTextField(
                value = date, onValueChange = { date = it }, label = { Text("Дата (РРРР-ММ-ДД)") },
                singleLine = true, modifier = Modifier.fillMaxWidth()
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SystemType.entries.forEach { Chip(it.title, system == it) { system = it } }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = kwh, onValueChange = { kwh = it }, label = { Text("кВт·год") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = peak, onValueChange = { peak = it }, label = { Text("Пік, кВт") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f)
                )
            }
            state.rowError?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp) }
            OutlinedButton(onClick = { vm.addRow(date, system, kwh, peak) }) { Text("Додати запис") }
            state.rows.takeLast(3).forEach {
                Text("${it.date} · ${it.system.title} · %.1f кВт·год · пік %.1f кВт".format(it.kwh, it.peakKw), fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    val accent = MaterialTheme.colorScheme.primary
    Text(
        text = text,
        fontSize = 13.sp,
        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .background(if (selected) accent else Color.Transparent, shape)
            .border(1.dp, if (selected) accent else MaterialTheme.colorScheme.outline, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}
