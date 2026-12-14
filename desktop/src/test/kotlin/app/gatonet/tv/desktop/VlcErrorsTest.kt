package app.gatonet.tv.desktop

import app.gatonet.tv.core.player.FailureReason
import app.gatonet.tv.desktop.player.VlcErrors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// Log lines as libVLC 3.0.24 writes them (captured from the VLC CLI).
class VlcErrorsTest {
    @Test
    fun httpClientErrorMeansUnavailable() {
        assertEquals(FailureReason.UNAVAILABLE, VlcErrors.classify("HTTP 404 error"))
        assertEquals(FailureReason.UNAVAILABLE, VlcErrors.classify("HTTP 403 error"))
    }

    @Test
    fun httpServerErrorIsRetryable() {
        assertEquals(FailureReason.NETWORK, VlcErrors.classify("HTTP 503 error"))
    }

    // Seen on the M1 (2026-12-14): an HLS channel logged this, then played fine when tuned again.
    @Test
    fun unreadableSegmentsAreRetryable() {
        assertEquals(FailureReason.SOURCE, VlcErrors.classify("Failed to create demuxer 0x0 Unknown"))
        assertEquals(FailureReason.SOURCE, VlcErrors.classify("no suitable demux module for `file/://x'"))
    }

    @Test
    fun missingDecoderIsUnsupported() {
        assertEquals(FailureReason.UNSUPPORTED, VlcErrors.classify("could not identify codec"))
        assertEquals(FailureReason.UNSUPPORTED, VlcErrors.classify("no suitable decoder module for fourcc `hevc'"))
    }

    @Test
    fun genericLinesSayNothing() {
        assertNull(VlcErrors.classify("Your input can't be opened"))
        assertNull(VlcErrors.classify("VLC is unable to open the MRL. Check the log for details."))
    }
}
