package com.task20.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Показники акселерометра (м/с²) та гіроскопа (рад/с). */
data class MotionState(
    val ax: Float = 0f, val ay: Float = 0f, val az: Float = 9.81f,
    val gx: Float = 0f, val gy: Float = 0f, val gz: Float = 0f,
    val hasGyro: Boolean = true
)

/**
 * Зчитує акселерометр і гіроскоп через SensorManager / SensorEventListener
 * та віддає дані через StateFlow. Застосовано простий низькочастотний фільтр,
 * щоб прибрати шум і зробити анімацію плавною.
 */
class MotionHub(context: Context) : SensorEventListener {

    private val sensorManager = context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val _state = MutableStateFlow(MotionState())
    val state: StateFlow<MotionState> = _state.asStateFlow()

    fun start() {
        val accel = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val gyro = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
        if (accel != null) sensorManager.registerListener(this, accel, SensorManager.SENSOR_DELAY_GAME)
        if (gyro != null) sensorManager.registerListener(this, gyro, SensorManager.SENSOR_DELAY_GAME)
        _state.update { it.copy(hasGyro = gyro != null) }
    }

    fun stop() {
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(e: SensorEvent) {
        if (e.values.size < 3 || e.values.any { it.isNaN() || it.isInfinite() }) return  // перевірка коректності
        when (e.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> _state.update {
                it.copy(
                    ax = it.ax + ALPHA * (e.values[0] - it.ax),
                    ay = it.ay + ALPHA * (e.values[1] - it.ay),
                    az = it.az + ALPHA * (e.values[2] - it.az)
                )
            }
            Sensor.TYPE_GYROSCOPE -> _state.update {
                it.copy(
                    gx = it.gx + ALPHA * (e.values[0] - it.gx),
                    gy = it.gy + ALPHA * (e.values[1] - it.gy),
                    gz = it.gz + ALPHA * (e.values[2] - it.gz)
                )
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    companion object {
        /** Коефіцієнт згладжування: чим менший, тим плавніше. */
        const val ALPHA = 0.25f
    }
}
