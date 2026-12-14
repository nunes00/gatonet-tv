package app.gatonet.tv.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.gatonet.tv.core.model.ParsedChannel
import app.gatonet.tv.ui.categories.CategoryPanel
import app.gatonet.tv.ui.shared.resources.Res
import app.gatonet.tv.ui.shared.resources.category_all
import app.gatonet.tv.ui.shared.theme.GatoNetTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CategoryPanelTest {

    @get:Rule val rule = createComposeRule()

    private val channels = listOf(
        ParsedChannel("Globo", "http://s/1", groupTitle = "Abertos"),
        ParsedChannel("SBT", "http://s/2", groupTitle = "Abertos;Variedades"),
        ParsedChannel("ESPN", "http://s/3", groupTitle = "Esportes"),
    )

    @Test
    fun showsCategoriesWithCountsAndFocusesAll() {
        // TV is driven by keys: in touch mode clickable rows are not focusable at all.
        InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
        rule.setContent { GatoNetTheme { CategoryPanel(channels, selected = null, onPick = {}) } }
        rule.onNodeWithText(str(Res.string.category_all)).assertIsDisplayed()
        rule.onNodeWithText("Abertos").assertIsDisplayed()
        rule.onNodeWithText("Esportes").assertIsDisplayed()
        rule.onNodeWithText("Variedades").assertIsDisplayed()
        rule.onNodeWithText("3").assertIsDisplayed() // "Todos" counts every channel
        // The first row ("Todos") receives focus so the remote can act immediately.
        rule.onNodeWithText(str(Res.string.category_all)).assertIsFocused()
    }

    @Test
    fun pickingACategoryReportsIt() {
        var picked: String? = "none"
        rule.setContent { GatoNetTheme { CategoryPanel(channels, selected = null, onPick = { picked = it }) } }
        rule.onNodeWithText("Esportes").performClick()
        assertEquals("Esportes", picked)
        rule.onNodeWithText(str(Res.string.category_all)).performClick()
        assertEquals(null, picked)
    }
}
