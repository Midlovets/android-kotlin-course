package ua.kpi.pw06.task25

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.pw06.task22.model.SystemType
import ua.kpi.pw06.task22.model.isValidDate
import ua.kpi.pw06.task22.model.validateRecord

class RecordValidationTest {

    private fun validate(
        date: String = "2026-03-15",
        building: String = "Корпус А",
        system: SystemType? = SystemType.HVAC,
        kwh: String = "12.5",
        peak: String = "3"
    ) = validateRecord(date, building, system, kwh, peak)

    private fun assertRejected(error: String?, part: String) {
        assertNotNull("error expected", error)
        assertTrue("'$error' should mention '$part'", error!!.contains(part))
    }

    @Test
    fun valid_input_builds_a_record() {
        val r = validate().record
        assertNotNull(r)
        assertEquals("2026-03-15", r!!.date)
        assertEquals(SystemType.HVAC, r.system)
        assertEquals(12.5f, r.kwh, 0f)
        assertEquals(3f, r.peakKw, 0f)
    }

    @Test
    fun comma_decimal_separator_and_spaces_are_accepted() {
        val r = validate(date = " 2026-03-15 ", kwh = " 12,5 ", peak = "3,25").record
        assertNotNull(r)
        assertEquals("2026-03-15", r!!.date)
        assertEquals(12.5f, r.kwh, 0f)
        assertEquals(3.25f, r.peakKw, 0f)
    }

    @Test
    fun calendar_dates_are_checked_strictly() {
        val valid = listOf("2026-03-15", "2024-02-29", "2000-02-29", "2026-12-31", "2026-01-01")
        val invalid = listOf(
            "", " ", "2026-02-30", "2026-02-29", "1900-02-29", "2026-13-01", "2026-00-10",
            "2026-04-31", "2026-1-1", "15.03.2026", "2026/03/15", "2026-03-15T10:00", "abcd-ef-gh"
        )
        valid.forEach { assertTrue(it, isValidDate(it)) }
        invalid.forEach { assertFalse("'$it' must be rejected", isValidDate(it)) }
    }

    @Test
    fun invalid_date_is_reported_first() {
        val v = validate(date = "2026-02-30", building = "", system = null, kwh = "x", peak = "y")
        assertNull(v.record)
        assertRejected(v.error, "Дата")
    }

    @Test
    fun building_and_system_are_required() {
        assertRejected(validate(building = "  ").error, "будівлю")
        assertRejected(validate(system = null).error, "систему")
    }

    @Test
    fun consumption_boundaries() {
        assertNotNull(validate(kwh = "0.01").record)
        assertNotNull(validate(kwh = "100000").record)
        listOf("0", "-1", "100000.5", "100001").forEach {
            assertNull(it, validate(kwh = it).record)
            assertRejected(validate(kwh = it).error, "Споживання")
        }
    }

    @Test
    fun peak_power_boundaries() {
        assertNotNull(validate(peak = "0").record)
        assertNotNull(validate(peak = "10000").record)
        listOf("-0.1", "10000.5").forEach {
            assertNull(it, validate(peak = it).record)
            assertRejected(validate(peak = it).error, "Пікова")
        }
    }

    @Test
    fun non_numeric_input_is_rejected() {
        listOf("", "abc", "1.2.3", "12 5", "--5", "1,2,3").forEach {
            assertRejected(validate(kwh = it).error, "числом")
            assertRejected(validate(peak = it).error, "числом")
        }
    }

    @Test
    fun not_a_number_and_infinity_are_rejected() {
        listOf("NaN", "Infinity", "-Infinity").forEach {
            assertNull("kwh '$it'", validate(kwh = it).record)
            assertNull("peak '$it'", validate(peak = it).record)
        }
    }

    @Test
    fun scientific_notation_is_handled_by_the_range_check() {
        assertNotNull(validate(kwh = "1e2").record)
        assertNull(validate(kwh = "1e10").record)
    }
}
