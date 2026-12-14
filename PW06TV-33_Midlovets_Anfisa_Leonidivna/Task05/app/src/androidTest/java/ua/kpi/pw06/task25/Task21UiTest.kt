package ua.kpi.pw06.task25

import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import ua.kpi.pw06.task21.Task21Activity

@RunWith(AndroidJUnit4::class)
class Task21UiTest {

    @get:Rule
    val compose = createAndroidComposeRule<Task21Activity>()

    @Test
    fun dashboard_shows_title_and_the_live_switch_is_off() {
        compose.onNodeWithText("Енергоаудит будівель: динамічний дашборд").assertExists()
        compose.onNode(isToggleable()).assertIsOff()
    }

    @Test
    fun live_switch_can_be_turned_on_and_reset_turns_it_off() {
        compose.onNode(isToggleable()).performClick().assertIsOn()
        compose.onNodeWithText("Скинути").performScrollTo().performClick()
        compose.onNode(isToggleable()).assertIsOff()
    }

    @Test
    fun help_text_and_scale_label_are_present() {
        compose.onNodeWithText("Торкніться смуги", substring = true).performScrollTo().assertExists()
        compose.onNodeWithText("Масштаб відображення", substring = true).performScrollTo().assertExists()
    }
}
