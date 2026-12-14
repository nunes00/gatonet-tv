package app.gatonet.tv.desktop.player

import app.gatonet.tv.core.player.FailureReason

/**
 * libVLC's error event carries no reason, but its log says what went wrong. This groups those log
 * lines the way `Media3Errors` groups ExoPlayer's codes, so the desktop shows the same messages and
 * skips the same pointless retries as the TV. Pure: fed with the log line's text.
 */
object VlcErrors {
    private val httpStatus = Regex("""\bHTTP (\d{3})\b""")

    /**
     * No decoder for the codec: retrying will not help. (A demuxer that can't be created is not this:
     * HLS logs it when a segment comes back empty or cut, which a retry fixes; see [unreadable].)
     */
    private val unsupported = listOf(
        "could not identify codec",
        "cannot find a decoder",
        "no suitable decoder module",
    )

    /** The data that arrived could not be read: often a cut or empty segment, so worth retrying. */
    private val unreadable = listOf(
        "failed to create demuxer",
        "no suitable demux module",
    )

    /** The failure an error log line points to, or null when it says nothing useful. */
    fun classify(message: String): FailureReason? {
        val text = message.lowercase()
        httpStatus.find(message)?.let { match ->
            val code = match.groupValues[1].toInt()
            return if (code in 400..499) FailureReason.UNAVAILABLE else FailureReason.NETWORK
        }
        return when {
            unsupported.any { it in text } -> FailureReason.UNSUPPORTED
            unreadable.any { it in text } -> FailureReason.SOURCE
            else -> null
        }
    }
}
