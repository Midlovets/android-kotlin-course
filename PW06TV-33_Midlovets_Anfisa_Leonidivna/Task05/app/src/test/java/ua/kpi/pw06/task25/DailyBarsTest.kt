package ua.kpi.pw06.task25

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.pw06.task22.components.dailyBars
import ua.kpi.pw06.task22.model.EnergyRecord
import ua.kpi.pw06.task22.model.SystemType

class DailyBarsTest {

    private fun rec(date: String, system: SystemType, kwh: Float) = EnergyRecord(date, "Корпус А", system, kwh, 1f)

    @Test
    fun empty_list_gives_no_bars() {
        assertTrue(dailyBars(emptyList()).isEmpty())
    }

    @Test
    fun records_of_one_day_are_stacked_by_system() {
        val bars = dailyBars(
            listOf(
                rec("2026-03-01", SystemType.HVAC, 10f),
                rec("2026-03-01", SystemType.HVAC, 5f),
                rec("2026-03-01", SystemType.LIGHTING, 2f)
            )
        )
        assertEquals(1, bars.size)
        assertEquals(15f, bars[0].bySystem.getValue(SystemType.HVAC), 0.001f)
        assertEquals(2f, bars[0].bySystem.getValue(SystemType.LIGHTING), 0.001f)
        assertEquals(17f, bars[0].total, 0.001f)
    }

    @Test
    fun bars_are_sorted_by_date() {
        val bars = dailyBars(
            listOf(rec("2026-03-03", SystemType.HVAC, 1f), rec("2026-03-01", SystemType.HVAC, 1f), rec("2026-03-02", SystemType.HVAC, 1f))
        )
        assertEquals(listOf("2026-03-01", "2026-03-02", "2026-03-03"), bars.map { it.date })
    }

    @Test
    fun total_of_all_bars_equals_total_of_records() {
        val records = (1..30).flatMap { d -> SystemType.entries.map { rec("2026-03-%02d".format(d), it, d.toFloat()) } }
        assertEquals(records.sumOf { it.kwh.toDouble() }, dailyBars(records).sumOf { it.total.toDouble() }, 0.01)
    }
}
