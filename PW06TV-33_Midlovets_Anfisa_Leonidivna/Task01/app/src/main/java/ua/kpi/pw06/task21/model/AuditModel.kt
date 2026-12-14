package ua.kpi.pw06.task21.model

import kotlin.math.abs
import kotlin.math.max

enum class IndicatorId { POWER, TEMPERATURE, EFFICIENCY, VIBRATION }

enum class Status { OK, WARNING, CRITICAL }

fun Status.label(): String = when (this) {
    Status.OK -> "норма"
    Status.WARNING -> "попередження"
    Status.CRITICAL -> "критично"
}

enum class Trend { UP, DOWN, FLAT }

/** Static description of one dashboard indicator. [marks] are the values where the status changes. */
data class IndicatorSpec(
    val id: IndicatorId,
    val title: String,
    val unit: String,
    val min: Float,
    val max: Float,
    val editable: Boolean,
    val source: String,
    val marks: List<Float>
)

object AuditSpecs {
    val all = listOf(
        IndicatorSpec(IndicatorId.POWER, "Споживана потужність", "кВт", 0f, 100f, true,
            "задається вручну або «живими» даними", listOf(65f, 85f)),
        IndicatorSpec(IndicatorId.TEMPERATURE, "Температура у приміщенні", "°C", 10f, 35f, true,
            "задається вручну або «живими» даними", listOf(16f, 19f, 25f, 28f)),
        IndicatorSpec(IndicatorId.EFFICIENCY, "Енергоефективність будівлі", "%", 0f, 100f, false,
            "розраховується з інших показників", listOf(45f, 70f)),
        IndicatorSpec(IndicatorId.VIBRATION, "Вібрація обладнання", "%", 0f, 100f, false,
            "акселерометр пристрою", listOf(25f, 60f))
    )

    fun of(id: IndicatorId): IndicatorSpec = all.first { it.id == id }
}

fun statusOf(id: IndicatorId, v: Float): Status = when (id) {
    IndicatorId.POWER -> when {
        v > 85f -> Status.CRITICAL
        v > 65f -> Status.WARNING
        else -> Status.OK
    }
    IndicatorId.TEMPERATURE -> {
        val d = abs(v - 22f)
        when {
            d > 6f -> Status.CRITICAL
            d > 3f -> Status.WARNING
            else -> Status.OK
        }
    }
    IndicatorId.EFFICIENCY -> when {
        v < 45f -> Status.CRITICAL
        v < 70f -> Status.WARNING
        else -> Status.OK
    }
    IndicatorId.VIBRATION -> when {
        v > 60f -> Status.CRITICAL
        v > 25f -> Status.WARNING
        else -> Status.OK
    }
}

/** Efficiency falls when load grows, comfort is violated or equipment vibrates. */
fun computeEfficiency(power: Float, temperature: Float, vibration: Float): Float =
    (100f - max(0f, power - 40f) * 0.7f - abs(temperature - 22f) * 2.5f - vibration * 0.25f)
        .coerceIn(0f, 100f)

fun recommendation(id: IndicatorId, status: Status): String = when (id) {
    IndicatorId.POWER -> when (status) {
        Status.OK -> "Споживання в межах норми. Втручання не потрібне."
        Status.WARNING -> "Навантаження наближається до ліміту: перевірте режими опалення, вентиляції та освітлення."
        Status.CRITICAL -> "Ліміт потужності перевищено: вимкніть непріоритетних споживачів."
    }
    IndicatorId.TEMPERATURE -> when (status) {
        Status.OK -> "Температура в комфортному діапазоні 19–25 °C."
        Status.WARNING -> "Відхилення від комфортного діапазону: відкоригуйте уставку клімат-системи."
        Status.CRITICAL -> "Сильне відхилення температури: перевірте систему опалення або кондиціювання."
    }
    IndicatorId.EFFICIENCY -> when (status) {
        Status.OK -> "Будівля працює енергоефективно."
        Status.WARNING -> "Ефективність знижена: проаналізуйте найбільших споживачів і мікроклімат."
        Status.CRITICAL -> "Низька ефективність: потрібне позачергове енергетичне обстеження."
    }
    IndicatorId.VIBRATION -> when (status) {
        Status.OK -> "Вібрація обладнання в межах норми."
        Status.WARNING -> "Підвищена вібрація: перевірте кріплення двигунів і вентиляторів."
        Status.CRITICAL -> "Небезпечна вібрація: зупиніть обладнання та огляньте опори."
    }
}
