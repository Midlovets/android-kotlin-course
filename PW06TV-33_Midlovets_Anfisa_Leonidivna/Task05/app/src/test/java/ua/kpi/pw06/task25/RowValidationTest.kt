package ua.kpi.pw06.task25

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.pw06.task24.model.isValidDate
import ua.kpi.pw06.task24.model.labelStep
import ua.kpi.pw06.task24.model.validateRow
import ua.kpi.pw06.task24.model.SystemType as ReportSystem

class RowValidationTest {

    @Test
    fun valid_row_is_built_from_text_input() {
        val r = validateRow(" 2026-03-15 ", ReportSystem.LIGHTING, "120,5", "8").row
        assertNotNull(r)
        assertEquals("2026-03-15", r!!.date)
        assertEquals(ReportSystem.LIGHTING, r.system)
        assertEquals(120.5f, r.kwh, 0f)
        assertEquals(8f, r.peakKw, 0f)
    }

    @Test
    fun invalid_dates_are_rejected() {
        listOf("", "2026-02-30", "2025-02-29", "2026-13-01", "01-02-2026").forEach {
            val v = validateRow(it, ReportSystem.HVAC, "10", "1")
            assertNull(it, v.row)
            assertTrue(v.error!!.contains("Дата"))
        }
        assertTrue(isValidDate("2028-02-29"))
        assertFalse(isValidDate("2100-02-29"))
    }

    @Test
    fun system_is_required() {
        assertTrue(validateRow("2026-03-15", null, "10", "1").error!!.contains("систему"))
    }

    @Test
    fun numeric_boundaries() {
        assertNotNull(validateRow("2026-03-15", ReportSystem.HVAC, "100000", "10000").row)
        assertNotNull(validateRow("2026-03-15", ReportSystem.HVAC, "0.001", "0").row)
        assertNull(validateRow("2026-03-15", ReportSystem.HVAC, "0", "1").row)
        assertNull(validateRow("2026-03-15", ReportSystem.HVAC, "100000.1", "1").row)
        assertNull(validateRow("2026-03-15", ReportSystem.HVAC, "10", "-1").row)
        assertNull(validateRow("2026-03-15", ReportSystem.HVAC, "10", "10000.1").row)
    }

    @Test
    fun text_that_is_not_a_finite_number_is_rejected() {
        listOf("", "ten", "NaN", "Infinity", "-Infinity", "1,2,3").forEach {
            assertNull("kwh '$it'", validateRow("2026-03-15", ReportSystem.HVAC, it, "1").row)
            assertNull("peak '$it'", validateRow("2026-03-15", ReportSystem.HVAC, "10", it).row)
        }
    }

    @Test
    fun axis_label_step_keeps_labels_from_overlapping() {
        assertEquals(1, labelStep(0))
        assertEquals(1, labelStep(1))
        assertEquals(1, labelStep(10))
        assertEquals(2, labelStep(11))
        assertEquals(3, labelStep(30))
        assertEquals(10, labelStep(100))
        assertEquals(3, labelStep(5, maxLabels = 2))
        assertEquals(1, labelStep(-5))
    }

    @Test
    fun label_step_never_leaves_more_labels_than_allowed() {
        for (count in 1..400) {
            val step = labelStep(count)
            val drawn = (count + step - 1) / step
            assertTrue("count=$count drawn=$drawn", drawn <= 10)
        }
    }
}
