package app.gatonet.tv.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import app.gatonet.tv.R

/**
 * Loading / reconnecting / error feedback drawn over the video. Draws nothing while playing.
 * [compact] is the small preview variant; [showRetryHint] tells the user OK retries.
 */
@Composable
fun PlaybackStatusOverlay(
    status: PlaybackStatus,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    showRetryHint: Boolean = false,
) {
    val titleSize = if (compact) 12.sp else 20.sp
    val bodySize = if (compact) 10.sp else 16.sp
    when (status) {
        PlaybackStatus.Idle, PlaybackStatus.Playing -> Unit

        PlaybackStatus.Loading, PlaybackStatus.Buffering -> Badge(modifier, compact) {
            Text(stringResource(R.string.playback_loading), color = Color.White, fontSize = titleSize)
        }

        is PlaybackStatus.Retrying, is PlaybackStatus.Reconnecting -> Badge(modifier, compact) {
            val (attempt, max) = when (status) {
                is PlaybackStatus.Retrying -> status.attempt to status.maxAttempts
                is PlaybackStatus.Reconnecting -> status.attempt to status.maxAttempts
                else -> 0 to 0
            }
            Text(
                stringResource(R.string.playback_retrying, attempt, max),
                color = Color.White,
                fontSize = titleSize,
            )
        }

        is PlaybackStatus.Failed -> Badge(modifier, compact) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.widthIn(max = 640.dp)) {
                Text(
                    stringResource(R.string.playback_failed_title),
                    color = Color.White,
                    fontSize = titleSize,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(if (compact) 3.dp else 6.dp))
                Text(
                    stringResource(status.reason.messageRes()),
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = bodySize,
                    textAlign = TextAlign.Center,
                )
                if (showRetryHint && status.reason != FailureReason.UNSUPPORTED) {
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.playback_retry_hint), color = Color.White, fontSize = bodySize, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun Badge(modifier: Modifier, compact: Boolean, content: @Composable () -> Unit) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier.background(Color.Black.copy(alpha = 0.65f))
                .padding(horizontal = if (compact) 10.dp else 20.dp, vertical = if (compact) 6.dp else 14.dp),
        ) {
            content()
        }
    }
}

private fun FailureReason.messageRes(): Int = when (this) {
    FailureReason.NETWORK -> R.string.playback_failed_network
    FailureReason.UNAVAILABLE -> R.string.playback_failed_unavailable
    FailureReason.SOURCE -> R.string.playback_failed_source
    FailureReason.UNSUPPORTED -> R.string.playback_failed_unsupported
    FailureReason.UNKNOWN -> R.string.playback_failed_unknown
}
