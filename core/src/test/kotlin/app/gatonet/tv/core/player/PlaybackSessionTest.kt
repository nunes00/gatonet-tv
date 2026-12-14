package app.gatonet.tv.core.player

import app.gatonet.tv.core.model.ParsedChannel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** The session's timers (backoff, stall watchdog) on virtual time, against a scripted engine. */
@OptIn(ExperimentalCoroutinesApi::class)
class PlaybackSessionTest {

    private class FakeEngine : PlaybackEngine {
        override var onEvent: (PlaybackEvent) -> Unit = {}
        val loads = mutableListOf<String>()
        var stops = 0
        override fun load(channel: ParsedChannel) { loads += channel.name }
        override fun stop() { stops++ }
        override fun release() = Unit
        fun emit(event: PlaybackEvent) = onEvent(event)
    }

    private val globo = ParsedChannel(name = "GloboNews", streamUrl = "https://example.com/globonews.m3u8")
    private val agro = ParsedChannel(name = "AgroCanal", streamUrl = "http://example.com/agro.m3u8")
    private val policy = RetryPolicy(maxAttempts = 3, baseDelayMs = 1_000, stallTimeoutMs = 15_000)

    private fun TestScope.session(engine: FakeEngine) = PlaybackSession(engine, backgroundScope, PlaybackReducer(policy))

    /** Runs the timers due within [ms] of virtual time, including one due exactly at the end. */
    private fun TestScope.after(ms: Long) { advanceTimeBy(ms); runCurrent() }

    @Test
    fun playingTheSameChannelAgainKeepsTheStream() = runTest {
        val engine = FakeEngine()
        val s = session(engine)
        s.play(globo)
        engine.emit(PlaybackEvent.Ready)
        s.play(globo)
        assertEquals(listOf("GloboNews"), engine.loads)
        assertEquals(PlaybackStatus.Playing, s.status.value)
    }

    @Test
    fun networkErrorReloadsAfterTheBackoff() = runTest {
        val engine = FakeEngine()
        val s = session(engine)
        s.play(globo)
        engine.emit(PlaybackEvent.Error(FailureReason.NETWORK))
        assertEquals(PlaybackStatus.Retrying(1, 3, 1_000), s.status.value)
        after(999)
        assertEquals(1, engine.loads.size)
        after(1)
        assertEquals(listOf("GloboNews", "GloboNews"), engine.loads)
        assertEquals(PlaybackStatus.Reconnecting(1, 3), s.status.value)
    }

    @Test
    fun stallDropsThePipelineAndReconnectsAtOnce() = runTest {
        val engine = FakeEngine()
        val s = session(engine)
        s.play(globo)
        engine.emit(PlaybackEvent.Buffering) // still Loading: must not re-arm the watchdog
        after(14_999)
        assertEquals(0, engine.stops)
        after(1)
        assertEquals(1, engine.stops)
        assertEquals(listOf("GloboNews", "GloboNews"), engine.loads)
        assertEquals(PlaybackStatus.Reconnecting(1, 3), s.status.value)
    }

    @Test
    fun playingDisarmsTheWatchdog() = runTest {
        val engine = FakeEngine()
        val s = session(engine)
        s.play(globo)
        engine.emit(PlaybackEvent.Ready)
        after(60_000)
        assertEquals(0, engine.stops)
        assertEquals(PlaybackStatus.Playing, s.status.value)
    }

    @Test
    fun stopCancelsPendingRetries() = runTest {
        val engine = FakeEngine()
        val s = session(engine)
        s.play(globo)
        engine.emit(PlaybackEvent.Error(FailureReason.NETWORK))
        s.stop()
        after(60_000)
        assertEquals(listOf("GloboNews"), engine.loads)
        assertEquals(PlaybackStatus.Idle, s.status.value)
    }

    @Test
    fun aRetryNeverReloadsAChannelTheUserLeft() = runTest {
        val engine = FakeEngine()
        val s = session(engine)
        s.play(agro)
        engine.emit(PlaybackEvent.Error(FailureReason.NETWORK))
        s.play(globo)
        after(5_000)
        assertEquals(listOf("AgroCanal", "GloboNews"), engine.loads)
    }

    @Test
    fun manualRetryAfterFailureReloads() = runTest {
        val engine = FakeEngine()
        val s = session(engine)
        s.play(globo)
        engine.emit(PlaybackEvent.Error(FailureReason.UNAVAILABLE))
        assertEquals(PlaybackStatus.Failed(FailureReason.UNAVAILABLE), s.status.value)
        s.retry()
        assertEquals(listOf("GloboNews", "GloboNews"), engine.loads)
        assertEquals(PlaybackStatus.Loading, s.status.value)
    }
}
