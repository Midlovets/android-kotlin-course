package ua.kpi.pw06.task25

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import ua.kpi.pw06.task21.model.IndicatorId
import ua.kpi.pw06.task21.viewmodel.AuditViewModel
import kotlin.math.abs

@OptIn(ExperimentalCoroutinesApi::class)
class AuditViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    @Test
    fun initial_state_is_nominal() {
        val s = AuditViewModel().state.value
        assertEquals(45f, s.power, 0f)
        assertEquals(22f, s.temperature, 0f)
        assertEquals(0f, s.vibration, 0f)
        assertEquals(96.5f, s.efficiency, 0.001f)
        assertFalse(s.live)
        assertNull(s.selected)
    }

    @Test
    fun setValue_clamps_to_the_indicator_range() {
        val vm = AuditViewModel()
        vm.setValue(IndicatorId.POWER, 150f)
        assertEquals(100f, vm.state.value.power, 0f)
        vm.setValue(IndicatorId.POWER, -5f)
        assertEquals(0f, vm.state.value.power, 0f)
        vm.setValue(IndicatorId.TEMPERATURE, 50f)
        assertEquals(35f, vm.state.value.temperature, 0f)
        vm.setValue(IndicatorId.TEMPERATURE, 5f)
        assertEquals(10f, vm.state.value.temperature, 0f)
    }

    @Test
    fun derived_and_sensor_indicators_cannot_be_set_manually() {
        val vm = AuditViewModel()
        val before = vm.state.value
        vm.setValue(IndicatorId.EFFICIENCY, 1f)
        vm.setValue(IndicatorId.VIBRATION, 99f)
        assertEquals(before, vm.state.value)
    }

    @Test
    fun efficiency_is_recomputed_when_inputs_change() {
        val vm = AuditViewModel()
        val before = vm.state.value.efficiency
        vm.setValue(IndicatorId.POWER, 100f)
        vm.onVibration(80f)
        assertTrue(vm.state.value.efficiency < before)
        assertEquals(38f, vm.state.value.efficiency, 0.001f)
    }

    @Test
    fun vibration_from_sensor_is_clamped() {
        val vm = AuditViewModel()
        vm.onVibration(500f)
        assertEquals(100f, vm.state.value.vibration, 0f)
        vm.onVibration(-3f)
        assertEquals(0f, vm.state.value.vibration, 0f)
    }

    @Test
    fun select_toggles_the_same_indicator() {
        val vm = AuditViewModel()
        vm.select(IndicatorId.POWER)
        assertEquals(IndicatorId.POWER, vm.state.value.selected)
        vm.select(IndicatorId.TEMPERATURE)
        assertEquals(IndicatorId.TEMPERATURE, vm.state.value.selected)
        vm.select(IndicatorId.TEMPERATURE)
        assertNull(vm.state.value.selected)
    }

    @Test
    fun live_mode_updates_values_every_1500_ms_within_bounds() = runTest {
        val vm = AuditViewModel()
        vm.setLive(true)
        runCurrent()
        assertEquals(45f, vm.state.value.power, 0f)

        advanceTimeBy(1_501)
        runCurrent()
        val s = vm.state.value
        assertTrue(s.live)
        assertTrue("power step", abs(s.power - 45f) <= 8f)
        assertTrue("temperature step", abs(s.temperature - 22f) <= 0.8f)
        assertTrue("something changed", s.power != 45f || s.temperature != 22f)

        advanceTimeBy(30_000)
        runCurrent()
        assertTrue(vm.state.value.power in 5f..100f)
        assertTrue(vm.state.value.temperature in 10f..35f)
        vm.setLive(false)
    }

    @Test
    fun live_mode_does_not_change_anything_before_the_first_tick() = runTest {
        val vm = AuditViewModel()
        vm.setLive(true)
        advanceTimeBy(1_400)
        runCurrent()
        assertEquals(45f, vm.state.value.power, 0f)
        vm.setLive(false)
    }

    @Test
    fun turning_live_mode_off_stops_the_updates() = runTest {
        val vm = AuditViewModel()
        vm.setLive(true)
        advanceTimeBy(3_100)
        runCurrent()
        vm.setLive(false)
        val frozen = vm.state.value
        advanceTimeBy(20_000)
        runCurrent()
        assertEquals(frozen, vm.state.value)
        assertFalse(vm.state.value.live)
    }

    @Test
    fun repeated_setLive_true_keeps_a_single_update_loop() = runTest {
        val vm = AuditViewModel()
        repeat(5) { vm.setLive(true) }
        advanceTimeBy(1_501)
        runCurrent()
        // one loop changes power by at most 8, five loops would exceed that on average
        assertTrue(abs(vm.state.value.power - 45f) <= 8f)
        vm.setLive(false)
    }

    @Test
    fun reset_restores_defaults_stops_live_mode_and_keeps_the_sensor_value() = runTest {
        val vm = AuditViewModel()
        vm.setValue(IndicatorId.POWER, 90f)
        vm.onVibration(30f)
        vm.setLive(true)
        advanceTimeBy(2_000)
        runCurrent()

        vm.reset()
        val s = vm.state.value
        assertEquals(45f, s.power, 0f)
        assertEquals(22f, s.temperature, 0f)
        assertEquals(30f, s.vibration, 0f)
        assertFalse(s.live)

        advanceTimeBy(10_000)
        runCurrent()
        assertEquals(s, vm.state.value)
    }
}
