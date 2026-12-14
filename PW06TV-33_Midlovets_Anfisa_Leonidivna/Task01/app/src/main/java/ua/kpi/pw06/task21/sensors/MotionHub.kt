package ua.kpi.pw06.task21.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class MotionState(
    val ax: Float = 0f, val ay: Float = 0f, val az: Float = 0f,
    val gx: Float = 0f, val gy: Float = 0f, val gz: Float = 0f,
    val vibration: Float = 0f,
    val hasAccel: Boolean = true,
    val hasGyro: Boolean = true
)

/** Reads accelerometer and gyroscope; a missing sensor is simulated so the UI works on any device. */
class MotionHub(context: Context) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val gyroscope = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

    private val _state = MutableStateFlow(
        MotionState(hasAccel = accelerometer != null, hasGyro = gyroscope != null)
    )
    val state: StateFlow<MotionState> = _state.asStateFlow()

    private val handler = Handler(Looper.getMainLooper())
    private var ax = 0f; private var ay = 0f; private var az = 0f
    private var gx = 0f; private var gy = 0f; private var gz = 0f
    private var vibration = 0f
    private var lastPublish = 0L
    private var simTime = 0f

    private val simulation = object : Runnable {
        override fun run() {
            simTime += 0.1f
            if (accelerometer == null) {
                ax = 1.6f * sin(simTime * 0.7f)
                ay = 1.2f * cos(simTime * 0.5f)
                az = 9.6f
                updateVibration()
            }
            if (gyroscope == null) {
                gx = 0.3f * sin(simTime)
                gy = 0.3f * cos(simTime)
                gz = 1.1f * sin(simTime * 0.8f)
            }
            publish(force = true)
            handler.postDelayed(this, PUBLISH_MS)
        }
    }

    fun start() {
        accelerometer?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        gyroscope?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        if (accelerometer == null || gyroscope == null) handler.post(simulation)
    }

    fun stop() {
        sensorManager.unregisterListener(this)
        handler.removeCallbacksAndMessages(null)
    }

    override fun onSensorChanged(e: SensorEvent) {
        if (e.values.size < 3 || e.values.any { it.isNaN() || it.isInfinite() }) return
        when (e.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> {
                ax += ALPHA * (e.values[0] - ax)
                ay += ALPHA * (e.values[1] - ay)
                az += ALPHA * (e.values[2] - az)
                updateVibration()
            }
            Sensor.TYPE_GYROSCOPE -> {
                gx += ALPHA * (e.values[0] - gx)
                gy += ALPHA * (e.values[1] - gy)
                gz += ALPHA * (e.values[2] - gz)
            }
        }
        publish(force = false)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    /** Vibration = smoothed deviation of |a| from 1 g, scaled so that 4 m/s² gives 100 %. */
    private fun updateVibration() {
        val magnitude = sqrt(ax * ax + ay * ay + az * az)
        val target = (abs(magnitude - GRAVITY) * 25f).coerceIn(0f, 100f)
        vibration += 0.2f * (target - vibration)
    }

    /** Publishes at most every [PUBLISH_MS] ms so recomposition does not follow the raw sensor rate. */
    private fun publish(force: Boolean) {
        val now = SystemClock.elapsedRealtime()
        if (!force && now - lastPublish < PUBLISH_MS) return
        lastPublish = now
        _state.update {
            it.copy(ax = ax, ay = ay, az = az, gx = gx, gy = gy, gz = gz, vibration = vibration)
        }
    }

    companion object {
        const val GRAVITY = 9.81f
        private const val ALPHA = 0.25f
        private const val PUBLISH_MS = 100L
    }
}
