package ua.kpi.pw06.task25

import android.content.Context
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import ua.kpi.pw06.task22.Task22Activity
import java.io.File

@RunWith(AndroidJUnit4::class)
class Task22UiTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private lateinit var scenario: ActivityScenario<Task22Activity>

    private fun cleanFiles() {
        val dir = ApplicationProvider.getApplicationContext<Context>().filesDir
        File(dir, "energy_records.csv").delete()
        File(dir, "energy_records.json").delete()
    }

    @Before
    fun launch() {
        cleanFiles()
        scenario = ActivityScenario.launch(Task22Activity::class.java)
    }

    @After
    fun close() {
        scenario.close()
        cleanFiles()
    }

    private fun waitForText(text: String) = compose.waitUntil(5_000) {
        compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    }

    private fun click(text: String) {
        compose.onNodeWithText(text).performScrollTo().performClick()
    }

    @Test
    fun empty_storage_shows_zero_records() {
        waitForText("Відібрано 0 із 0 записів")
        compose.onNodeWithText("Немає даних за обраними умовами").assertExists()
    }

    @Test
    fun demo_button_loads_360_records() {
        click("Демо-дані")
        waitForText("Відібрано 360 із 360 записів")
        compose.onNodeWithText("Завантажено демо-дані").assertExists()
    }

    @Test
    fun building_chip_filters_the_list() {
        click("Демо-дані")
        waitForText("Відібрано 360 із 360 записів")
        compose.onAllNodesWithText("Корпус Б")[0].performScrollTo().performClick()
        waitForText("Відібрано 120 із 360 записів")
    }

    @Test
    fun system_chip_hides_one_system() {
        click("Демо-дані")
        waitForText("Відібрано 360 із 360 записів")
        compose.onAllNodesWithText("Клімат")[0].performScrollTo().performClick()
        waitForText("Відібрано 270 із 360 записів")
    }

    @Test
    fun clear_button_empties_the_list() {
        click("Демо-дані")
        waitForText("Відібрано 360 із 360 записів")
        click("Очистити")
        waitForText("Відібрано 0 із 0 записів")
        compose.onNodeWithText("Файл очищено").assertExists()
    }

    @Test
    fun sort_direction_button_changes_its_label() {
        click("▼ за спаданням")
        compose.onNodeWithText("▲ за зростанням").assertExists()
        click("▲ за зростанням")
        compose.onNodeWithText("▼ за спаданням").assertExists()
    }

    @Test
    fun convert_button_reports_the_json_file() {
        click("Демо-дані")
        waitForText("Відібрано 360 із 360 записів")
        click("У JSON")
        waitForText("energy_records.json")
        compose.onNodeWithText("У CSV").assertExists()
    }

    @Test
    fun adding_a_record_with_an_empty_form_shows_a_validation_error() {
        click("Додати запис")
        waitForText("Дата має бути у форматі")
        compose.onNodeWithText("Відібрано 0 із 0 записів").assertExists()
    }
}
