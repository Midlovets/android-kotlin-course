package ua.kpi.pw06.task25

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import ua.kpi.pw06.task22.data.JsonStore
import ua.kpi.pw06.task22.model.StorageFormat
import ua.kpi.pw06.task22.model.SystemType
import ua.kpi.pw06.task22.model.isoDaysAgo
import ua.kpi.pw06.task22.viewmodel.DataViewModel
import ua.kpi.pw06.task22.viewmodel.SortBy
import ua.kpi.pw06.task22.viewmodel.UiState
import java.io.File

/** DataViewModel + repository + real files in the application's internal storage. */
@RunWith(AndroidJUnit4::class)
class DataViewModelInstrumentedTest {

    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val csv get() = File(app.filesDir, "energy_records.csv")
    private val json get() = File(app.filesDir, "energy_records.json")

    @Before
    fun setUp() = cleanFiles()

    @After
    fun tearDown() = cleanFiles()

    private fun cleanFiles() {
        csv.delete()
        json.delete()
    }

    private fun createViewModel(): DataViewModel {
        lateinit var vm: DataViewModel
        InstrumentationRegistry.getInstrumentation().runOnMainSync { vm = DataViewModel(app) }
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        awaitState(vm) { !it.loading }
        return vm
    }

    private fun awaitState(vm: DataViewModel, predicate: (UiState) -> Boolean): UiState =
        runBlocking { withTimeout(5_000) { vm.state.first(predicate) } }

    private fun seeded(): DataViewModel {
        val vm = createViewModel()
        vm.seedDemo()
        awaitState(vm) { it.message == "Завантажено демо-дані" }
        return vm
    }

    @Test
    fun empty_storage_gives_an_empty_screen_state() {
        val s = createViewModel().state.value
        assertTrue(s.all.isEmpty())
        assertTrue(s.visible.isEmpty())
        assertEquals(0, s.skipped)
        assertNull(s.message)
    }

    @Test
    fun demo_data_is_saved_to_the_csv_file() {
        val s = seeded().state.value
        assertEquals(360, s.all.size)
        assertEquals(360, s.visible.size)
        assertEquals(361, csv.readLines().size)
    }

    @Test
    fun building_filter_selects_one_third_of_the_records() {
        val vm = seeded()
        vm.setBuilding("Корпус Б")
        assertEquals(120, vm.state.value.visible.size)
        assertTrue(vm.state.value.visible.all { it.building == "Корпус Б" })
        vm.setBuilding(null)
        assertEquals(360, vm.state.value.visible.size)
    }

    @Test
    fun system_toggle_hides_and_shows_a_system() {
        val vm = seeded()
        vm.toggleSystem(SystemType.HVAC)
        assertEquals(270, vm.state.value.visible.size)
        vm.toggleSystem(SystemType.HVAC)
        assertEquals(360, vm.state.value.visible.size)
    }

    @Test
    fun preset_limits_the_period_to_the_last_days() {
        val vm = seeded()
        vm.setPreset(7)
        val s = vm.state.value
        assertEquals(7 * 12, s.visible.size)
        assertTrue(s.visible.all { it.date >= isoDaysAgo(6) && it.date <= isoDaysAgo(0) })
        vm.setPreset(null)
        assertEquals(360, vm.state.value.visible.size)
    }

    @Test
    fun an_incomplete_or_impossible_date_does_not_limit_the_period() {
        val vm = seeded()
        vm.setFrom("2026-02-30")
        vm.setTo("2026-0")
        assertEquals(360, vm.state.value.visible.size)
    }

    @Test
    fun sorting_by_consumption_works_in_both_directions() {
        val vm = seeded()
        vm.setSort(SortBy.KWH)
        val desc = vm.state.value.visible.map { it.kwh }
        assertTrue(desc.zipWithNext().all { (a, b) -> a >= b })
        vm.toggleDirection()
        val asc = vm.state.value.visible.map { it.kwh }
        assertTrue(asc.zipWithNext().all { (a, b) -> a <= b })
    }

    @Test
    fun invalid_form_input_sets_an_error_and_keeps_the_data() {
        val vm = createViewModel()
        vm.addRecord("2026-02-30", "Корпус А", SystemType.HVAC, "10", "1")
        val s = vm.state.value
        assertNotNull(s.formError)
        assertTrue(s.all.isEmpty())
        assertTrue(!csv.exists())
    }

    @Test
    fun a_valid_record_is_persisted_and_survives_a_new_view_model() {
        val vm = createViewModel()
        vm.addRecord("2026-03-15", "Корпус А", SystemType.HVAC, "12,5", "3")
        awaitState(vm) { it.message == "Запис додано" }
        assertNull(vm.state.value.formError)

        val again = createViewModel().state.value
        assertEquals(1, again.all.size)
        assertEquals(12.5f, again.all[0].kwh, 0f)
    }

    @Test
    fun convert_writes_the_other_format_and_switches_to_it() {
        val vm = seeded()
        vm.convert()
        val s = awaitState(vm) { it.format == StorageFormat.JSON }
        assertTrue(json.exists())
        assertTrue(s.message!!.contains("energy_records.json"))
        assertEquals(360, JsonStore.read(json).records.size)
        assertEquals(360, s.all.size)
    }

    @Test
    fun a_damaged_csv_row_is_skipped_and_reported_on_load() {
        csv.writeText("date,building,system,kwh,peak_kw\n2026-03-01,Корпус А,hvac,10,2\nbroken line\n")
        val s = createViewModel().state.value
        assertEquals(1, s.all.size)
        assertEquals(1, s.skipped)
        assertTrue(s.message!!.contains("Пропущено"))
    }

    @Test
    fun a_corrupted_json_file_is_reported_and_left_untouched() {
        json.writeText("{oops")
        val vm = createViewModel()
        vm.load(StorageFormat.JSON)
        val s = awaitState(vm) { it.format == StorageFormat.JSON && !it.loading }
        assertTrue(s.all.isEmpty())
        assertNotNull(s.message)
        assertEquals("{oops", json.readText())
    }

    @Test
    fun clear_removes_all_records_from_the_file() {
        val vm = seeded()
        vm.clearAll()
        awaitState(vm) { it.message == "Файл очищено" }
        assertTrue(vm.state.value.all.isEmpty())
        assertEquals(1, csv.readLines().size)
    }
}
