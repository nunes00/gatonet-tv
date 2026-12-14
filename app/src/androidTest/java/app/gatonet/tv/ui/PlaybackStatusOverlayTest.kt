package app.gatonet.tv.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.gatonet.tv.core.player.FailureReason
import app.gatonet.tv.core.player.PlaybackStatus
import app.gatonet.tv.ui.player.PLAYBACK_SPINNER_TAG
import app.gatonet.tv.ui.player.PlaybackStatusOverlay
import app.gatonet.tv.ui.shared.resources.Res
import app.gatonet.tv.ui.shared.resources.playback_failed_network
import app.gatonet.tv.ui.shared.resources.playback_failed_title
import app.gatonet.tv.ui.shared.resources.playback_failed_unavailable
import app.gatonet.tv.ui.shared.resources.playback_failed_unsupported
import app.gatonet.tv.ui.shared.resources.playback_loading
import app.gatonet.tv.ui.shared.resources.playback_retry_hint
import app.gatonet.tv.ui.shared.resources.playback_retrying
import app.gatonet.tv.ui.shared.theme.GatoNetTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlaybackStatusOverlayTest {

    @get:Rule val rule = createComposeRule()

    private var status by mutableStateOf<PlaybackStatus>(PlaybackStatus.Idle)

    private fun setOverlay(hint: Boolean = true) =
        rule.setContent { GatoNetTheme { PlaybackStatusOverlay(status = status, showRetryHint = hint) } }

    @Test
    fun walksThroughLoadingRetryingPlayingAndFailed() {
        setOverlay()
        rule.onNodeWithContentDescription(str(Res.string.playback_loading)).assertDoesNotExist()

        // Loading is the spinning cat: no text on screen, "Loading…" only for screen readers.
        status = PlaybackStatus.Loading
        rule.onNodeWithContentDescription(str(Res.string.playback_loading)).assertIsDisplayed()
        rule.onNodeWithText(str(Res.string.playback_loading)).assertDoesNotExist()

        status = PlaybackStatus.Buffering
        rule.onNodeWithContentDescription(str(Res.string.playback_loading)).assertIsDisplayed()

        // Reconnecting: the same spinning cat, with the counter under it.
        status = PlaybackStatus.Retrying(attempt = 2, maxAttempts = 3, delayMs = 2_000)
        rule.onNodeWithText(str(Res.string.playback_retrying, 2, 3)).assertIsDisplayed()
        rule.onNodeWithTag(PLAYBACK_SPINNER_TAG).assertIsDisplayed()

        status = PlaybackStatus.Reconnecting(attempt = 2, maxAttempts = 3) // still shown while loading
        rule.onNodeWithText(str(Res.string.playback_retrying, 2, 3)).assertIsDisplayed()
        rule.onNodeWithTag(PLAYBACK_SPINNER_TAG).assertIsDisplayed()

        status = PlaybackStatus.Playing
        rule.onNodeWithText(str(Res.string.playback_retrying, 2, 3)).assertDoesNotExist()
        rule.onNodeWithContentDescription(str(Res.string.playback_loading)).assertDoesNotExist() // spinner gone

        status = PlaybackStatus.Failed(FailureReason.NETWORK)
        rule.onNodeWithText(str(Res.string.playback_failed_title)).assertIsDisplayed()
        rule.onNodeWithTag(PLAYBACK_SPINNER_TAG).assertDoesNotExist() // nothing is loading any more
        rule.onNodeWithText(str(Res.string.playback_failed_network)).assertIsDisplayed()
        rule.onNodeWithText(str(Res.string.playback_retry_hint)).assertIsDisplayed()
    }

    @Test
    fun unsupportedFormatDoesNotOfferRetry() {
        status = PlaybackStatus.Failed(FailureReason.UNSUPPORTED)
        setOverlay()
        rule.onNodeWithText(str(Res.string.playback_failed_unsupported)).assertIsDisplayed()
        rule.onNodeWithText(str(Res.string.playback_retry_hint)).assertDoesNotExist()
    }

    @Test
    fun unavailableChannelExplainsTheServerRefusedIt() {
        status = PlaybackStatus.Failed(FailureReason.UNAVAILABLE)
        setOverlay()
        rule.onNodeWithText(str(Res.string.playback_failed_unavailable)).assertIsDisplayed()
        rule.onNodeWithText(str(Res.string.playback_retry_hint)).assertIsDisplayed()
    }
}
