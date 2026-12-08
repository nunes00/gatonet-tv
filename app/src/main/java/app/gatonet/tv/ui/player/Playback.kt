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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Wrapper over ExoPlayer: applies per-channel HTTP headers, exposes a [status] for the UI and
 * reconnects automatically with backoff (decisions live in the pure [PlaybackReducer]).
 * Must be used from the main thread.
 */
@OptIn(UnstableApi::class)
class PlayerController(
    val player: ExoPlayer,
    private val httpFactory: DefaultHttpDataSource.Factory,
    private val scope: CoroutineScope,
    private val reducer: PlaybackReducer = PlaybackReducer(),
) {
    private var state = PlaybackState()
    private val _status = MutableStateFlow<PlaybackStatus>(PlaybackStatus.Idle)
    val status: StateFlow<PlaybackStatus> = _status.asStateFlow()

    private var current: ParsedChannel? = null
    private var retryJob: Job? = null
    private var stallJob: Job? = null

    private val listener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            when (playbackState) {
                Player.STATE_BUFFERING -> dispatch(PlaybackEvent.Buffering)
                Player.STATE_READY -> dispatch(PlaybackEvent.Ready)
                Player.STATE_ENDED -> dispatch(PlaybackEvent.Ended)
                Player.STATE_IDLE -> Unit // follows stop() or an error, both handled elsewhere
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            dispatch(PlaybackEvent.Error(error.errorCode))
        }
    }

    init {
        player.addListener(listener)
    }

    /** Tunes to [channel]; a no-op when it is already playing or loading (see [keepsCurrentStream]). */
    fun play(channel: ParsedChannel) {
        if (keepsCurrentStream(current, channel, state.status)) return
        current = channel
        dispatch(PlaybackEvent.Play)
        start(channel)
    }

    /** Manual retry ("Tentar novamente"): restarts the current channel with a fresh retry budget. */
    fun retry() {
        val channel = current ?: return
        dispatch(PlaybackEvent.Retry)
        start(channel)
    }

    fun stop() {
        current = null
        dispatch(PlaybackEvent.Stop)
        player.stop()
        player.clearMediaItems()
    }

    fun release() {
        retryJob?.cancel()
        stallJob?.cancel()
        player.removeListener(listener)
        player.release()
    }

    private fun start(channel: ParsedChannel) {
        // Always replace (clear-and-set): a channel without headers must not inherit the
        // User-Agent/Referer of the previously played one.
        httpFactory.setDefaultRequestProperties(channel.headers)
        player.setMediaItem(MediaItem.fromUri(channel.streamUrl))
        player.prepare()
        player.playWhenReady = true
    }

    private fun dispatch(event: PlaybackEvent) {
        retryJob?.cancel()
        val previous = state.status
        state = reducer.reduce(state, event)
        _status.value = state.status
        val status = state.status
        val channel = current
        // Watchdog: (re)armed when we start waiting for video, so repeated BUFFERING callbacks
        // do not keep pushing the deadline away; any other status disarms it.
        if (status != previous || event == PlaybackEvent.Play || event == PlaybackEvent.Retry) {
            stallJob?.cancel()
            stallJob = if (status.isWaitingForVideo && channel != null) {
                scope.launch {
                    delay(reducer.policy.stallTimeoutMs)
                    stallJob = null
                    if (current === channel) dispatch(PlaybackEvent.Stalled)
                }
            } else null
        }
        if (status is PlaybackStatus.Retrying && channel != null) {
            retryJob = scope.launch {
                delay(status.delayMs)
                retryJob = null // this job is finishing; dispatch must not cancel it
                if (current === channel) {
                    dispatch(PlaybackEvent.Retry)
                    start(channel)
                }
            }
        }
        if (event == PlaybackEvent.Stalled && status is PlaybackStatus.Retrying && channel != null) {
            player.stop() // drop the hung pipeline now; the retry re-prepares at the live edge
        }
    }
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
        PlayerController(player, httpFactory, scope)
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
