package ua.kpi.pw06.task26.data

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Environment
import android.os.Process
import android.os.StatFs
import android.os.SystemClock
import android.net.TrafficStats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import ua.kpi.pw06.task26.model.Snapshot
import java.io.File

private const val MB = 1024f * 1024f

/**
 * Reads the resources of the device. Slow reads (battery, storage, memory) run in parallel
 * on different dispatchers; the CPU and network values are deltas since the previous sample.
 */
class DeviceSampler(context: Context) {

    private val app = context.applicationContext
    private val activityManager = app.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    private val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)

    private var lastCpuMs = 0L
    private var lastWallMs = 0L
    private var lastRx = -1L
    private var lastTx = -1L

    /** Starts a new measuring period, so a pause does not distort the first values. */
    fun rebase() {
        lastCpuMs = Process.getElapsedCpuTime()
        lastWallMs = SystemClock.elapsedRealtime()
        lastRx = TrafficStats.getTotalRxBytes()
        lastTx = TrafficStats.getTotalTxBytes()
    }

    private class Memory(val usedMb: Float, val totalMb: Float, val heapMb: Float)
    private class Battery(val pct: Float, val charging: Boolean, val tempC: Float)
    private class Storage(val usedMb: Float, val totalMb: Float, val appDataMb: Float)

    suspend fun sample(): Snapshot = coroutineScope {
        val battery = async(Dispatchers.IO) { readBattery() }
        val storage = async(Dispatchers.IO) { readStorage() }
        val memory = async(Dispatchers.Default) { readMemory() }

        val wall = SystemClock.elapsedRealtime()
        val dtMs = (wall - lastWallMs).coerceAtLeast(1L)
        val cpuNow = Process.getElapsedCpuTime()
        val cpu = ((cpuNow - lastCpuMs).toFloat() / (dtMs * cores) * 100f).coerceIn(0f, 100f)

        val rx = TrafficStats.getTotalRxBytes()
        val tx = TrafficStats.getTotalTxBytes()
        val seconds = dtMs / 1000f
        val rxKbps = if (rx >= 0 && lastRx >= 0) (rx - lastRx).coerceAtLeast(0L) / 1024f / seconds else 0f
        val txKbps = if (tx >= 0 && lastTx >= 0) (tx - lastTx).coerceAtLeast(0L) / 1024f / seconds else 0f

        lastCpuMs = cpuNow
        lastWallMs = wall
        lastRx = rx
        lastTx = tx

        val m = memory.await()
        val b = battery.await()
        val s = storage.await()
        Snapshot(
            timeMs = System.currentTimeMillis(),
            cpu = cpu,
            ramUsedMb = m.usedMb, ramTotalMb = m.totalMb, heapMb = m.heapMb,
            batteryPct = b.pct, charging = b.charging, batteryTempC = b.tempC,
            rxKbps = rxKbps, txKbps = txKbps,
            storageUsedMb = s.usedMb, storageTotalMb = s.totalMb, appDataMb = s.appDataMb
        )
    }

    private fun readMemory(): Memory {
        val info = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(info)
        val rt = Runtime.getRuntime()
        return Memory(
            usedMb = (info.totalMem - info.availMem) / MB,
            totalMb = info.totalMem / MB,
            heapMb = (rt.totalMemory() - rt.freeMemory()) / MB
        )
    }

    private fun readBattery(): Battery {
        val i: Intent? = app.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = i?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val status = i?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val temp = (i?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
        return Battery(
            pct = if (level < 0 || scale <= 0) 0f else level * 100f / scale,
            charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL,
            tempC = temp
        )
    }

    private fun readStorage(): Storage {
        val st = StatFs(Environment.getDataDirectory().path)
        val total = st.blockCountLong * st.blockSizeLong
        val free = st.availableBlocksLong * st.blockSizeLong
        return Storage((total - free) / MB, total / MB, app.filesDir.sizeRecursive() / MB)
    }
}

private fun File.sizeRecursive(): Long =
    if (isFile) length() else listFiles()?.sumOf { it.sizeRecursive() } ?: 0L
