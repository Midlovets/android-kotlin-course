package ua.kpi.pw06.task25

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import ua.kpi.pw06.task22.data.CsvStore
import ua.kpi.pw06.task22.data.JsonStore
import ua.kpi.pw06.task22.model.EnergyRecord
import ua.kpi.pw06.task22.model.SystemType
import java.io.File
import java.util.Locale

/** Integration of the stores with real files: round trips, damaged data and format conversion. */
class StoresIntegrationTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val sample = listOf(
        EnergyRecord("2026-03-01", "Корпус А", SystemType.LIGHTING, 12.34f, 1.5f),
        EnergyRecord("2026-03-01", "Адмінбудівля", SystemType.HVAC, 250f, 20.25f),
        EnergyRecord("2026-03-02", "Корпус Б", SystemType.VENTILATION, 0.5f, 0f)
    )

    private fun file(name: String) = File(tmp.root, name)

    @Test
    fun csv_round_trip_keeps_every_field() {
        val f = file("data.csv")
        CsvStore.write(f, sample)
        val r = CsvStore.read(f)
        assertEquals(sample, r.records)
        assertEquals(0, r.skipped)
        assertNull(r.error)
    }

    @Test
    fun json_round_trip_keeps_every_field() {
        val f = file("data.json")
        JsonStore.write(f, sample)
        val r = JsonStore.read(f)
        assertEquals(sample, r.records)
        assertEquals(0, r.skipped)
        assertNull(r.error)
    }

    @Test
    fun conversion_csv_to_json_and_back_does_not_change_the_data() {
        val csv = file("a.csv")
        val json = file("a.json")
        val csv2 = file("b.csv")
        CsvStore.write(csv, sample)
        JsonStore.write(json, CsvStore.read(csv).records)
        CsvStore.write(csv2, JsonStore.read(json).records)
        assertEquals(sample, CsvStore.read(csv2).records)
        assertEquals(csv.readText(), csv2.readText())
    }

    @Test
    fun missing_file_means_empty_data_without_error() {
        for (r in listOf(CsvStore.read(file("none.csv")), JsonStore.read(file("none.json")))) {
            assertTrue(r.records.isEmpty())
            assertEquals(0, r.skipped)
            assertNull(r.error)
        }
    }

    @Test
    fun empty_file_and_header_only_file_give_no_records() {
        val empty = file("empty.csv").apply { writeText("") }
        val header = file("header.csv").apply { writeText("date,building,system,kwh,peak_kw\n") }
        assertTrue(CsvStore.read(empty).records.isEmpty())
        assertTrue(CsvStore.read(header).records.isEmpty())
        assertEquals(0, CsvStore.read(header).skipped)
    }

    @Test
    fun csv_bad_rows_are_skipped_and_counted() {
        val f = file("bad.csv")
        f.writeText(
            """
            date,building,system,kwh,peak_kw
            2026-03-01,Корпус А,hvac,10.5,2.0
            2026-02-30,Корпус А,hvac,10,2
            2026-03-01,Корпус А,gas,10,2
            2026-03-01,Корпус А,hvac,abc,2
            too,few
            
            2026-03-01,Корпус А,hvac,-5,2
            2026-03-01,Корпус А,hvac,NaN,2
            2026-03-01,Корпус А,hvac,10,Infinity
            2026-03-02,Корпус Б,LIGHTING,7,1
            """.trimIndent()
        )
        val r = CsvStore.read(f)
        assertEquals(2, r.records.size)
        assertEquals(7, r.skipped)
        assertEquals(SystemType.LIGHTING, r.records[1].system)
    }

    @Test
    fun csv_with_windows_line_endings_is_read() {
        val f = file("crlf.csv")
        f.writeText("date,building,system,kwh,peak_kw\r\n2026-03-01,Корпус А,hvac,10,2\r\n")
        assertEquals(1, CsvStore.read(f).records.size)
    }

    @Test
    fun corrupted_json_gives_an_error_and_no_records() {
        for (text in listOf("{not json", "", "[]", """{"version":1}""", """{"records":"x"}""")) {
            val f = file("broken.json").apply { writeText(text) }
            val r = JsonStore.read(f)
            assertTrue("'$text'", r.records.isEmpty())
            assertNotNull("'$text'", r.error)
            assertEquals(text, f.readText())
        }
    }

    @Test
    fun json_entries_with_missing_or_wrong_fields_are_skipped() {
        val f = file("partial.json")
        f.writeText(
            """
            {"version":1,"records":[
              {"date":"2026-03-01","building":"Корпус А","system":"hvac","kwh":5.5,"peakKw":1.0},
              {"date":"2026-03-01","building":"Корпус А","system":"hvac"},
              {"date":"2026-03-99","building":"Корпус А","system":"hvac","kwh":5,"peakKw":1},
              {"date":"2026-03-01","building":"","system":"hvac","kwh":5,"peakKw":1},
              {"date":"2026-03-01","building":"Корпус А","system":"hvac","kwh":0,"peakKw":1},
              42,
              null
            ]}
            """.trimIndent()
        )
        val r = JsonStore.read(f)
        assertEquals(1, r.records.size)
        assertEquals(6, r.skipped)
        assertNull(r.error)
    }

    @Test
    fun writing_replaces_the_old_content_and_leaves_no_temporary_file() {
        val f = file("data.csv")
        CsvStore.write(f, sample)
        CsvStore.write(f, sample.take(1))
        assertEquals(1, CsvStore.read(f).records.size)
        assertFalse(File(tmp.root, "data.csv.tmp").exists())

        JsonStore.write(file("data.json"), sample)
        assertFalse(File(tmp.root, "data.json.tmp").exists())
    }

    @Test
    fun writing_an_empty_list_produces_a_valid_empty_file() {
        CsvStore.write(file("e.csv"), emptyList())
        JsonStore.write(file("e.json"), emptyList())
        assertTrue(CsvStore.read(file("e.csv")).records.isEmpty())
        assertTrue(JsonStore.read(file("e.json")).records.isEmpty())
        assertNull(JsonStore.read(file("e.json")).error)
    }

    @Test
    fun numbers_are_written_with_a_dot_in_any_system_locale() {
        val old = Locale.getDefault()
        try {
            Locale.setDefault(Locale("uk", "UA"))
            val f = file("locale.csv")
            CsvStore.write(f, sample)
            assertTrue(f.readText().contains("12.34"))
            assertFalse(f.readText().contains("12,34"))
            assertEquals(sample, CsvStore.read(f).records)
        } finally {
            Locale.setDefault(old)
        }
    }

    @Test(timeout = 10_000)
    fun ten_thousand_records_round_trip_in_both_formats() {
        val big = (0 until 10_000).map {
            EnergyRecord("2026-03-%02d".format(it % 28 + 1), "Корпус А", SystemType.entries[it % 4], (it % 500 + 1) / 4f, (it % 40) / 2f)
        }
        CsvStore.write(file("big.csv"), big)
        JsonStore.write(file("big.json"), big)
        assertEquals(big, CsvStore.read(file("big.csv")).records)
        assertEquals(big, JsonStore.read(file("big.json")).records)
    }
}
