package app.gatonet.tv.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.gatonet.tv.core.model.ParsedChannel
import app.gatonet.tv.core.player.PlaybackStatus
import kotlinx.coroutines.flow.StateFlow

/**
 * The player the shared screens drive: one per app, shared by the floating preview and fullscreen.
 * Android implements it with ExoPlayer (`PlayerController` in the app); the desktop with libVLC.
 * Main thread only.
 */
interface VideoPlayer {
    val status: StateFlow<PlaybackStatus>

    /** Tunes to [channel]; a no-op when it is already playing or loading (see `keepsCurrentStream`). */
    fun play(channel: ParsedChannel)

    /** Manual retry ("Try again"): restarts the current channel with a fresh retry budget. */
    fun retry()

    fun stop()

    /** Draws the video; the stream keeps playing when it moves from one surface to another. */
    @Composable
    fun Surface(modifier: Modifier)
}
