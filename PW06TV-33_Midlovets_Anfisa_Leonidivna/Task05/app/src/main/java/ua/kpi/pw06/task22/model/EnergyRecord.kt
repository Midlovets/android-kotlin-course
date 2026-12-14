package ua.kpi.pw06.task22.model

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

enum class SystemType(val title: String, val code: String) {
    LIGHTING("Освітлення", "lighting"),
    HVAC("Клімат", "hvac"),
    SOCKETS("Розетки", "sockets"),
    VENTILATION("Вентиляція", "ventilation");

    companion object {
        fun fromCode(code: String): SystemType? = entries.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) }
    }
}

enum class StorageFormat(val ext: String, val title: String) {
    CSV("csv", "CSV"),
    JSON("json", "JSON")
}

/** [date] is stored as ISO "yyyy-MM-dd", so plain string comparison orders dates correctly. */
data class EnergyRecord(
    val date: String,
    val building: String,
    val system: SystemType,
    val kwh: Float,
    val peakKw: Float
)

object Buildings {
    val all = listOf("Корпус А", "Корпус Б", "Адмінбудівля")
}

private fun isoFormat() = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }

fun isValidDate(s: String): Boolean =
    Regex("""\d{4}-\d{2}-\d{2}""").matches(s) && runCatching { isoFormat().parse(s) }.getOrNull() != null

fun isoDaysAgo(days: Int): String {
    val c = Calendar.getInstance()
    c.add(Calendar.DAY_OF_YEAR, -days)
    return isoFormat().format(c.time)
}

fun isWeekendDaysAgo(days: Int): Boolean {
    val c = Calendar.getInstance()
    c.add(Calendar.DAY_OF_YEAR, -days)
    val d = c.get(Calendar.DAY_OF_WEEK)
    return d == Calendar.SATURDAY || d == Calendar.SUNDAY
}

class ValidationResult(val record: EnergyRecord?, val error: String?)

/** Validates raw form input and builds a record or an error message. */
fun validateRecord(
    date: String,
    building: String,
    system: SystemType?,
    kwhText: String,
    peakText: String
): ValidationResult {
    fun fail(msg: String) = ValidationResult(null, msg)
    if (!isValidDate(date.trim())) return fail("Дата має бути у форматі РРРР-ММ-ДД і існувати в календарі")
    if (building.isBlank()) return fail("Оберіть будівлю")
    if (system == null) return fail("Оберіть систему")
    val kwh = kwhText.trim().replace(',', '.').toFloatOrNull()?.takeIf { it.isFinite() }
        ?: return fail("Споживання має бути числом")
    val peak = peakText.trim().replace(',', '.').toFloatOrNull()?.takeIf { it.isFinite() }
        ?: return fail("Пікова потужність має бути числом")
    if (kwh <= 0f || kwh > 100_000f) return fail("Споживання має бути в межах (0; 100000] кВт·год")
    if (peak < 0f || peak > 10_000f) return fail("Пікова потужність має бути в межах [0; 10000] кВт")
    return ValidationResult(EnergyRecord(date.trim(), building, system, kwh, peak), null)
}
