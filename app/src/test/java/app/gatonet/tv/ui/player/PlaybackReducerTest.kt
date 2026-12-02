package app.gatonet.tv.ui.player

import androidx.media3.common.PlaybackException
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackReducerTest {

    private val policy = RetryPolicy(maxAttempts = 3, baseDelayMs = 1_000)
    private val reducer = PlaybackReducer(policy)

    private fun run(vararg events: PlaybackEvent, from: PlaybackState = PlaybackState()): PlaybackState =
        events.fold(from) { s, e -> reducer.reduce(s, e) }

    private val ioError = PlaybackEvent.Error(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED)
    private val codecError = PlaybackEvent.Error(PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED)

    @Test
    fun validStreamGoesLoadingThenPlaying() {
        assertEquals(PlaybackStatus.Loading, run(PlaybackEvent.Play).status)
        assertEquals(PlaybackStatus.Loading, run(PlaybackEvent.Play, PlaybackEvent.Buffering).status)
        assertEquals(PlaybackState(PlaybackStatus.Playing), run(PlaybackEvent.Play, PlaybackEvent.Buffering, PlaybackEvent.Ready))
    }

    @Test
    fun rebufferingWhilePlayingShowsBufferingThenRecovers() {
        val playing = run(PlaybackEvent.Play, PlaybackEvent.Ready)
        assertEquals(PlaybackStatus.Buffering, run(PlaybackEvent.Buffering, from = playing).status)
        assertEquals(PlaybackStatus.Playing, run(PlaybackEvent.Buffering, PlaybackEvent.Ready, from = playing).status)
    }

    @Test
    fun networkFailureRetriesWithExponentialBackoff() {
        val first = run(PlaybackEvent.Play, ioError)
        assertEquals(PlaybackStatus.Retrying(1, 3, 1_000), first.status)
        val second = run(PlaybackEvent.Retry, ioError, from = first)
        assertEquals(PlaybackStatus.Retrying(2, 3, 2_000), second.status)
        val third = run(PlaybackEvent.Retry, ioError, from = second)
        assertEquals(PlaybackStatus.Retrying(3, 3, 4_000), third.status)
    }

    @Test
    fun givesUpAfterMaxAttempts() {
        var s = run(PlaybackEvent.Play)
        repeat(3) { s = run(ioError, PlaybackEvent.Retry, from = s) }
        assertEquals(PlaybackStatus.Failed(FailureReason.NETWORK), run(ioError, from = s).status)
    }

    @Test
    fun retryTimerKeepsShowingTheReconnectAttempt() {
        val retrying = run(PlaybackEvent.Play, ioError)
        assertEquals(PlaybackStatus.Reconnecting(1, 3), run(PlaybackEvent.Retry, from = retrying).status)
        // Buffering during the attempt must not hide that we are reconnecting.
        assertEquals(PlaybackStatus.Reconnecting(1, 3), run(PlaybackEvent.Retry, PlaybackEvent.Buffering, from = retrying).status)
        assertEquals(1, run(PlaybackEvent.Retry, from = retrying).attempts)
    }

    @Test
    fun unsupportedFormatFailsImmediatelyWithoutRetry() {
        assertEquals(PlaybackStatus.Failed(FailureReason.UNSUPPORTED), run(PlaybackEvent.Play, codecError).status)
    }

    @Test
    fun manualRetryAfterFailureStartsOverWithFullBudget() {
        val failed = run(PlaybackEvent.Play, codecError)
        assertEquals(PlaybackState(PlaybackStatus.Loading, attempts = 0), run(PlaybackEvent.Retry, from = failed))
    }

    @Test
    fun successfulPlaybackResetsRetryBudget() {
        val recovered = run(PlaybackEvent.Play, ioError, PlaybackEvent.Retry, ioError, PlaybackEvent.Retry, PlaybackEvent.Ready)
        assertEquals(PlaybackState(PlaybackStatus.Playing, attempts = 0), recovered)
        assertEquals(PlaybackStatus.Retrying(1, 3, 1_000), run(ioError, from = recovered).status)
    }

    @Test
    fun behindLiveWindowReconnectsWithoutDelay() {
        val s = run(PlaybackEvent.Play, PlaybackEvent.Ready, PlaybackEvent.Error(PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW))
        assertEquals(PlaybackStatus.Retrying(1, 3, 0), s.status)
    }

    @Test
    fun liveStreamEndingIsTreatedAsDroppedConnection() {
        assertEquals(PlaybackStatus.Retrying(1, 3, 1_000), run(PlaybackEvent.Play, PlaybackEvent.Ready, PlaybackEvent.Ended).status)
    }

    @Test
    fun switchingChannelResetsEverything() {
        val failed = run(PlaybackEvent.Play, codecError)
        assertEquals(PlaybackState(PlaybackStatus.Loading), run(PlaybackEvent.Play, from = failed))
        val retrying = run(PlaybackEvent.Play, ioError, PlaybackEvent.Retry, ioError)
        assertEquals(PlaybackState(PlaybackStatus.Loading), run(PlaybackEvent.Play, from = retrying))
    }

    @Test
    fun stopReturnsToIdleAndIgnoresLateCallbacks() {
        val stopped = run(PlaybackEvent.Play, PlaybackEvent.Ready, PlaybackEvent.Stop)
        assertEquals(PlaybackState(), stopped)
        assertEquals(PlaybackState(), run(PlaybackEvent.Ready, ioError, PlaybackEvent.Buffering, PlaybackEvent.Retry, from = stopped))
    }

    @Test
    fun failedStateIgnoresFurtherErrorsAndStaleReady() {
        val failed = run(PlaybackEvent.Play, codecError)
        assertEquals(failed, run(ioError, PlaybackEvent.Ended, PlaybackEvent.Ready, PlaybackEvent.Buffering, from = failed))
    }

    @Test
    fun classifiesMedia3ErrorCodes() {
        assertEquals(FailureReason.UNAVAILABLE, PlaybackReducer.classify(PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS))
        assertEquals(FailureReason.NETWORK, PlaybackReducer.classify(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED))
        assertEquals(FailureReason.NETWORK, PlaybackReducer.classify(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT))
        assertEquals(FailureReason.NETWORK, PlaybackReducer.classify(PlaybackException.ERROR_CODE_TIMEOUT))
        assertEquals(FailureReason.SOURCE, PlaybackReducer.classify(PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED))
        assertEquals(FailureReason.UNSUPPORTED, PlaybackReducer.classify(PlaybackException.ERROR_CODE_DECODER_INIT_FAILED))
        assertEquals(FailureReason.UNKNOWN, PlaybackReducer.classify(PlaybackException.ERROR_CODE_UNSPECIFIED))
    }

    @Test
    fun retryPolicyDelays() {
        assertEquals(listOf(1_000L, 2_000L, 4_000L), (1..3).map { policy.delayFor(it) })
    }

    @Test
    fun reconnectingIgnoresStrayRetryAndRecoversOnReady() {
        val reconnecting = run(PlaybackEvent.Play, ioError, PlaybackEvent.Retry)
        assertEquals(reconnecting, run(PlaybackEvent.Retry, from = reconnecting))
        assertEquals(PlaybackState(PlaybackStatus.Playing), run(PlaybackEvent.Ready, from = reconnecting))
    }

    @Test
    fun serverRefusingTheStreamFailsAtOnceWithItsOwnReason() {
        val http404 = PlaybackEvent.Error(PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS)
        assertEquals(PlaybackStatus.Failed(FailureReason.UNAVAILABLE), run(PlaybackEvent.Play, http404).status)
        // The user can still ask again (the server may come back).
        assertEquals(PlaybackStatus.Loading, run(PlaybackEvent.Play, http404, PlaybackEvent.Retry).status)
    }

    @Test
    fun screenStaysOnOnlyWhileVideoIsActive() {
        assertEquals(false, PlaybackStatus.Idle.keepsScreenOn)
        assertEquals(false, PlaybackStatus.Failed(FailureReason.NETWORK).keepsScreenOn)
        listOf(
            PlaybackStatus.Loading,
            PlaybackStatus.Buffering,
            PlaybackStatus.Playing,
            PlaybackStatus.Retrying(1, 3, 1_000),
            PlaybackStatus.Reconnecting(1, 3),
        ).forEach { assertEquals(it.toString(), true, it.keepsScreenOn) }
    }

    @Test
    fun stalledBufferingReconnectsAtOnce() {
        val stalled = run(PlaybackEvent.Play, PlaybackEvent.Ready, PlaybackEvent.Buffering, PlaybackEvent.Stalled)
        assertEquals(PlaybackStatus.Retrying(1, 3, 0), stalled.status)
        assertEquals(PlaybackStatus.Reconnecting(1, 3), run(PlaybackEvent.Retry, from = stalled).status)
        assertEquals(PlaybackState(PlaybackStatus.Playing), run(PlaybackEvent.Retry, PlaybackEvent.Ready, from = stalled))
    }

    @Test
    fun stallsCountTowardsTheRetryBudget() {
        var s = run(PlaybackEvent.Play)
        repeat(3) { s = run(PlaybackEvent.Stalled, PlaybackEvent.Retry, from = s) }
        assertEquals(PlaybackStatus.Failed(FailureReason.NETWORK), run(PlaybackEvent.Stalled, from = s).status)
    }

    @Test
    fun staleStallIsIgnored() {
        val playing = run(PlaybackEvent.Play, PlaybackEvent.Ready)
        assertEquals(playing, run(PlaybackEvent.Stalled, from = playing))
        assertEquals(PlaybackState(), run(PlaybackEvent.Stalled))
        val failed = run(PlaybackEvent.Play, codecError)
        assertEquals(failed, run(PlaybackEvent.Stalled, from = failed))
    }
}
