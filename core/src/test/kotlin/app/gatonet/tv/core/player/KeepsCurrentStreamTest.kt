package app.gatonet.tv.core.player

import app.gatonet.tv.core.model.ParsedChannel
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeepsCurrentStreamTest {

    private val globo = ParsedChannel(name = "GloboNews", streamUrl = "https://example.com/globonews.m3u8")
    private val agro = ParsedChannel(name = "AgroCanal", streamUrl = "http://example.com/agro.m3u8")

    private val active = listOf(
        PlaybackStatus.Loading,
        PlaybackStatus.Buffering,
        PlaybackStatus.Playing,
        PlaybackStatus.Reconnecting(1, 3),
        PlaybackStatus.Retrying(1, 3, 1_000),
    )

    @Test
    fun sameChannelWhilePlayingOrLoadingKeepsTheStream() {
        active.forEach { assertTrue("$it", keepsCurrentStream(globo, globo, it)) }
    }

    @Test
    fun anEqualCopyOfTheChannelCountsAsTheSame() {
        // After a playlist refresh the list holds new (equal) instances of the same channel.
        assertTrue(keepsCurrentStream(globo, globo.copy(), PlaybackStatus.Playing))
    }

    @Test
    fun anotherChannelRestarts() {
        active.forEach { assertFalse("$it", keepsCurrentStream(globo, agro, it)) }
        // Same URL but different headers: the request properties must be reapplied.
        assertFalse(keepsCurrentStream(globo, globo.copy(headers = mapOf("Referer" to "x")), PlaybackStatus.Playing))
    }

    @Test
    fun stoppedOrFailedPlayerRestarts() {
        assertFalse(keepsCurrentStream(globo, globo, PlaybackStatus.Idle))
        FailureReason.entries.forEach {
            assertFalse("$it", keepsCurrentStream(globo, globo, PlaybackStatus.Failed(it)))
        }
    }

    @Test
    fun nothingPlayingYetRestarts() {
        assertFalse(keepsCurrentStream(null, globo, PlaybackStatus.Idle))
        assertFalse(keepsCurrentStream(null, globo, PlaybackStatus.Loading))
    }
}
