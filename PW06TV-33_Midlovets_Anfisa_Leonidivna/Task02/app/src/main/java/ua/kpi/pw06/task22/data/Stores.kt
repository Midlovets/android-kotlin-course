package ua.kpi.pw06.task22.data

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import ua.kpi.pw06.task22.model.EnergyRecord
import ua.kpi.pw06.task22.model.SystemType
import ua.kpi.pw06.task22.model.isValidDate
import java.io.File
import java.io.IOException
import java.util.Locale

class LoadResult(
    val records: List<EnergyRecord>,
    val skipped: Int = 0,
    val error: String? = null
)

private fun build(
    date: String, building: String, system: String, kwh: Float?, peak: Float?
): EnergyRecord? {
    val sys = SystemType.fromCode(system) ?: return null
    if (!isValidDate(date) || building.isBlank() || kwh == null || peak == null) return null
    if (!kwh.isFinite() || !peak.isFinite() || kwh <= 0f || peak < 0f) return null
    return EnergyRecord(date, building, sys, kwh, peak)
}

/** Writes through a temporary file, so a failure never leaves a half-written data file. */
private fun writeAtomically(file: File, text: String) {
    val tmp = File(file.parentFile, file.name + ".tmp")
    tmp.writeText(text, Charsets.UTF_8)
    if (!tmp.renameTo(file)) {
        file.delete()
        if (!tmp.renameTo(file)) throw IOException("не вдалося замінити файл")
    }
}

object CsvStore {
    private const val HEADER = "date,building,system,kwh,peak_kw"

    fun read(file: File): LoadResult {
        if (!file.exists()) return LoadResult(emptyList())
        return try {
            val out = ArrayList<EnergyRecord>()
            var skipped = 0
            file.readLines(Charsets.UTF_8).drop(1).filter { it.isNotBlank() }.forEach { line ->
                val p = line.split(',')
                val rec = if (p.size == 5) build(p[0].trim(), p[1].trim(), p[2], p[3].toFloatOrNull(), p[4].toFloatOrNull()) else null
                if (rec != null) out.add(rec) else skipped++
            }
            LoadResult(out, skipped)
        } catch (e: IOException) {
            LoadResult(emptyList(), error = "Не вдалося прочитати CSV: ${e.message}")
        }
    }

    fun write(file: File, records: List<EnergyRecord>) {
        val sb = StringBuilder(HEADER).append('\n')
        for (r in records) {
            sb.append(String.format(Locale.US, "%s,%s,%s,%.2f,%.2f\n", r.date, r.building, r.system.code, r.kwh, r.peakKw))
        }
        writeAtomically(file, sb.toString())
    }
}

object JsonStore {
    fun read(file: File): LoadResult {
        if (!file.exists()) return LoadResult(emptyList())
        return try {
            val arr = JSONObject(file.readText(Charsets.UTF_8)).getJSONArray("records")
            val out = ArrayList<EnergyRecord>()
            var skipped = 0
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i)
                val rec = o?.let {
                    build(
                        it.optString("date"), it.optString("building"), it.optString("system"),
                        it.optDouble("kwh", Double.NaN).toFloat(), it.optDouble("peakKw", Double.NaN).toFloat()
                    )
                }
                if (rec != null) out.add(rec) else skipped++
            }
            LoadResult(out, skipped)
        } catch (e: JSONException) {
            LoadResult(emptyList(), error = "Файл JSON пошкоджено або має неправильну структуру")
        } catch (e: IOException) {
            LoadResult(emptyList(), error = "Не вдалося прочитати JSON: ${e.message}")
        }
    }

    fun write(file: File, records: List<EnergyRecord>) {
        val arr = JSONArray()
        for (r in records) {
            arr.put(
                JSONObject()
                    .put("date", r.date)
                    .put("building", r.building)
                    .put("system", r.system.code)
                    .put("kwh", r.kwh.toDouble())
                    .put("peakKw", r.peakKw.toDouble())
            )
        }
        writeAtomically(file, JSONObject().put("version", 1).put("records", arr).toString(2))
    }
}
