package app.gatonet.tv.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.runComposeUiTest
import app.gatonet.tv.ui.components.TvTextField
import app.gatonet.tv.ui.shared.theme.GatoNetTheme
import kotlin.test.Test

// The guide's search field takes focus without editing on the TV (no keyboard popping up);
// with a mouse, a click anywhere on it, the text included, must start editing.
@OptIn(ExperimentalTestApi::class)
class SearchFieldMouseTest {
    @Test
    fun clickOnTheTextFocusesTheField() = runComposeUiTest {
        setContent {
            GatoNetTheme {
                var value by remember { mutableStateOf("globo") }
                TvTextField(
                    value = value,
                    onValueChange = { value = it },
                    placeholder = "Search",
                    keyboardOnFocus = false,
                    modifier = Modifier.testTag("search"),
                )
            }
        }
        // The middle of the row is on the text field itself (the case that used to be dropped).
        onNode(hasSetTextAction()).performMouseInput { click(center) }
        waitForIdle()
        onNode(hasSetTextAction()).assertIsFocused()
    }

    @Test
    fun clickOnTheFrameFocusesTheField() = runComposeUiTest {
        setContent {
            GatoNetTheme {
                TvTextField(value = "", onValueChange = {}, placeholder = "Search", keyboardOnFocus = false, modifier = Modifier.testTag("search"))
            }
        }
        onNodeWithTag("search").performMouseInput { click(centerLeft.copy(x = 4f)) } // the padding, left of the text
        waitForIdle()
        onNode(hasSetTextAction()).assertIsFocused()
    }
}
