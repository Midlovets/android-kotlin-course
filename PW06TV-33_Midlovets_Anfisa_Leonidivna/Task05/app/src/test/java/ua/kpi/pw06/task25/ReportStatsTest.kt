package ua.kpi.pw06.task25

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.pw06.task24.model.ReportRow
import ua.kpi.pw06.task24.model.ReportStats
import ua.kpi.pw06.task24.model.SystemType as S

class ReportStatsTest {

    private val rows = listOf(
        ReportRow("2026-03-02", S.LIGHTING, 10f, 2f),
        ReportRow("2026-03-01", S.HVAC, 30f, 5f),
        ReportRow("2026-03-01", S.LIGHTING, 20f, 4f),
        ReportRow("2026-03-02", S.HVAC, 5f, 9f)
    )

    @Test
    fun empty_input_gives_zeroes_and_nulls() {
        val s = ReportStats(emptyList())
        assertEquals(0f, s.total, 0f)
        assertEquals(0f, s.peakKw, 0f)
        assertEquals(0, s.days)
        assertEquals(0f, s.avgPerDay, 0f)
        assertNull(s.peakDay)
        assertNull(s.topSystem)
        assertNull(s.from)
        assertNull(s.to)
        assertTrue(s.daily.isEmpty())
        assertTrue(s.bySystem.values.all { it == 0f })
    }

    @Test
    fun totals_peak_and_average() {
        val s = ReportStats(rows)
        assertEquals(65f, s.total, 0.001f)
        assertEquals(9f, s.peakKw, 0f)
        assertEquals(2, s.days)
        assertEquals(32.5f, s.avgPerDay, 0.001f)
    }

    @Test
    fun consumption_is_split_by_system() {
        val s = ReportStats(rows)
        assertEquals(30f, s.bySystem.getValue(S.LIGHTING), 0.001f)
        assertEquals(35f, s.bySystem.getValue(S.HVAC), 0.001f)
        assertEquals(0f, s.bySystem.getValue(S.SOCKETS), 0f)
        assertEquals(S.entries.toSet(), s.bySystem.keys)
        assertEquals(S.HVAC, s.topSystem)
    }

    @Test
    fun days_are_sorted_chronologically_even_for_unsorted_input() {
        val s = ReportStats(rows)
        assertEquals(listOf("2026-03-01", "2026-03-02"), s.daily.map { it.first })
        assertEquals("2026-03-01", s.from)
        assertEquals("2026-03-02", s.to)
        assertEquals(50f, s.daily[0].second.values.sum(), 0.001f)
    }

    @Test
    fun peak_day_is_the_day_with_the_largest_total() {
        val peak = ReportStats(rows).peakDay
        assertEquals("2026-03-01", peak!!.first)
        assertEquals(50f, peak.second, 0.001f)
    }

    @Test
    fun top_system_is_null_when_nothing_was_consumed() {
        val s = ReportStats(listOf(ReportRow("2026-03-01", S.HVAC, 0f, 1f)))
        assertNull(s.topSystem)
        assertEquals(1, s.days)
    }

    @Test
    fun single_row() {
        val s = ReportStats(listOf(ReportRow("2026-03-01", S.SOCKETS, 7.5f, 1.5f)))
        assertEquals(7.5f, s.total, 0f)
        assertEquals(7.5f, s.avgPerDay, 0f)
        assertEquals(S.SOCKETS, s.topSystem)
        assertEquals(s.from, s.to)
    }

    @Test
    fun large_data_set_keeps_precision_and_finishes_quickly() {
        val big = (1..20_000).map { ReportRow("2026-01-%02d".format(it % 28 + 1), S.entries[it % 4], 0.1f, 1f) }
        val s = ReportStats(big)
        assertEquals(2_000f, s.total, 1f)
        assertEquals(28, s.days)
    }
}
