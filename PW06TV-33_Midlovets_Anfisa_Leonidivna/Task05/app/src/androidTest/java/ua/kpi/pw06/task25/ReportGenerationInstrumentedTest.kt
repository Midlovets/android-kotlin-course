package ua.kpi.pw06.task25

import android.app.Application
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import ua.kpi.pw06.task24.data.ReportRepository
import ua.kpi.pw06.task24.model.ReportRequest
import ua.kpi.pw06.task24.model.ReportSection
import ua.kpi.pw06.task24.viewmodel.ReportUiState
import ua.kpi.pw06.task24.viewmodel.ReportViewModel
import java.io.File

/** Real PdfDocument / PdfRenderer: the generated file is opened and inspected. */
@RunWith(AndroidJUnit4::class)
class ReportGenerationInstrumentedTest {

    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val reportsDir get() = File(app.filesDir, "reports")

    @Before
    fun setUp() = clean()

    @After
    fun tearDown() = clean()

    private fun clean() {
        reportsDir.listFiles()?.forEach { it.delete() }
    }

    private fun pageInfo(file: File): Triple<Int, Int, Int> {
        val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        val renderer = PdfRenderer(pfd)
        try {
            val page = renderer.openPage(0)
            try {
                return Triple(renderer.pageCount, page.width, page.height)
            } finally {
                page.close()
            }
        } finally {
            renderer.close()
            pfd.close()
        }
    }

    private fun request(repo: ReportRepository, sections: Set<ReportSection>, empty: Boolean = false) =
        ReportRequest(
            "Корпус А", "Тестовий Автор", "Нотатка аудитора",
            if (empty) emptyList() else repo.demoRows("Корпус А"), sections
        )

    @Test
    fun full_report_is_a_valid_multi_page_a4_pdf() {
        val repo = ReportRepository(app)
        val (file, pages) = repo.generate(request(repo, ReportSection.entries.toSet()))
        assertTrue(file.exists() && file.length() > 2_000)
        assertEquals("%PDF", file.inputStream().use { s -> ByteArray(4).also { s.read(it) }.decodeToString() })
        val (count, w, h) = pageInfo(file)
        assertEquals(pages, count)
        assertTrue("expected several pages, got $count", count >= 3)
        assertEquals(595, w)
        assertEquals(842, h)
    }

    @Test
    fun title_only_report_has_exactly_one_page() {
        val repo = ReportRepository(app)
        val (file, pages) = repo.generate(request(repo, setOf(ReportSection.TITLE), empty = true))
        assertEquals(1, pages)
        assertEquals(1, pageInfo(file).first)
    }

    @Test
    fun report_without_data_does_not_crash_with_all_sections() {
        val repo = ReportRepository(app)
        val (file, pages) = repo.generate(request(repo, ReportSection.entries.toSet(), empty = true))
        assertTrue(file.length() > 0)
        assertEquals(pages, pageInfo(file).first)
    }

    @Test
    fun table_grows_with_the_number_of_rows() {
        val repo = ReportRepository(app)
        val rows = repo.demoRows("Корпус А")
        val small = repo.generate(ReportRequest("Корпус А", "", "", rows.take(8), setOf(ReportSection.TABLE))).second
        val big = repo.generate(ReportRequest("Корпус А", "", "", rows + rows + rows, setOf(ReportSection.TABLE))).second
        assertTrue("small=$small big=$big", big > small)
    }

    @Test
    fun very_long_notes_and_names_are_wrapped_without_failure() {
        val repo = ReportRepository(app)
        val notes = "дуже довге речення без переносів ".repeat(400)
        val (file, pages) = repo.generate(
            ReportRequest("Корпус А", "А".repeat(300), notes, repo.demoRows("Корпус А"), ReportSection.entries.toSet())
        )
        assertEquals(pages, pageInfo(file).first)
    }

    @Test
    fun list_returns_generated_files_newest_first_and_delete_removes_them() {
        val repo = ReportRepository(app)
        val a = repo.generate(request(repo, setOf(ReportSection.TITLE), empty = true)).first
        // file names carry a one-second timestamp, so wait to get two different files
        Thread.sleep(1_100)
        val b = repo.generate(request(repo, setOf(ReportSection.TITLE), empty = true)).first
        val listed = repo.list()
        assertTrue(listed.size >= 2)
        assertEquals(b.name, listed.first().name)
        assertTrue(repo.delete(a))
        assertTrue(repo.list().none { it.name == a.name })
    }

    private fun createViewModel(): ReportViewModel {
        lateinit var vm: ReportViewModel
        InstrumentationRegistry.getInstrumentation().runOnMainSync { vm = ReportViewModel(app) }
        return vm
    }

    private fun await(vm: ReportViewModel, p: (ReportUiState) -> Boolean): ReportUiState =
        runBlocking { withTimeout(15_000) { vm.state.first(p) } }

    @Test
    fun view_model_refuses_to_generate_without_data() {
        val vm = createViewModel()
        vm.generate()
        assertEquals("Додайте записи або завантажте демо-дані", vm.state.value.message)
        assertTrue(!vm.state.value.generating)
    }

    @Test
    fun view_model_refuses_to_generate_without_sections() {
        val vm = createViewModel()
        ReportSection.entries.forEach { vm.toggleSection(it) }
        vm.generate()
        assertEquals("Оберіть хоча б один розділ звіту", vm.state.value.message)
    }

    @Test
    fun view_model_generates_a_report_in_the_background() {
        val vm = createViewModel()
        vm.setAuthor("Тестовий Автор")
        vm.seedDemo()
        vm.generate()
        val s = await(vm) { it.message?.startsWith("Звіт сформовано") == true }
        assertTrue(!s.generating)
        assertTrue(s.preview!!.exists())
        assertTrue(s.reports.any { it.name == s.preview!!.name })
    }

    @Test
    fun deleting_a_report_closes_the_preview_and_refreshes_the_list() {
        val vm = createViewModel()
        vm.seedDemo()
        vm.generate()
        val file = await(vm) { it.preview != null }.preview!!
        vm.delete(file)
        val s = await(vm) { it.preview == null && it.reports.none { r -> r.name == file.name } }
        assertTrue(!file.exists())
        assertEquals(null, s.preview)
    }
}
