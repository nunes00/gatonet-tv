package app.gatonet.tv.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.gatonet.tv.BuildConfig
import app.gatonet.tv.R
import app.gatonet.tv.ui.components.BrandLockup
import app.gatonet.tv.ui.components.BrandMessage
import app.gatonet.tv.ui.components.BrandSignature
import app.gatonet.tv.ui.theme.GatoNetTheme
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BrandTest {

    @get:Rule val rule = createComposeRule()

    @Test
    fun signatureShowsAppNameAndInstalledVersion() {
        rule.setContent { GatoNetTheme { BrandSignature() } }
        rule.onNodeWithText(str(R.string.brand_signature, str(R.string.app_name), BuildConfig.VERSION_NAME))
            .assertIsDisplayed()
    }

    @Test
    fun messageShowsTitleAndDetail() {
        rule.setContent {
            GatoNetTheme { BrandMessage(title = str(R.string.search_empty), detail = str(R.string.search_empty_detail)) }
        }
        rule.onNodeWithText(str(R.string.search_empty)).assertIsDisplayed()
        rule.onNodeWithText(str(R.string.search_empty_detail)).assertIsDisplayed()
    }

    @Test
    fun lockupWordmarkIsReadAsTheAppName() {
        rule.setContent { GatoNetTheme { BrandLockup(64.dp) } }
        rule.onNodeWithContentDescription(str(R.string.app_name)).assertIsDisplayed()
    }
}
