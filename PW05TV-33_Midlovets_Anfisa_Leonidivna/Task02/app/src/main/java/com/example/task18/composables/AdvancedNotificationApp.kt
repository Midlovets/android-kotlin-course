package com.example.task18.composables

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.task18.NotificationHelper
import com.example.task18.sensors.SensorHub
import com.example.task18.sensors.SensorKind

@Composable
fun AdvancedNotificationApp(hub: SensorHub, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val state by hub.state.collectAsState()
    var thresholds by remember { mutableStateOf(SensorKind.entries.associateWith { it.defaultThreshold }) }

    // Дозвіл на сповіщення для Android 13+
    var hasPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            } else true
        )
    }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        NotificationHelper.createChannel(context)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Панель сповіщень та моніторингу", style = MaterialTheme.typography.titleMedium)
            Text("Автоматичне сповіщення при перевищенні порогових значень сенсорів.", style = MaterialTheme.typography.bodySmall)
        }

        item {
            Text("Поточні дані та пороги сповіщень:", style = MaterialTheme.typography.titleSmall)
        }

        items(SensorKind.entries.toList()) { kind ->
            val reading = state.readings[kind]
            val th = thresholds.getValue(kind)
            val value = reading?.value ?: 0f
            val isExceeded = value > th

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = if (isExceeded) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(kind.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = String.format("%.1f %s", value, kind.unit),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }

                    Slider(
                        value = th,
                        onValueChange = { thresholds = thresholds + (kind to it) },
                        valueRange = kind.thresholdMin..kind.thresholdMax
                    )
                    Text("Поріг: ${String.format("%.1f", th)} ${kind.unit}", style = MaterialTheme.typography.bodySmall)

                    if (isExceeded) {
                        Button(
                            onClick = {
                                NotificationHelper.showInteractiveAlert(
                                    context,
                                    "⚠ Тривога: ${kind.title}!",
                                    "Значення (${String.format("%.1f", value)} ${kind.unit}) перевищило поріг (${String.format("%.1f", th)} ${kind.unit})."
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                        ) {
                            Text("Сповістити користувача")
                        }
                    }
                }
            }
        }
    }
}
