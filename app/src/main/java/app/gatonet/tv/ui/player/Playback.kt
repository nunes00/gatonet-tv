package app.gatonet.tv.ui.player

import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.AudioAttributes
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.ui.PlayerView
import app.gatonet.tv.core.model.ParsedChannel
import app.gatonet.tv.core.player.FailureReason
import app.gatonet.tv.core.player.PlaybackEngine
import app.gatonet.tv.core.player.PlaybackEvent
import app.gatonet.tv.core.player.PlaybackSession
import app.gatonet.tv.core.player.PlaybackStatus
import app.gatonet.tv.core.player.keepsCurrentStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow

/** Groups Media3 error codes (see [PlaybackException]) by what the user can do about them. */
internal object Media3Errors {
    fun classify(errorCode: Int): FailureReason = when (errorCode) {
        PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW,
        PlaybackException.ERROR_CODE_TIMEOUT,
        -> FailureReason.NETWORK
        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
        PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
        PlaybackException.ERROR_CODE_IO_NO_PERMISSION,
        -> FailureReason.UNAVAILABLE
        in 2000..2999 -> FailureReason.NETWORK // ERROR_CODE_IO_*
        in 3000..3999 -> FailureReason.SOURCE // ERROR_CODE_PARSING_*
        in 4000..4999 -> FailureReason.UNSUPPORTED // ERROR_CODE_DECODER_* / DECODING_*
        else -> FailureReason.UNKNOWN
    }

    /** Fell behind a live window: rejoin the live edge at once instead of waiting for the backoff. */
    fun toEvent(errorCode: Int): PlaybackEvent.Error = PlaybackEvent.Error(
        reason = classify(errorCode),
        immediateRetry = errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW,
    )
}

/** [PlaybackEngine] on ExoPlayer: maps its callbacks to [PlaybackEvent]s. Main thread only. */
@OptIn(UnstableApi::class)
internal class ExoPlaybackEngine(
    val player: ExoPlayer,
    private val httpFactory: DefaultHttpDataSource.Factory,
) : PlaybackEngine {
    override var onEvent: (PlaybackEvent) -> Unit = {}

    private val listener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            when (playbackState) {
                Player.STATE_BUFFERING -> onEvent(PlaybackEvent.Buffering)
                Player.STATE_READY -> onEvent(PlaybackEvent.Ready)
                Player.STATE_ENDED -> onEvent(PlaybackEvent.Ended)
                Player.STATE_IDLE -> Unit // follows stop() or an error, both handled elsewhere
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            onEvent(Media3Errors.toEvent(error.errorCode))
        }
    }

    init {
        player.addListener(listener)
    }

    override fun load(channel: ParsedChannel) {
        httpFactory.setDefaultRequestProperties(channel.headers) // clear-and-set, even when empty
        player.setMediaItem(MediaItem.fromUri(channel.streamUrl))
        player.prepare()
        player.playWhenReady = true
    }

    override fun stop() {
        player.stop()
        player.clearMediaItems()
    }

    override fun release() {
        player.removeListener(listener)
        player.release()
    }
}

/**
 * The app's player: the shared [PlaybackSession] (status, retries, stall watchdog) on an
 * ExoPlayer engine. [player] is exposed only for [PlayerSurface]. Main thread only.
 */
class PlayerController internal constructor(private val engine: ExoPlaybackEngine, scope: CoroutineScope) : VideoPlayer {
    private val session = PlaybackSession(engine, scope)

    val player: ExoPlayer get() = engine.player
    override val status: StateFlow<PlaybackStatus> = session.status

    /** Tunes to [channel]; a no-op when it is already playing or loading (see [keepsCurrentStream]). */
    override fun play(channel: ParsedChannel) = session.play(channel)

    /** Manual retry ("Try again"): restarts the current channel with a fresh retry budget. */
    override fun retry() = session.retry()

    override fun stop() = session.stop()

    fun release() = session.release()

    @Composable
    override fun Surface(modifier: Modifier) = PlayerSurface(this, modifier)
}

@OptIn(UnstableApi::class)
@Composable
fun rememberPlayerController(): PlayerController {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val controller = remember {
        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("GatoNetTV/1.0")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(10_000)
            .setReadTimeoutMs(10_000)
        // ExoPlayer retries each failed load up to 6× (live) before reporting an error; our
        // PlaybackReducer already reconnects with backoff, so let loads fail fast and visibly.
        val mediaSources = DefaultMediaSourceFactory(httpFactory)
            .setLoadErrorHandlingPolicy(DefaultLoadErrorHandlingPolicy(/* minimumLoadableRetryCount = */ 1))
        val player = ExoPlayer.Builder(context)
            .setMediaSourceFactory(mediaSources)
            .setAudioAttributes(AudioAttributes.DEFAULT, /* handleAudioFocus = */ true)
            .build()
        PlayerController(ExoPlaybackEngine(player, httpFactory), scope)
    }
    DisposableEffect(controller) {
        onDispose { controller.release() }
    }
    return controller
}

/** Renders the given player into a Media3 PlayerView (no built-in controls — TV uses the remote). */
@OptIn(UnstableApi::class)
@Composable
fun PlayerSurface(controller: PlayerController, modifier: Modifier = Modifier) {
    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                player = controller.player
                useController = false
                setShutterBackgroundColor(android.graphics.Color.BLACK)
            }
        },
        update = { view -> view.player = controller.player },
        modifier = modifier,
    )
}
