package app.gatonet.tv.ui.player

import androidx.media3.common.PlaybackException
import app.gatonet.tv.core.model.ParsedChannel

/** Why playback gave up; the UI maps it to a localized message. */
enum class FailureReason {
    /** Connection or timeout problems: worth retrying. */
    NETWORK,

    /** The stream server answered with an HTTP error (403/404/5xx…): the channel is down or blocked. */
    UNAVAILABLE,

    /** The stream answered but its content could not be parsed. */
    SOURCE,

    /** Codec/format the device cannot decode: retrying will not help. */
    UNSUPPORTED,

    UNKNOWN,
}

/** What the player is doing, as shown to the user. */
sealed interface PlaybackStatus {
    data object Idle : PlaybackStatus
    data object Loading : PlaybackStatus
    data object Buffering : PlaybackStatus
    data object Playing : PlaybackStatus

    /** Waiting [delayMs] before automatic attempt number [attempt] of [maxAttempts]. */
    data class Retrying(val attempt: Int, val maxAttempts: Int, val delayMs: Long) : PlaybackStatus

    /** Automatic attempt [attempt] of [maxAttempts] is loading (keeps the user informed until it works or fails). */
    data class Reconnecting(val attempt: Int, val maxAttempts: Int) : PlaybackStatus

    data class Failed(val reason: FailureReason) : PlaybackStatus
}

/**
 * True while the user is watching (or waiting for) video: the screen must stay on so the TV's
 * screensaver does not kick in after its idle timeout (10 min on the GP520). Idle/failed playback
 * lets the system sleep normally — a projector lamp should not burn on an error screen.
 */
val PlaybackStatus.keepsScreenOn: Boolean
    get() = when (this) {
        PlaybackStatus.Idle, is PlaybackStatus.Failed -> false
        else -> true
    }

/** Inputs to the state machine: user intents and (already mapped) ExoPlayer callbacks. */
sealed interface PlaybackEvent {
    data object Play : PlaybackEvent
    data object Stop : PlaybackEvent
    data object Buffering : PlaybackEvent
    data object Ready : PlaybackEvent

    /** A live stream should never end; an end is treated as a dropped connection. */
    data object Ended : PlaybackEvent

    data class Error(val errorCode: Int) : PlaybackEvent

    /**
     * No progress for [RetryPolicy.stallTimeoutMs] while loading/buffering. ExoPlayer can sit in
     * BUFFERING forever without an error (seen on the GP520 at a live ad break: data keeps arriving
     * but nothing renders), so the controller's watchdog reports it and we reconnect at the live edge.
     */
    data object Stalled : PlaybackEvent

    /** The retry timer fired, or the user pressed "Tentar novamente". */
    data object Retry : PlaybackEvent
}

/** States in which the player is waiting for video and could hang without reporting an error. */
val PlaybackStatus.isWaitingForVideo: Boolean
    get() = this == PlaybackStatus.Loading || this == PlaybackStatus.Buffering || this is PlaybackStatus.Reconnecting

/**
 * Whether a request to play [requested] can keep the stream already set up for [current]: true for
 * the same channel while it plays, loads or is between reconnect attempts. Opening fullscreen on the
 * channel in the preview (and Back from it) then only moves the shared player to another surface,
 * instead of reloading the stream behind a spinner. A stopped player, a failure or another channel
 * restarts; the "try again" key goes through [PlaybackEvent.Retry], not through here.
 */
fun keepsCurrentStream(current: ParsedChannel?, requested: ParsedChannel, status: PlaybackStatus): Boolean =
    current == requested && when (status) {
        PlaybackStatus.Idle, is PlaybackStatus.Failed -> false
        else -> true
    }

data class PlaybackState(val status: PlaybackStatus = PlaybackStatus.Idle, val attempts: Int = 0)

/** Exponential backoff for automatic reconnection, plus the stall watchdog timeout. */
data class RetryPolicy(
    val maxAttempts: Int = 3,
    val baseDelayMs: Long = 1_000,
    val stallTimeoutMs: Long = 15_000,
) {
    /** Delay before attempt [attempt] (1-based): 1s, 2s, 4s… */
    fun delayFor(attempt: Int): Long = baseDelayMs shl (attempt - 1).coerceAtLeast(0)
}

/**
 * Pure playback state machine (no Android/ExoPlayer instances), so every transition is
 * unit-tested. The controller feeds it events and performs the side effects it implies
 * (scheduling a retry when the status becomes [PlaybackStatus.Retrying]).
 */
class PlaybackReducer(val policy: RetryPolicy = RetryPolicy()) {

    fun reduce(state: PlaybackState, event: PlaybackEvent): PlaybackState = when (event) {
        PlaybackEvent.Play -> PlaybackState(PlaybackStatus.Loading)
        PlaybackEvent.Stop -> PlaybackState()

        PlaybackEvent.Buffering -> when (state.status) {
            PlaybackStatus.Playing -> state.copy(status = PlaybackStatus.Buffering)
            else -> state // still loading/retrying: keep the more specific status
        }

        PlaybackEvent.Ready -> when (state.status) {
            PlaybackStatus.Idle, is PlaybackStatus.Failed -> state // stale callback
            else -> PlaybackState(PlaybackStatus.Playing) // a working stream earns fresh retries
        }

        PlaybackEvent.Ended -> failure(state, FailureReason.NETWORK, immediate = false)

        is PlaybackEvent.Error -> when (state.status) {
            PlaybackStatus.Idle -> state
            else -> failure(
                state,
                classify(event.errorCode),
                immediate = event.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW,
            )
        }

        PlaybackEvent.Stalled -> when {
            state.status.isWaitingForVideo -> failure(state, FailureReason.NETWORK, immediate = true)
            else -> state // stale watchdog
        }

        PlaybackEvent.Retry -> when (state.status) {
            is PlaybackStatus.Retrying -> state.copy(
                status = PlaybackStatus.Reconnecting(state.status.attempt, state.status.maxAttempts),
            )
            is PlaybackStatus.Failed -> PlaybackState(PlaybackStatus.Loading) // manual retry starts over
            else -> state
        }
    }

    private fun failure(state: PlaybackState, reason: FailureReason, immediate: Boolean): PlaybackState {
        if (state.status is PlaybackStatus.Failed) return state
        // Retrying will not fix an unsupported codec or a server refusing the stream: fail fast.
        val retryable = reason != FailureReason.UNSUPPORTED && reason != FailureReason.UNAVAILABLE
        if (!retryable || state.attempts >= policy.maxAttempts) {
            return state.copy(status = PlaybackStatus.Failed(reason))
        }
        val attempt = state.attempts + 1
        val delay = if (immediate) 0L else policy.delayFor(attempt)
        return PlaybackState(PlaybackStatus.Retrying(attempt, policy.maxAttempts, delay), attempts = attempt)
    }

    companion object {
        /** Groups Media3 error codes (see [PlaybackException]) by what the user can do about them. */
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
    }
}
