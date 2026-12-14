package ua.kpi.pw06.task21.composables

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ua.kpi.pw06.task21.components.AnimatedIndicator
import ua.kpi.pw06.task21.components.MotionRadar
import ua.kpi.pw06.task21.components.statusColor
import ua.kpi.pw06.task21.model.AuditSpecs
import ua.kpi.pw06.task21.model.label
import ua.kpi.pw06.task21.model.recommendation
import ua.kpi.pw06.task21.model.statusOf
import ua.kpi.pw06.task21.sensors.MotionHub
import ua.kpi.pw06.task21.viewmodel.AuditViewModel

private val Palette = listOf(
    Color(0xFF2563EB), Color(0xFFF97316), Color(0xFF7C3AED), Color(0xFF0D9488)
)

@Composable
fun AdvancedApp(vm: AuditViewModel, hub: MotionHub) {
    val state by vm.state.collectAsState()
    val motion by hub.state.collectAsState()

    // Sensor value flows into the ViewModel, which recomputes the derived efficiency.
    LaunchedEffect(motion.vibration) { vm.onVibration(motion.vibration) }

    var accelColorIdx by remember { mutableIntStateOf(0) }
    var gyroColorIdx by remember { mutableIntStateOf(1) }
    var scale by remember { mutableFloatStateOf(1f) }

    Column(
        modifier = Modifier
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            "Енергоаудит будівель: динамічний дашборд",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = state.live, onCheckedChange = { vm.setLive(it) })
                Text("  Живі дані", fontSize = 14.sp)
            }
            Button(onClick = { vm.reset() }) { Text("Скинути") }
        }

        AuditSpecs.all.forEach { spec ->
            AnimatedIndicator(
                spec = spec,
                value = state.valueOf(spec.id),
                selected = state.selected == spec.id,
                onSelect = { vm.select(spec.id) },
                onValueChange = { vm.setValue(spec.id, it) }
            )
        }

        Text(
            "Торкніться смуги, щоб побачити деталі. Потужність і температуру можна змінювати " +
                "проведенням пальця по смузі; вібрація залежить від руху пристрою.",
            style = MaterialTheme.typography.bodySmall
        )

        AnimatedContent(
            targetState = state.selected,
            transitionSpec = {
                (fadeIn() + expandVertically()) togetherWith (fadeOut() + shrinkVertically())
            },
            label = "details"
        ) { id ->
            if (id != null) {
                val spec = AuditSpecs.of(id)
                val value = state.valueOf(id)
                val status = statusOf(id, value)
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "${spec.title}: %.1f ${spec.unit}".format(value),
                            fontWeight = FontWeight.Bold
                        )
                        Text("Стан: ${status.label()}", color = statusColor(status))
                        Text("Джерело даних: ${spec.source}", fontSize = 13.sp)
                        Text(recommendation(id, status), fontSize = 13.sp)
                    }
                }
            } else {
                Spacer(Modifier.height(0.dp))
            }
        }

        Text(
            "Акселерометр і гіроскоп",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            MotionRadar(
                ax = motion.ax,
                ay = motion.ay,
                gz = motion.gz,
                accelColor = Palette[accelColorIdx],
                gyroColor = Palette[gyroColorIdx],
                scale = scale,
                modifier = Modifier.size(240.dp)
            )
        }
        Text(
            "a = (%.1f; %.1f; %.1f) м/с²   ω = (%.2f; %.2f; %.2f) рад/с".format(
                motion.ax, motion.ay, motion.az, motion.gx, motion.gy, motion.gz
            ),
            fontSize = 12.sp
        )
        if (!motion.hasAccel || !motion.hasGyro) {
            Text(
                "Відсутні датчики симулюються: " +
                    listOfNotNull(
                        "акселерометр".takeIf { !motion.hasAccel },
                        "гіроскоп".takeIf { !motion.hasGyro }
                    ).joinToString(", "),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.error
            )
        }

        ColorPicker("Колір вектора акселерометра", accelColorIdx) { accelColorIdx = it }
        ColorPicker("Колір дуги гіроскопа", gyroColorIdx) { gyroColorIdx = it }
        Text("Масштаб відображення: %.1f×".format(scale), fontSize = 14.sp)
        Slider(value = scale, onValueChange = { scale = it }, valueRange = 0.5f..2f)
    }
}

@Composable
private fun ColorPicker(label: String, selected: Int, onPick: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, fontSize = 14.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Palette.forEachIndexed { i, color ->
                Box(
                    Modifier
                        .size(36.dp)
                        .background(color, CircleShape)
                        .border(
                            if (i == selected) 3.dp else 0.dp,
                            MaterialTheme.colorScheme.onSurface,
                            CircleShape
                        )
                        .clickable { onPick(i) }
                )
            }
        }
    }
}
