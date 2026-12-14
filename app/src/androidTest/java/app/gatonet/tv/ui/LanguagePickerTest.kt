package app.gatonet.tv.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.gatonet.tv.core.model.AppLanguage
import app.gatonet.tv.ui.settings.LanguagePicker
import app.gatonet.tv.ui.shared.resources.Res
import app.gatonet.tv.ui.shared.resources.language_english
import app.gatonet.tv.ui.shared.resources.language_label
import app.gatonet.tv.ui.shared.resources.language_portuguese
import app.gatonet.tv.ui.shared.resources.language_system
import app.gatonet.tv.ui.shared.theme.GatoNetTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LanguagePickerTest {

    @get:Rule val rule = createComposeRule()

    private val chosen = mutableListOf<AppLanguage>()
    private var current by mutableStateOf(AppLanguage.SYSTEM)

    private fun show() = rule.setContent {
        GatoNetTheme { Column { LanguagePicker(current) { chosen += it } } }
    }

    @Test
    fun theCurrentLanguageIsMarked() {
        show()
        rule.onNodeWithText(str(Res.string.language_label)).assertIsDisplayed()
        rule.onNodeWithText("✓ " + str(Res.string.language_system)).assertIsDisplayed()
        rule.onNodeWithText(str(Res.string.language_portuguese)).assertIsDisplayed()

        current = AppLanguage.PORTUGUESE
        rule.onNodeWithText("✓ " + str(Res.string.language_portuguese)).assertIsDisplayed()
        rule.onNodeWithText(str(Res.string.language_system)).assertIsDisplayed()
    }

    @Test
    fun eachButtonReportsItsLanguage() {
        show()
        rule.onNodeWithText(str(Res.string.language_portuguese)).performClick()
        rule.onNodeWithText(str(Res.string.language_english)).performClick()
        rule.onNodeWithText("✓ " + str(Res.string.language_system)).performClick()
        assertEquals(listOf(AppLanguage.PORTUGUESE, AppLanguage.ENGLISH, AppLanguage.SYSTEM), chosen)
    }
}
