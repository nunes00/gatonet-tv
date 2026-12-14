package app.gatonet.tv.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.gatonet.tv.ui.components.ExitDialog
import app.gatonet.tv.ui.shared.resources.Res
import app.gatonet.tv.ui.shared.resources.exit_cancel
import app.gatonet.tv.ui.shared.resources.exit_confirm
import app.gatonet.tv.ui.shared.resources.exit_title
import app.gatonet.tv.ui.shared.theme.GatoNetTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExitDialogTest {

    @get:Rule val rule = createComposeRule()

    private var confirmed = 0
    private var dismissed = 0

    private fun show() = rule.setContent {
        GatoNetTheme { ExitDialog(onConfirm = { confirmed++ }, onDismiss = { dismissed++ }) }
    }

    @Test
    fun cancelHasInitialFocusSoAStrayOkNeverExits() {
        InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
        show()
        rule.onNodeWithText(str(Res.string.exit_title)).assertIsDisplayed()
        rule.onNodeWithText(str(Res.string.exit_cancel)).assertIsFocused()
    }

    @Test
    fun buttonsReportTheChoice() {
        show()
        rule.onNodeWithText(str(Res.string.exit_cancel)).performClick()
        assertEquals(1, dismissed)
        rule.onNodeWithText(str(Res.string.exit_confirm)).performClick()
        assertEquals(1, confirmed)
    }
}
