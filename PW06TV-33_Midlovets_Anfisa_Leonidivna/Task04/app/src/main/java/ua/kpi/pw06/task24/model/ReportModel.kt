package ua.kpi.pw06.task24.model

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.ceil

enum class SystemType(val title: String, val argb: Int) {
    LIGHTING("Освітлення", 0xFFF59E0B.toInt()),
    HVAC("Клімат", 0xFF2563EB.toInt()),
    SOCKETS("Розетки", 0xFF7C3AED.toInt()),
    VENTILATION("Вентиляція", 0xFF0D9488.toInt())
}

enum class ReportSection(val title: String) {
    TITLE("Титульна сторінка"),
    SUMMARY("Підсумкові показники"),
    CHARTS("Діаграми"),
    TABLE("Таблиця вимірювань"),
    CONCLUSIONS("Висновки та рекомендації")
}

object EnergyObjects {
    val all = listOf("Корпус А", "Корпус Б", "Адмінбудівля")
}

/** [date] is ISO "yyyy-MM-dd", so string order equals chronological order. */
data class ReportRow(val date: String, val system: SystemType, val kwh: Float, val peakKw: Float)

data class ReportRequest(
    val objectName: String,
    val author: String,
    val notes: String,
    val rows: List<ReportRow>,
    val sections: Set<ReportSection>
)

/** Aggregates used by several report sections. */
class ReportStats(rows: List<ReportRow>) {
    val total: Float = rows.sumOf { it.kwh.toDouble() }.toFloat()
    val peakKw: Float = rows.maxOfOrNull { it.peakKw } ?: 0f
    val bySystem: Map<SystemType, Float> =
        SystemType.entries.associateWith { s -> rows.filter { it.system == s }.sumOf { it.kwh.toDouble() }.toFloat() }
    val daily: List<Pair<String, Map<SystemType, Float>>> =
        rows.groupBy { it.date }.toSortedMap().map { (d, rs) ->
            d to SystemType.entries.associateWith { s -> rs.filter { it.system == s }.sumOf { it.kwh.toDouble() }.toFloat() }
        }
    val days: Int get() = daily.size
    val avgPerDay: Float get() = if (days == 0) 0f else total / days
    val peakDay: Pair<String, Float>? =
        daily.map { it.first to it.second.values.sum() }.maxByOrNull { it.second }
    val topSystem: SystemType? = bySystem.maxByOrNull { it.value }?.takeIf { it.value > 0f }?.key
    val from: String? = daily.firstOrNull()?.first
    val to: String? = daily.lastOrNull()?.first
}

private fun isoFormat() = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }

fun isValidDate(s: String): Boolean =
    Regex("""\d{4}-\d{2}-\d{2}""").matches(s) && runCatching { isoFormat().parse(s) }.getOrNull() != null

fun isoDaysAgo(days: Int): String {
    val c = Calendar.getInstance()
    c.add(Calendar.DAY_OF_YEAR, -days)
    return isoFormat().format(c.time)
}

class RowValidation(val row: ReportRow?, val error: String?)

fun validateRow(date: String, system: SystemType?, kwhText: String, peakText: String): RowValidation {
    fun fail(msg: String) = RowValidation(null, msg)
    if (!isValidDate(date.trim())) return fail("Дата має бути у форматі РРРР-ММ-ДД і існувати в календарі")
    if (system == null) return fail("Оберіть систему")
    val kwh = kwhText.trim().replace(',', '.').toFloatOrNull()?.takeIf { it.isFinite() } ?: return fail("Споживання має бути числом")
    val peak = peakText.trim().replace(',', '.').toFloatOrNull()?.takeIf { it.isFinite() } ?: return fail("Пікова потужність має бути числом")
    if (kwh <= 0f || kwh > 100_000f) return fail("Споживання має бути в межах (0; 100000] кВт·год")
    if (peak < 0f || peak > 10_000f) return fail("Пікова потужність має бути в межах [0; 10000] кВт")
    return RowValidation(ReportRow(date.trim(), system, kwh, peak), null)
}

/** Every [step]-th label is drawn on a chart axis so that labels do not overlap. */
fun labelStep(count: Int, maxLabels: Int = 10): Int = ceil(count / maxLabels.toDouble()).toInt().coerceAtLeast(1)
