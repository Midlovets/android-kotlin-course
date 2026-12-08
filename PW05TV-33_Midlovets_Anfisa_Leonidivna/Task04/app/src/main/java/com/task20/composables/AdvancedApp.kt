package com.task20.composables

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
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
import com.task20.components.ArcGauge
import com.task20.components.SensorVectorView
import com.task20.sensors.MotionHub
import kotlin.math.acos
import kotlin.math.sqrt

private class Palette(val name: String, val color: Color)

private val palettes = listOf(
    Palette("Класичний синій", Color(0xFF1E88E5)),
    Palette("Червона тривога", Color(0xFFE53935)),
    Palette("Зелена норма", Color(0xFF2E7D32)),
    Palette("Помаранчевий", Color(0xFFFB8C00))
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdvancedApp(hub: MotionHub, modifier: Modifier = Modifier) {
    val s by hub.state.collectAsState()

    var accelPalette by remember { mutableStateOf(0) }
    var gyroPalette by remember { mutableStateOf(2) }
    var scale by remember { mutableStateOf(1f) }

    val magnitude = sqrt(s.ax * s.ax + s.ay * s.ay + s.az * s.az)
    val tiltDeg = if (magnitude > 0.01f)
        Math.toDegrees(acos((s.az / magnitude).coerceIn(-1f, 1f)).toDouble()).toFloat() else 0f

    val isLevel = tiltDeg < 4f

    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        
        // Header Card / Status Banner
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = if (isLevel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer
            )
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("Статус позиціонування приладу", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (isLevel) "✔ Горизонтально (Готово до замірів)" else "⚠ Увага: Прилад нахилено (${String.format("%.1f", tiltDeg)}°)",
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }

        // Gauges
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Card(Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Box(Modifier.padding(8.dp)) {
                    ArcGauge(
                        tiltDeg, 0f, 180f, "Кут нахилу", "°",
                        Color(0xFF2E7D32), Color(0xFFE53935)
                    )
                }
            }
            Card(Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Box(Modifier.padding(8.dp)) {
                    ArcGauge(
                        magnitude, 0f, 20f, "Прискорення", "м/с²",
                        Color(0xFF1E88E5), Color(0xFFE53935)
                    )
                }
            }
        }

        // Vector View Card
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Векторний радар датчиків руху", style = MaterialTheme.typography.titleMedium)
                SensorVectorView(
                    ax = s.ax, ay = s.ay, gz = s.gz,
                    accelColor = palettes[accelPalette].color,
                    gyroColor = palettes[gyroPalette].color,
                    scale = scale,
                    modifier = Modifier.fillMaxWidth().height(240.dp)
                )

                Text(
                    "Акселерометр — X: ${String.format("%.2f", s.ax)} | Y: ${String.format("%.2f", s.ay)} | Z: ${String.format("%.2f", s.az)} м/с²",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    if (s.hasGyro)
                        "Гіроскоп — X: ${String.format("%.2f", s.gx)} | Y: ${String.format("%.2f", s.gy)} | Z: ${String.format("%.2f", s.gz)} рад/с"
                    else "Гіроскоп відсутній на пристрої",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        // Settings Card
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Налаштування візуалізації", style = MaterialTheme.typography.titleSmall)

                Text("Колір вектора акселерометра:", style = MaterialTheme.typography.bodySmall)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    palettes.forEachIndexed { i, p ->
                        FilterChip(selected = accelPalette == i, onClick = { accelPalette = i }, label = { Text(p.name) })
                    }
                }

                Text("Колір дуги гіроскопа:", style = MaterialTheme.typography.bodySmall)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    palettes.forEachIndexed { i, p ->
                        FilterChip(selected = gyroPalette == i, onClick = { gyroPalette = i }, label = { Text(p.name) })
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Масштаб: ×${String.format("%.1f", scale)}", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.width(12.dp))
                    Slider(value = scale, onValueChange = { scale = it }, valueRange = 0.5f..2f, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
