package ua.kpi.pw06.task26.composables

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ua.kpi.pw06.task26.components.ArcGauge
import ua.kpi.pw06.task26.components.ChoiceChip
import ua.kpi.pw06.task26.components.HistoryChart
import ua.kpi.pw06.task26.components.color
import ua.kpi.pw06.task26.data.ThemeMode
import ua.kpi.pw06.task26.data.UPDATE_INTERVALS_MS
import ua.kpi.pw06.task26.model.Kind
import ua.kpi.pw06.task26.model.Level
import ua.kpi.pw06.task26.model.Snapshot
import ua.kpi.pw06.task26.model.advice
import ua.kpi.pw06.task26.model.fieldReadiness
import ua.kpi.pw06.task26.model.formatMb
import ua.kpi.pw06.task26.model.formatValue
import ua.kpi.pw06.task26.model.fractionOf
import ua.kpi.pw06.task26.model.label
import ua.kpi.pw06.task26.model.levelOf
import ua.kpi.pw06.task26.model.statsOf
import ua.kpi.pw06.task26.model.valueOf
import ua.kpi.pw06.task26.viewmodel.MonitorState
import ua.kpi.pw06.task26.viewmodel.MonitorViewModel
import java.util.Locale

@Composable
fun AdvancedApp(vm: MonitorViewModel) {
    val state by vm.state.collectAsState()
    val snap = state.latest

    Column(
        modifier = Modifier
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            "Енергоаудит: моніторинг ресурсів пристрою",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            "Планшет аудитора · вимірювань: ${state.samples} · " +
                (if (state.running) "оновлення кожні ${intervalLabel(state.intervalMs)}" else "на паузі"),
            fontSize = 12.sp
        )

        ThemeCard(state.theme, vm::setTheme)
        ControlsCard(state, vm)

        if (snap == null) {
            Text("Збір даних…", fontSize = 14.sp)
        } else {
            ReadinessCard(snap)
            Kind.entries.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    pair.forEach { kind ->
                        ResourceCard(kind, snap, kind == state.selected, Modifier.weight(1f)) { vm.select(kind) }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            DetailCard(state, snap)
        }

        state.message?.let {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(it, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = { vm.dismissMessage() }) { Text("OK") }
                }
            }
        }
    }
}

private fun intervalLabel(ms: Long): String = when (ms) {
    500L -> "0,5 с"
    else -> "${ms / 1000} с"
}

@Composable
private fun ThemeCard(current: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Тема оформлення (зберігається)", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach {
                    ChoiceChip(it.title, current == it, { onSelect(it) })
                }
            }
        }
    }
}

@Composable
private fun ControlsCard(state: MonitorState, vm: MonitorViewModel) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Керування", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { vm.togglePause() }) { Text(if (state.running) "Пауза" else "Продовжити", fontSize = 13.sp) }
                OutlinedButton(onClick = { vm.clearHistory() }) { Text("Очистити історію", fontSize = 13.sp) }
            }
            Text("Інтервал оновлення", fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                UPDATE_INTERVALS_MS.forEach {
                    ChoiceChip(intervalLabel(it), state.intervalMs == it, { vm.setInterval(it) })
                }
            }
            Text("Навантаження процесора: потоків ${state.loadThreads}", fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                (0..state.maxLoadThreads).forEach {
                    ChoiceChip(it.toString(), state.loadThreads == it, { vm.setLoad(it) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                OutlinedButton(onClick = { vm.addMemory() }) { Text("+32 МБ пам’яті", fontSize = 12.sp) }
                OutlinedButton(onClick = { vm.releaseMemory() }) { Text("Звільнити ${state.ballastMb} МБ", fontSize = 12.sp) }
                OutlinedButton(onClick = { vm.networkTest() }, enabled = !state.networkTesting) {
                    Text(if (state.networkTesting) "Завантаження…" else "Тест мережі", fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun ReadinessCard(snap: Snapshot) {
    val readiness = fieldReadiness(snap)
    val accent = readiness.level.color()
    val container by animateColorAsState(accent.copy(alpha = 0.16f), tween(500), label = "readiness")
    val title = when (readiness.level) {
        Level.OK -> "Пристрій готовий до польового аудиту"
        Level.WARN -> "Є зауваження до готовності пристрою"
        Level.CRIT -> "Пристрій не рекомендується брати на обстеження"
    }
    Card(colors = CardDefaults.cardColors(containerColor = container), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = accent)
            if (readiness.reasons.isEmpty()) {
                Text("Усі ресурси в нормі: заряд, пам’ять і місце для фото та PDF-звітів достатні.", fontSize = 13.sp)
            } else {
                readiness.reasons.forEach { Text("• $it", fontSize = 13.sp) }
            }
        }
    }
}

private fun caption(kind: Kind, s: Snapshot): String = when (kind) {
    Kind.CPU -> "процес застосунку"
    Kind.RAM -> "${formatMb(s.ramUsedMb)} із ${formatMb(s.ramTotalMb)}\nкупа: ${formatMb(s.heapMb)}"
    Kind.BATTERY -> (if (s.charging) "заряджається" else "розряджається") +
        String.format(Locale.getDefault(), "\n%.1f °C", s.batteryTempC)
    Kind.NETWORK -> String.format(Locale.getDefault(), "↓ %.0f  ↑ %.0f кБ/с", s.rxKbps, s.txKbps)
    Kind.STORAGE -> "${formatMb(s.storageUsedMb)} із ${formatMb(s.storageTotalMb)}\nдані: ${formatMb(s.appDataMb)}"
}

@Composable
private fun ResourceCard(kind: Kind, snap: Snapshot, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val level = snap.levelOf(kind)
    val accent = level.color()
    Card(
        modifier = modifier.clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(kind.title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            ArcGauge(snap.fractionOf(kind), accent, Modifier.size(96.dp)) {
                Text(formatValue(kind, snap.valueOf(kind)), fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
            Text(caption(kind, snap), fontSize = 11.sp, textAlign = TextAlign.Center, minLines = 2)
        }
    }
}

@Composable
private fun DetailCard(state: MonitorState, snap: Snapshot) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        AnimatedContent(
            targetState = state.selected,
            transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(200)) },
            label = "details"
        ) { kind ->
            val level = snap.levelOf(kind)
            val accent = level.color()
            val values = state.history.map { it.valueOf(kind) }
            val stats = statsOf(values)
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("${kind.title}: ${formatValue(kind, snap.valueOf(kind))}", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text("стан: ${level.label()}", color = accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                HistoryChart(
                    values = values,
                    times = state.history.map { it.timeMs },
                    color = accent,
                    fixedMax = if (kind == Kind.NETWORK) null else 100f,
                    unit = kind.unit
                )
                stats?.let {
                    Text(
                        "мінімум ${formatValue(kind, it.min)} · середнє ${formatValue(kind, it.avg)} · максимум ${formatValue(kind, it.max)}",
                        fontSize = 12.sp
                    )
                }
                Text(advice(kind, level), fontSize = 13.sp)
            }
        }
    }
}
