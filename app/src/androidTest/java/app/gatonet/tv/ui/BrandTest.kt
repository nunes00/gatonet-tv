package app.gatonet.tv.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.gatonet.tv.BuildConfig
import app.gatonet.tv.ui.components.BrandLockup
import app.gatonet.tv.ui.components.BrandMessage
import app.gatonet.tv.ui.components.BrandSignature
import app.gatonet.tv.ui.components.LocalAppVersion
import app.gatonet.tv.ui.shared.resources.Res
import app.gatonet.tv.ui.shared.resources.app_name
import app.gatonet.tv.ui.shared.resources.brand_signature
import app.gatonet.tv.ui.shared.resources.search_empty
import app.gatonet.tv.ui.shared.resources.search_empty_detail
import app.gatonet.tv.ui.shared.theme.GatoNetTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BrandTest {

    @get:Rule val rule = createComposeRule()

    @Test
    fun signatureShowsAppNameAndInstalledVersion() {
        // The version comes from the host, as MainActivity provides it.
        rule.setContent {
            GatoNetTheme {
                CompositionLocalProvider(LocalAppVersion provides BuildConfig.VERSION_NAME) { BrandSignature() }
            }
        }
        rule.onNodeWithText(str(Res.string.brand_signature, str(Res.string.app_name), BuildConfig.VERSION_NAME))
            .assertIsDisplayed()
    }

    @Test
    fun messageShowsTitleAndDetail() {
        rule.setContent {
            GatoNetTheme { BrandMessage(title = str(Res.string.search_empty), detail = str(Res.string.search_empty_detail)) }
        }
        rule.onNodeWithText(str(Res.string.search_empty)).assertIsDisplayed()
        rule.onNodeWithText(str(Res.string.search_empty_detail)).assertIsDisplayed()
    }

    @Test
    fun lockupWordmarkIsReadAsTheAppName() {
        rule.setContent { GatoNetTheme { BrandLockup(64.dp) } }
        rule.onNodeWithContentDescription(str(Res.string.app_name)).assertIsDisplayed()
    }
}
