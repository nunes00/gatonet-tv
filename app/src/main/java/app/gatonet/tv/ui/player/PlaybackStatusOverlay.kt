package app.gatonet.tv.ui.player

import android.graphics.drawable.Animatable
import android.view.View
import android.widget.ImageView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import app.gatonet.tv.R
import app.gatonet.tv.core.player.FailureReason
import app.gatonet.tv.core.player.PlaybackStatus
import app.gatonet.tv.ui.components.BrandCat
import app.gatonet.tv.ui.shared.components.Text
import app.gatonet.tv.ui.shared.resources.Res
import app.gatonet.tv.ui.shared.resources.playback_failed_network
import app.gatonet.tv.ui.shared.resources.playback_failed_source
import app.gatonet.tv.ui.shared.resources.playback_failed_title
import app.gatonet.tv.ui.shared.resources.playback_failed_unavailable
import app.gatonet.tv.ui.shared.resources.playback_failed_unknown
import app.gatonet.tv.ui.shared.resources.playback_failed_unsupported
import app.gatonet.tv.ui.shared.resources.playback_loading
import app.gatonet.tv.ui.shared.resources.playback_retry_hint
import app.gatonet.tv.ui.shared.resources.playback_retrying
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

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

        PlaybackStatus.Loading, PlaybackStatus.Buffering -> CatSpinner(compact, modifier)

        // Still working: the same spinning cat, with the attempt counter under it.
        is PlaybackStatus.Retrying, is PlaybackStatus.Reconnecting -> {
            val (attempt, max) = when (status) {
                is PlaybackStatus.Retrying -> status.attempt to status.maxAttempts
                is PlaybackStatus.Reconnecting -> status.attempt to status.maxAttempts
                else -> 0 to 0
            }
            CatSpinner(compact, modifier, caption = stringResource(Res.string.playback_retrying, attempt, max))
        }

        is PlaybackStatus.Failed -> Badge(modifier, compact) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.widthIn(max = 640.dp)) {
                Text(
                    stringResource(Res.string.playback_failed_title),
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
                    Text(stringResource(Res.string.playback_retry_hint), color = Color.White, fontSize = bodySize, fontWeight = FontWeight.Medium)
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

private fun FailureReason.messageRes(): StringResource = when (this) {
    FailureReason.NETWORK -> Res.string.playback_failed_network
    FailureReason.UNAVAILABLE -> Res.string.playback_failed_unavailable
    FailureReason.SOURCE -> Res.string.playback_failed_source
    FailureReason.UNSUPPORTED -> Res.string.playback_failed_unsupported
    FailureReason.UNKNOWN -> Res.string.playback_failed_unknown
}

/** Test tag of the loading spinner's ring. */
const val PLAYBACK_SPINNER_TAG = "playback_spinner"

/**
 * Loading: the cat inside a spinning accent ring, with the video showing between them; [caption]
 * (reconnecting) goes under it on a dark pill, readable over any video.
 *
 * The ring is a native AnimatedVectorDrawable (`drawable/loading_ring*.xml`) spinning on the
 * RenderThread at 60 fps. On the GP520 every frame over the video costs ~16 ms whatever drives it,
 * so while loading it renders many more frames than the old text did; kept because hands-on zapping
 * showed no perceptible lag and it looked the smoothest (numbers: `gatonet-deploy-gp520` skill).
 * Without a caption, "Loading…" is its content description for screen readers.
 */
@Composable
private fun CatSpinner(compact: Boolean, modifier: Modifier, caption: String? = null) {
    val ring = if (compact) 53.dp else 125.dp
    val cat = if (compact) 34.dp else 82.dp
    val ringRes = if (compact) R.drawable.loading_ring_small else R.drawable.loading_ring
    val label = stringResource(Res.string.playback_loading)
    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(ring)
                .testTag(PLAYBACK_SPINNER_TAG)
                // With a caption, the caption itself says what is happening.
                .then(if (caption == null) Modifier.semantics { contentDescription = label } else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            AndroidView(
                factory = { context ->
                    ImageView(context).apply {
                        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                        setImageResource(ringRes)
                        (drawable as? Animatable)?.start()
                    }
                },
                onRelease = { view -> (view.drawable as? Animatable)?.stop() },
                modifier = Modifier.fillMaxSize(),
            )
            BrandCat(cat)
        }
        if (caption != null) {
            Spacer(Modifier.height(if (compact) 6.dp else 14.dp))
            Text(
                caption,
                color = Color.White,
                fontSize = if (compact) 11.sp else 18.sp,
                modifier = Modifier
                    .clip(CaptionShape)
                    .background(Color.Black.copy(alpha = 0.65f))
                    .padding(horizontal = if (compact) 8.dp else 14.dp, vertical = if (compact) 2.dp else 5.dp),
            )
        }
    }
}

private val CaptionShape = RoundedCornerShape(50)

