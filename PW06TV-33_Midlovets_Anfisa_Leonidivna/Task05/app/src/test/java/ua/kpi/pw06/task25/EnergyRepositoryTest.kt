package ua.kpi.pw06.task25

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import ua.kpi.pw06.task22.data.EnergyRepository
import ua.kpi.pw06.task22.model.Buildings
import ua.kpi.pw06.task22.model.StorageFormat
import ua.kpi.pw06.task22.model.SystemType
import ua.kpi.pw06.task22.model.isValidDate
import ua.kpi.pw06.task22.model.validateRecord
import java.io.File

/** Asynchronous checks: suspend functions that switch to Dispatchers.IO. */
class EnergyRepositoryTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun saved_data_can_be_loaded_back_in_both_formats() = runTest {
        val repo = EnergyRepository(tmp.root)
        val data = repo.demoData().take(25)
        for (format in StorageFormat.entries) {
            assertNull(repo.save(format, data))
            assertTrue(repo.fileFor(format).exists())
            assertEquals(data, repo.load(format).records)
        }
    }

    @Test
    fun loading_before_the_first_save_gives_an_empty_list() = runTest {
        val r = EnergyRepository(tmp.root).load(StorageFormat.JSON)
        assertTrue(r.records.isEmpty())
        assertNull(r.error)
    }

    @Test
    fun save_to_a_missing_directory_returns_an_error_message() = runTest {
        val repo = EnergyRepository(File(tmp.root, "no/such/dir"))
        val error = repo.save(StorageFormat.CSV, repo.demoData().take(3))
        assertNotNull(error)
        assertTrue(error!!.startsWith("Не вдалося зберегти"))
    }

    @Test
    fun the_two_formats_use_separate_files() = runTest {
        val repo = EnergyRepository(tmp.root)
        repo.save(StorageFormat.CSV, repo.demoData().take(10))
        repo.save(StorageFormat.JSON, repo.demoData().take(4))
        assertEquals(10, repo.load(StorageFormat.CSV).records.size)
        assertEquals(4, repo.load(StorageFormat.JSON).records.size)
    }

    @Test
    fun demo_data_is_deterministic_and_complete() {
        val repo = EnergyRepository(tmp.root)
        val a = repo.demoData()
        assertEquals(30 * Buildings.all.size * SystemType.entries.size, a.size)
        assertEquals(a, repo.demoData())
        assertEquals(30, a.map { it.date }.toSet().size)
        assertTrue(a.all { isValidDate(it.date) && it.kwh > 0f && it.peakKw >= 0f && it.building in Buildings.all })
    }

    @Test
    fun every_demo_record_passes_form_validation() {
        for (r in EnergyRepository(tmp.root).demoData()) {
            val v = validateRecord(r.date, r.building, r.system, r.kwh.toString(), r.peakKw.toString())
            assertNotNull("${r.date} ${r.system}: ${v.error}", v.record)
        }
    }
}
