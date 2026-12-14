package ua.kpi.pw06.task22.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ua.kpi.pw06.task22.model.Buildings
import ua.kpi.pw06.task22.model.EnergyRecord
import ua.kpi.pw06.task22.model.StorageFormat
import ua.kpi.pw06.task22.model.SystemType
import ua.kpi.pw06.task22.model.isWeekendDaysAgo
import ua.kpi.pw06.task22.model.isoDaysAgo
import java.io.File
import java.io.IOException
import kotlin.math.roundToInt
import kotlin.random.Random

/** File access for both formats; all I/O runs on Dispatchers.IO. */
class EnergyRepository(private val dir: File) {

    fun fileFor(format: StorageFormat) = File(dir, "energy_records.${format.ext}")

    suspend fun load(format: StorageFormat): LoadResult = withContext(Dispatchers.IO) {
        when (format) {
            StorageFormat.CSV -> CsvStore.read(fileFor(format))
            StorageFormat.JSON -> JsonStore.read(fileFor(format))
        }
    }

    /** Returns an error message or null on success. */
    suspend fun save(format: StorageFormat, records: List<EnergyRecord>): String? = withContext(Dispatchers.IO) {
        try {
            when (format) {
                StorageFormat.CSV -> CsvStore.write(fileFor(format), records)
                StorageFormat.JSON -> JsonStore.write(fileFor(format), records)
            }
            null
        } catch (e: IOException) {
            "Не вдалося зберегти файл: ${e.message}"
        }
    }

    /** Deterministic demo data: 30 days, 3 buildings, 4 systems; weekends use less energy. */
    fun demoData(): List<EnergyRecord> {
        val rnd = Random(42)
        val base = mapOf(
            SystemType.LIGHTING to 120f, SystemType.HVAC to 260f,
            SystemType.SOCKETS to 90f, SystemType.VENTILATION to 70f
        )
        val scale = mapOf("Корпус А" to 1.0f, "Корпус Б" to 0.8f, "Адмінбудівля" to 0.55f)
        val out = ArrayList<EnergyRecord>()
        for (daysAgo in 29 downTo 0) {
            val date = isoDaysAgo(daysAgo)
            val weekend = if (isWeekendDaysAgo(daysAgo)) 0.6f else 1f
            for (b in Buildings.all) for (s in SystemType.entries) {
                val kwh = base.getValue(s) * scale.getValue(b) * weekend * (0.9f + rnd.nextFloat() * 0.2f)
                val peak = kwh / 24f * (1.6f + rnd.nextFloat() * 0.5f)
                out.add(EnergyRecord(date, b, s, round1(kwh), round1(peak)))
            }
        }
        return out
    }

    private fun round1(x: Float) = (x * 10f).roundToInt() / 10f
}
