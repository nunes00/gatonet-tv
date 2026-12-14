package app.gatonet.tv.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DontMemoize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.gatonet.tv.core.model.EpgIndex
import app.gatonet.tv.core.model.EpgProgramme
import app.gatonet.tv.core.model.ParsedChannel
import app.gatonet.tv.core.player.PlaybackStatus
import app.gatonet.tv.ui.components.ChannelLogo
import app.gatonet.tv.ui.components.PlatformBackHandler
import app.gatonet.tv.ui.components.formatChannelNumber
import app.gatonet.tv.ui.components.mouseInput
import app.gatonet.tv.ui.components.rememberCurrentTimeMillis
import app.gatonet.tv.ui.components.rememberDateFormat
import app.gatonet.tv.ui.components.requestFocusAfterLayout
import app.gatonet.tv.ui.shared.components.Text
import app.gatonet.tv.ui.shared.resources.Res
import app.gatonet.tv.ui.shared.resources.now_playing
import app.gatonet.tv.ui.shared.resources.player_hint_zap
import app.gatonet.tv.ui.shared.resources.player_next
import app.gatonet.tv.ui.shared.theme.GatoNetTheme
import java.text.SimpleDateFormat
import java.util.Date
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/** How long the info bar stays up after the last key press. */
private const val OVERLAY_TIMEOUT_MS = 5_000L

/**
 * Full-screen playback. Up/Down (and CH+/CH-) zap through the current list, OK toggles the
 * info bar (or retries after a failure), any other D-pad key shows it, Back exits.
 */
@Composable
fun FullscreenPlayer(
    controller: VideoPlayer,
    channel: ParsedChannel,
    number: Int?,
    epg: EpgIndex,
    onZap: (delta: Int) -> Unit,
    onExit: () -> Unit,
) {
    val status by controller.status.collectAsStateWithLifecycle()
    val now = rememberCurrentTimeMillis()
    var overlayVisible by remember { mutableStateOf(true) }
    var interactions by remember { mutableIntStateOf(0) }
    val focus = remember { FocusRequester() }

    // Every zap or key press shows the bar and restarts the hide timer.
    LaunchedEffect(channel, interactions) { overlayVisible = true }
    LaunchedEffect(overlayVisible, channel, interactions) {
        if (overlayVisible) {
            delay(OVERLAY_TIMEOUT_MS)
            overlayVisible = false
        }
    }
    LaunchedEffect(Unit) { focus.requestFocusAfterLayout() }

    // OK: retry after a failure, else toggle the info bar.
    fun ok() {
        if (status is PlaybackStatus.Failed) {
            controller.retry()
            interactions++
        } else if (overlayVisible) {
            overlayVisible = false
        } else {
            interactions++
        }
    }
    PlatformBackHandler(onBack = onExit)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(focus)
            .focusable()
            // Mouse (desktop): a click is OK, a double click leaves, the wheel zaps.
            .mouseInput(
                onClick = @DontMemoize { ok() }, // calls a local function: see GuideList
                onDoubleClick = { onExit() },
                onWheel = { notches -> onZap(notches) },
            )
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                when (event.key) {
                    Key.DirectionUp, Key.ChannelDown -> { onZap(-1); true }
                    Key.DirectionDown, Key.ChannelUp -> { onZap(+1); true }
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> { ok(); true }
                    Key.DirectionLeft, Key.DirectionRight -> { interactions++; true }
                    else -> false
                }
            },
    ) {
        controller.Surface(Modifier.fillMaxSize())
        PlaybackStatusOverlay(status = status, showRetryHint = true)
        AnimatedVisibility(
            visible = overlayVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            InfoBar(channel, number, epg, now)
        }
    }
}

@Composable
private fun InfoBar(channel: ParsedChannel, number: Int?, epg: EpgIndex, now: Long) {
    val hourFmt = rememberDateFormat("HH:mm")
    val current = remember(epg, channel, now) { epg.currentFor(channel.tvgId, now) }
    val next = remember(epg, channel, now) { epg.nextFor(channel.tvgId, now) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.9f))))
            .padding(start = 48.dp, end = 48.dp, top = 64.dp, bottom = 32.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (number != null) {
                Text(formatChannelNumber(number), color = Color.White.copy(alpha = 0.7f), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(16.dp))
            }
            ChannelLogo(channel.logoUrl, Modifier.size(44.dp))
            Spacer(Modifier.width(16.dp))
            Text(channel.name, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1)
            Text(hourFmt.format(Date(now)), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Medium)
        }
        if (current != null) {
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(Res.string.now_playing, current.title), color = Color.White, fontSize = 18.sp, maxLines = 1, modifier = Modifier.weight(1f))
                Text(timeRange(hourFmt, current), color = Color.White.copy(alpha = 0.7f), fontSize = 16.sp)
            }
            Spacer(Modifier.height(8.dp))
            ProgressBar(fraction = ((now - current.startUtc).toFloat() / (current.stopUtc - current.startUtc)).coerceIn(0f, 1f))
        }
        if (next != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                stringResource(Res.string.player_next, "${next.title} (${hourFmt.format(Date(next.startUtc))})"),
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 16.sp,
                maxLines = 1,
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(stringResource(Res.string.player_hint_zap), color = Color.White.copy(alpha = 0.5f), fontSize = 13.sp)
    }
}

@Composable
private fun ProgressBar(fraction: Float) {
    Box(Modifier.fillMaxWidth().height(4.dp).background(Color.White.copy(alpha = 0.25f))) {
        Box(Modifier.fillMaxWidth(fraction).height(4.dp).background(GatoNetTheme.colors.primary))
    }
}

private fun timeRange(fmt: SimpleDateFormat, p: EpgProgramme): String =
    "${fmt.format(Date(p.startUtc))} – ${fmt.format(Date(p.stopUtc))}"
