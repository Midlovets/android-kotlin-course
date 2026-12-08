package com.task19.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.exp
import kotlin.math.pow
import kotlin.random.Random

/** Один набір даних для графіка: підписи осі X та значення (кВт·год). */
data class Series(val labels: List<String>, val values: List<Float>)

/** Усі набори даних енергоаудиту будівлі. */
data class EnergyData(
    val hourly: Series,   // споживання по годинах доби
    val daily: Series,    // по днях (2 тижні)
    val weekly: Series,   // по тижнях
    val systems: Series   // по інженерних системах будівлі
)

/**
 * Генерує (імітує) дані енергоспоживання будівлі та віддає їх через StateFlow.
 * Коли дані змінюються (regenerate / tick) — усі графіки на екрані оновлюються автоматично.
 */
object EnergyRepository {

    private val _data = MutableStateFlow(generate())
    val data: StateFlow<EnergyData> = _data.asStateFlow()

    /** Повністю нові випадкові дані. */
    fun regenerate() {
        _data.value = generate()
    }

    /** «Жива» телеметрія: кожне значення трохи змінюється (±3 %). */
    fun tick() {
        fun jitter(s: Series) = s.copy(values = s.values.map { (it * (1f + (Random.nextFloat() - 0.5f) * 0.06f)) })
        _data.update { it.copy(hourly = jitter(it.hourly), daily = jitter(it.daily), weekly = jitter(it.weekly), systems = jitter(it.systems)) }
    }

    private fun generate(): EnergyData {
        // добовий профіль: вночі низьке споживання, пік близько 13:00 (робочий день)
        val hourly = List(24) { h ->
            val bell = exp(-((h - 13.0).pow(2)) / (2 * 4.0 * 4.0)).toFloat()
            45f + 55f * bell + (Random.nextFloat() - 0.5f) * 12f
        }
        // по днях: у вихідні (кожні 6-й і 7-й день) споживання нижче
        val daily = List(14) { d ->
            val weekend = d % 7 >= 5
            (if (weekend) 560f else 920f) + (Random.nextFloat() - 0.5f) * 90f
        }
        val weekly = List(8) { 5600f + (Random.nextFloat() - 0.5f) * 700f }

        // по системах будівлі
        val systemNames = listOf("Опалення", "Освітлення", "Вентиляція", "Обладнання", "Гаряча вода")
        val systemBase = listOf(420f, 180f, 230f, 260f, 120f)
        val systems = systemBase.map { it + (Random.nextFloat() - 0.5f) * 40f }

        return EnergyData(
            hourly = Series(List(24) { "$it" }, hourly),
            daily = Series(List(14) { "${it + 1}" }, daily),
            weekly = Series(List(8) { "Т${it + 1}" }, weekly),
            systems = Series(systemNames, systems)
        )
    }
}

/** Ковзне середнє (використовується як лінія тренду / прогнозу на комбінованому графіку). */
fun movingAverage(values: List<Float>, window: Int): List<Float> =
    values.indices.map { i ->
        val from = maxOf(0, i - window / 2)
        val to = minOf(values.size - 1, i + window / 2)
        var sum = 0f
        for (k in from..to) sum += values[k]
        sum / (to - from + 1)
    }
