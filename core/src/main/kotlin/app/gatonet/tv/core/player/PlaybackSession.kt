package app.gatonet.tv.core.player

import app.gatonet.tv.core.model.ParsedChannel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * The platform's media engine as [PlaybackSession] drives it: ExoPlayer on Android, libVLC on the
 * desktop. It only does what it is told and reports what happens; every decision (retries, the
 * stall watchdog, keeping the stream) lives in the session and the pure [PlaybackReducer].
 */
interface PlaybackEngine {
    /**
     * Receives the engine's callbacks mapped to [PlaybackEvent.Buffering], [PlaybackEvent.Ready],
     * [PlaybackEvent.Ended] and [PlaybackEvent.Error]. Must be called on the session's thread
     * (an engine with native callback threads posts them there first).
     */
    var onEvent: (PlaybackEvent) -> Unit

    /**
     * Opens [channel] and starts playing it, replacing whatever was loaded. Applies the channel's
     * HTTP headers as clear-and-set: a channel without headers must not inherit the previous one's
     * User-Agent/Referer.
     */
    fun load(channel: ParsedChannel)

    /** Stops and drops the current stream (the engine stays usable). */
    fun stop()

    fun release()
}

/**
 * Plays one channel at a time on a [PlaybackEngine]: exposes a [status] for the UI, reconnects
 * automatically with backoff and reconnects at the live edge when the stream stalls. Platform-free:
 * Android and the desktop app share it, each with its own engine. Use it from one thread
 * (the main thread); [scope] runs the retry and watchdog timers on it.
 */
class PlaybackSession(
    private val engine: PlaybackEngine,
    private val scope: CoroutineScope,
    private val reducer: PlaybackReducer = PlaybackReducer(),
) {
    private var state = PlaybackState()
    private val _status = MutableStateFlow<PlaybackStatus>(PlaybackStatus.Idle)
    val status: StateFlow<PlaybackStatus> = _status.asStateFlow()

    private var current: ParsedChannel? = null
    private var retryJob: Job? = null
    private var stallJob: Job? = null

    init {
        engine.onEvent = ::dispatch
    }

    /** Tunes to [channel]; a no-op when it is already playing or loading (see [keepsCurrentStream]). */
    fun play(channel: ParsedChannel) {
        if (keepsCurrentStream(current, channel, state.status)) return
        current = channel
        dispatch(PlaybackEvent.Play)
        engine.load(channel)
    }

    /** Manual retry ("Try again"): restarts the current channel with a fresh retry budget. */
    fun retry() {
        val channel = current ?: return
        dispatch(PlaybackEvent.Retry)
        engine.load(channel)
    }

    fun stop() {
        current = null
        dispatch(PlaybackEvent.Stop)
        engine.stop()
    }

    fun release() {
        retryJob?.cancel()
        stallJob?.cancel()
        engine.onEvent = {}
        engine.release()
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
                    engine.load(channel)
                }
            }
        }
        if (event == PlaybackEvent.Stalled && status is PlaybackStatus.Retrying && channel != null) {
            engine.stop() // drop the hung pipeline now; the retry re-prepares at the live edge
        }
    }
}
