package app.gatonet.tv.ui.player

import androidx.media3.common.PlaybackException
import app.gatonet.tv.core.player.FailureReason
import app.gatonet.tv.core.player.PlaybackEvent
import org.junit.Assert.assertEquals
import org.junit.Test

class Media3ErrorsTest {

    @Test
    fun classifiesMedia3ErrorCodes() {
        assertEquals(FailureReason.UNAVAILABLE, Media3Errors.classify(PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS))
        assertEquals(FailureReason.UNAVAILABLE, Media3Errors.classify(PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND))
        assertEquals(FailureReason.NETWORK, Media3Errors.classify(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED))
        assertEquals(FailureReason.NETWORK, Media3Errors.classify(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT))
        assertEquals(FailureReason.NETWORK, Media3Errors.classify(PlaybackException.ERROR_CODE_TIMEOUT))
        assertEquals(FailureReason.SOURCE, Media3Errors.classify(PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED))
        assertEquals(FailureReason.UNSUPPORTED, Media3Errors.classify(PlaybackException.ERROR_CODE_DECODER_INIT_FAILED))
        assertEquals(FailureReason.UNKNOWN, Media3Errors.classify(PlaybackException.ERROR_CODE_UNSPECIFIED))
    }

    @Test
    fun onlyFallingBehindTheLiveWindowRetriesImmediately() {
        assertEquals(
            PlaybackEvent.Error(FailureReason.NETWORK, immediateRetry = true),
            Media3Errors.toEvent(PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW),
        )
        assertEquals(
            PlaybackEvent.Error(FailureReason.NETWORK, immediateRetry = false),
            Media3Errors.toEvent(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED),
        )
    }
}
