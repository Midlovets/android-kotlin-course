package com.example.task17.sensors

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.abs
import kotlin.random.Random

enum class SensorKind(
    val title: String,
    val unit: String,
    val thresholdMin: Float,
    val thresholdMax: Float,
    val defaultThreshold: Float,
    val description: String
) {
    LIGHT("Освітленість", "лк", 100f, 1000f, 500f, "Датчик світла: оцінка штучного освітлення приміщення"),
    TEMPERATURE("Температура повітря", "°C", 16f, 30f, 24f, "Тепловий режим приміщення (тепловтрати / перегрів)"),
    HUMIDITY("Відносна вологість", "%", 30f, 80f, 60f, "Вологість повітря (конденсат, комфорт)"),
    VOLTAGE("Напруга акумулятора", "В", 3.5f, 4.5f, 4.3f, "Електричний параметр: напруга батареї пристрою"),
    CURRENT("Струм акумулятора", "мА", 50f, 1000f, 500f, "Електричний параметр: струм споживання пристрою")
}

data class Reading(val value: Float, val simulated: Boolean)

data class HubState(
    val readings: Map<SensorKind, Reading> = emptyMap(),
    val history: Map<SensorKind, List<Float>> = emptyMap()
)

class SensorHub(context: Context) : SensorEventListener {
    private val appContext = context.applicationContext
    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val handler = Handler(Looper.getMainLooper())

    private val _state = MutableStateFlow(HubState())
    val state: StateFlow<HubState> = _state.asStateFlow()

    private val realKinds = mutableSetOf<SensorKind>()
    private val lastRealEventTime = mutableMapOf<SensorKind, Long>()
    private val lastPush = mutableMapOf<SensorKind, Long>()
    private val simValues = mutableMapOf(
        SensorKind.LIGHT to 350f,
        SensorKind.TEMPERATURE to 21.5f,
        SensorKind.HUMIDITY to 45f,
        SensorKind.VOLTAGE to 3.95f,
        SensorKind.CURRENT to 300f
    )
    private var running = false

    private val ticker = object : Runnable {
        override fun run() {
            if (!running) return
            pollBattery()
            simulateStaleOrMissing()
            handler.postDelayed(this, 1000L)
        }
    }

    fun start() {
        if (running) return
        running = true
        realKinds.clear()
        val hwMap = mapOf(
            Sensor.TYPE_LIGHT to SensorKind.LIGHT,
            Sensor.TYPE_AMBIENT_TEMPERATURE to SensorKind.TEMPERATURE,
            Sensor.TYPE_RELATIVE_HUMIDITY to SensorKind.HUMIDITY
        )
        for ((type, kind) in hwMap) {
            val sensor = sensorManager.getDefaultSensor(type)
            if (sensor != null && sensorManager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_NORMAL)) {
                realKinds.add(kind)
            }
        }
        handler.post(ticker)
    }

    fun stop() {
        running = false
        handler.removeCallbacks(ticker)
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        val hwMap = mapOf(
            Sensor.TYPE_LIGHT to SensorKind.LIGHT,
            Sensor.TYPE_AMBIENT_TEMPERATURE to SensorKind.TEMPERATURE,
            Sensor.TYPE_RELATIVE_HUMIDITY to SensorKind.HUMIDITY
        )
        val kind = hwMap[event.sensor.type] ?: return
        val value = event.values.firstOrNull() ?: return
        lastRealEventTime[kind] = SystemClock.elapsedRealtime()
        push(kind, value, simulated = false)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private fun push(kind: SensorKind, value: Float, simulated: Boolean) {
        if (value.isNaN() || value.isInfinite()) return
        val now = SystemClock.elapsedRealtime()
        if (!simulated) {
            val last = lastPush[kind] ?: 0L
            if (now - last < 300L) return
        }
        lastPush[kind] = now
        _state.update { old ->
            val newHistory = (old.history[kind].orEmpty() + value).takeLast(30)
            old.copy(
                readings = old.readings + (kind to Reading(value, simulated)),
                history = old.history + (kind to newHistory)
            )
        }
    }

    private fun pollBattery() {
        val intent = appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val millivolts = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1) ?: -1
        if (millivolts > 0) {
            push(SensorKind.VOLTAGE, millivolts / 1000f, simulated = false)
        } else {
            push(SensorKind.VOLTAGE, walk(SensorKind.VOLTAGE, 0.01f, 3.7f, 4.2f), simulated = true)
        }

        val bm = appContext.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val raw = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        if (raw == Int.MIN_VALUE || raw == 0) {
            push(SensorKind.CURRENT, walk(SensorKind.CURRENT, 25f, 150f, 650f), simulated = true)
        } else {
            val a = abs(raw).toFloat()
            val milliamps = if (a > 20000f) a / 1000f else a
            push(SensorKind.CURRENT, milliamps, simulated = false)
        }
    }

    private fun simulateStaleOrMissing() {
        val now = SystemClock.elapsedRealtime()
        for (kind in listOf(SensorKind.LIGHT, SensorKind.TEMPERATURE, SensorKind.HUMIDITY)) {
            val realTime = lastRealEventTime[kind] ?: 0L
            if (kind !in realKinds || realTime == 0L || now - realTime > 2000L) {
                val (step, min, max) = when (kind) {
                    SensorKind.LIGHT -> Triple(40f, 50f, 900f)
                    SensorKind.TEMPERATURE -> Triple(0.3f, 16f, 28f)
                    else -> Triple(1.2f, 25f, 75f)
                }
                push(kind, walk(kind, step, min, max), simulated = (kind !in realKinds))
            }
        }
    }

    private fun walk(kind: SensorKind, step: Float, min: Float, max: Float): Float {
        val next = (simValues.getValue(kind) + Random.nextFloat() * 2 * step - step).coerceIn(min, max)
        simValues[kind] = next
        return next
    }
}

enum class Level { OK, WARN, BAD }

fun formatValue(kind: SensorKind, v: Float): String = when (kind) {
    SensorKind.LIGHT, SensorKind.CURRENT -> String.format("%.0f", v)
    SensorKind.VOLTAGE -> String.format("%.2f", v)
    else -> String.format("%.1f", v)
}
