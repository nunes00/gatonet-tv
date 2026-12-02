package app.gatonet.tv.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.gatonet.tv.R
import app.gatonet.tv.core.epg.GuideNotice
import app.gatonet.tv.ui.guide.GuideNoticeBar
import app.gatonet.tv.ui.theme.GatoNetTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GuideNoticeBarTest {

    @get:Rule val rule = createComposeRule()

    private var notice by mutableStateOf<GuideNotice>(GuideNotice.Loading)

    @Test
    fun eachNoticeShowsItsMessage() {
        rule.setContent { GatoNetTheme { GuideNoticeBar(notice) } }
        rule.onNodeWithText(str(R.string.guide_epg_loading)).assertIsDisplayed()

        notice = GuideNotice.Failed("HTTP 404")
        rule.onNodeWithText(str(R.string.epg_failed, "HTTP 404")).assertIsDisplayed()

        notice = GuideNotice.Failed(null) // no technical reason → generic one
        rule.onNodeWithText(str(R.string.epg_failed, str(R.string.error_unknown))).assertIsDisplayed()

        notice = GuideNotice.EmptyGuide
        rule.onNodeWithText(str(R.string.epg_failed_empty)).assertIsDisplayed()

        notice = GuideNotice.NoMatch
        rule.onNodeWithText(str(R.string.epg_no_match)).assertIsDisplayed()
    }
}
