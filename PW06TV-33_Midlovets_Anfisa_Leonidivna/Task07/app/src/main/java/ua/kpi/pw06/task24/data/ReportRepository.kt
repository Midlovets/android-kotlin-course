package ua.kpi.pw06.task24.data

import android.content.Context
import ua.kpi.pw06.task24.model.EnergyObjects
import ua.kpi.pw06.task24.model.ReportRequest
import ua.kpi.pw06.task24.model.ReportRow
import ua.kpi.pw06.task24.model.SystemType
import ua.kpi.pw06.task24.model.isoDaysAgo
import ua.kpi.pw06.task24.pdf.ReportPdfBuilder
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.random.Random

/** Reports are stored in the internal storage (filesDir/reports). All methods block. */
class ReportRepository(context: Context) {

    private val dir = File(context.filesDir, "reports").also { it.mkdirs() }

    fun list(): List<File> =
        dir.listFiles()?.filter { it.isFile && it.extension == "pdf" }?.sortedByDescending { it.lastModified() }.orEmpty()

    fun generate(req: ReportRequest): Pair<File, Int> {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val safe = req.objectName.replace(Regex("""[^\p{L}\p{N}]+"""), "_")
        val file = File(dir, "Звіт_${safe}_$stamp.pdf")
        val pages = ReportPdfBuilder().build(req, file)
        return file to pages
    }

    fun delete(file: File): Boolean = file.delete()

    /** Deterministic sample: 14 days, 4 systems, weekends use less energy. */
    fun demoRows(obj: String): List<ReportRow> {
        val rnd = Random(obj.hashCode())
        val base = mapOf(
            SystemType.LIGHTING to 120f, SystemType.HVAC to 260f,
            SystemType.SOCKETS to 90f, SystemType.VENTILATION to 70f
        )
        val scale = (EnergyObjects.all.indexOf(obj).coerceAtLeast(0)).let { 1f - it * 0.2f }
        val out = ArrayList<ReportRow>()
        for (daysAgo in 13 downTo 0) {
            val date = isoDaysAgo(daysAgo)
            val weekend = if (daysAgo % 7 == 0 || daysAgo % 7 == 6) 0.65f else 1f
            for (s in SystemType.entries) {
                val kwh = base.getValue(s) * scale * weekend * (0.9f + rnd.nextFloat() * 0.2f)
                val peak = kwh / 24f * (1.6f + rnd.nextFloat() * 0.5f)
                out.add(ReportRow(date, s, round1(kwh), round1(peak)))
            }
        }
        return out
    }

    private fun round1(x: Float) = (x * 10f).roundToInt() / 10f
}
