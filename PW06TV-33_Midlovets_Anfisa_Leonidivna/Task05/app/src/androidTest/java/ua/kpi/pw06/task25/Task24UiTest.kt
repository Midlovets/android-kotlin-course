package ua.kpi.pw06.task25

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4
import ua.kpi.pw06.task24.Task24Activity

@RunWith(AndroidJUnit4::class)
class Task24UiTest {

    @get:Rule
    val compose = createAndroidComposeRule<Task24Activity>()

    @After
    fun deleteGeneratedReports() {
        java.io.File(compose.activity.filesDir, "reports").listFiles()?.forEach { it.delete() }
    }

    private fun click(text: String) {
        compose.onNodeWithText(text).performScrollTo().performClick()
    }

    private fun waitForText(text: String, timeoutMs: Long = 5_000) = compose.waitUntil(timeoutMs) {
        compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    }

    @Test
    fun form_starts_with_no_rows() {
        compose.onNodeWithText("Дані для звіту: записів 0").assertExists()
    }

    @Test
    fun demo_data_adds_56_rows() {
        click("Демо-дані")
        waitForText("Дані для звіту: записів 56")
    }

    @Test
    fun clear_button_removes_the_rows() {
        click("Демо-дані")
        waitForText("записів 56")
        click("Очистити")
        waitForText("записів 0")
    }

    @Test
    fun generating_without_data_shows_a_hint_instead_of_a_pdf() {
        click("Сформувати PDF")
        waitForText("Додайте записи або завантажте демо-дані")
    }

    @Test
    fun an_invalid_row_shows_a_validation_error() {
        click("Додати запис")
        waitForText("Дата має бути у форматі")
        compose.onNodeWithText("Дані для звіту: записів 0").assertExists()
    }

    @Test
    fun generating_with_demo_data_produces_a_report_message() {
        click("Демо-дані")
        waitForText("записів 56")
        click("Сформувати PDF")
        waitForText("Звіт сформовано", timeoutMs = 20_000)
    }
}
