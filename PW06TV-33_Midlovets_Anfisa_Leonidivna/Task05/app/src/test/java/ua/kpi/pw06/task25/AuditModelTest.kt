package ua.kpi.pw06.task25

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.pw06.task21.model.AuditSpecs
import ua.kpi.pw06.task21.model.IndicatorId
import ua.kpi.pw06.task21.model.IndicatorId.EFFICIENCY
import ua.kpi.pw06.task21.model.IndicatorId.POWER
import ua.kpi.pw06.task21.model.IndicatorId.TEMPERATURE
import ua.kpi.pw06.task21.model.IndicatorId.VIBRATION
import ua.kpi.pw06.task21.model.Status
import ua.kpi.pw06.task21.model.Status.CRITICAL
import ua.kpi.pw06.task21.model.Status.OK
import ua.kpi.pw06.task21.model.Status.WARNING
import ua.kpi.pw06.task21.model.computeEfficiency
import ua.kpi.pw06.task21.model.label
import ua.kpi.pw06.task21.model.recommendation
import ua.kpi.pw06.task21.model.statusOf

class AuditModelTest {

    private fun check(id: IndicatorId, vararg cases: Pair<Float, Status>) {
        for ((value, expected) in cases) {
            assertEquals("$id at $value", expected, statusOf(id, value))
        }
    }

    @Test
    fun power_status_changes_exactly_above_thresholds() = check(
        POWER, 0f to OK, 65f to OK, 65.01f to WARNING, 85f to WARNING, 85.01f to CRITICAL, 100f to CRITICAL
    )

    @Test
    fun temperature_is_judged_by_distance_from_22_degrees() = check(
        TEMPERATURE,
        22f to OK, 19f to OK, 25f to OK,
        18.9f to WARNING, 25.1f to WARNING, 16f to WARNING, 28f to WARNING,
        15.9f to CRITICAL, 28.1f to CRITICAL, 10f to CRITICAL, 35f to CRITICAL
    )

    @Test
    fun efficiency_status_is_lower_is_worse() = check(
        EFFICIENCY, 100f to OK, 70f to OK, 69.9f to WARNING, 45f to WARNING, 44.9f to CRITICAL, 0f to CRITICAL
    )

    @Test
    fun vibration_status_is_higher_is_worse() = check(
        VIBRATION, 0f to OK, 25f to OK, 25.1f to WARNING, 60f to WARNING, 60.1f to CRITICAL, 100f to CRITICAL
    )

    @Test
    fun efficiency_is_100_for_nominal_conditions() {
        assertEquals(100f, computeEfficiency(40f, 22f, 0f), 0.001f)
        assertEquals(100f, computeEfficiency(0f, 22f, 0f), 0.001f)
    }

    @Test
    fun efficiency_matches_the_formula() {
        assertEquals(96.5f, computeEfficiency(45f, 22f, 0f), 0.001f)
        assertEquals(58f, computeEfficiency(100f, 22f, 0f), 0.001f)
        assertEquals(3f, computeEfficiency(100f, 10f, 100f), 0.001f)
    }

    @Test
    fun efficiency_is_clamped_for_out_of_range_input() {
        assertEquals(0f, computeEfficiency(1000f, 22f, 0f), 0.001f)
        assertEquals(0f, computeEfficiency(1000f, 100f, 1000f), 0.001f)
        assertEquals(100f, computeEfficiency(-50f, 22f, -10f), 0.001f)
    }

    @Test
    fun efficiency_never_grows_when_a_factor_gets_worse() {
        var prev = computeEfficiency(0f, 22f, 0f)
        for (p in 1..100) {
            val cur = computeEfficiency(p.toFloat(), 22f, 0f)
            assertTrue("power $p", cur <= prev)
            prev = cur
        }
        prev = computeEfficiency(40f, 22f, 0f)
        for (v in 1..100) {
            val cur = computeEfficiency(40f, 22f, v.toFloat())
            assertTrue("vibration $v", cur <= prev)
            prev = cur
        }
    }

    @Test
    fun every_indicator_has_a_unique_recommendation_for_each_status() {
        for (id in IndicatorId.entries) {
            val texts = Status.entries.map { recommendation(id, it) }
            assertTrue(texts.all { it.isNotBlank() })
            assertEquals("texts for $id must differ", 3, texts.toSet().size)
        }
    }

    @Test
    fun status_labels_are_distinct() {
        assertEquals(3, Status.entries.map { it.label() }.toSet().size)
    }

    @Test
    fun specs_cover_every_indicator_once_with_consistent_ranges() {
        assertEquals(IndicatorId.entries.toSet(), AuditSpecs.all.map { it.id }.toSet())
        assertEquals(IndicatorId.entries.size, AuditSpecs.all.size)
        for (spec in AuditSpecs.all) {
            assertTrue(spec.min < spec.max)
            assertTrue(spec.marks.all { it in spec.min..spec.max })
            assertEquals(spec, AuditSpecs.of(spec.id))
        }
        assertNotEquals(AuditSpecs.of(POWER), AuditSpecs.of(VIBRATION))
    }
}
