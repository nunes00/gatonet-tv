package app.gatonet.tv.desktop.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import app.gatonet.tv.core.model.ParsedChannel
import app.gatonet.tv.core.player.PlaybackSession
import app.gatonet.tv.core.player.PlaybackStatus
import app.gatonet.tv.ui.player.VideoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import okhttp3.OkHttpClient
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo

/** The desktop's [VideoPlayer]: the shared [PlaybackSession] on libVLC. EDT only. */
class DesktopPlayer(private val engine: VlcPlaybackEngine, scope: CoroutineScope) : VideoPlayer {
    private val session = PlaybackSession(engine, scope)

    override val status: StateFlow<PlaybackStatus> = session.status

    override fun play(channel: ParsedChannel) = session.play(channel)

    override fun retry() = session.retry()

    override fun stop() = session.stop()

    fun release() = session.release()

    @Composable
    override fun Surface(modifier: Modifier) = VideoView(engine, modifier)
}

@Composable
fun rememberDesktopPlayer(http: OkHttpClient): DesktopPlayer {
    val scope = rememberCoroutineScope()
    val player = remember { DesktopPlayer(VlcPlaybackEngine(http), scope) }
    DisposableEffect(player) { onDispose { player.release() } }
    return player
}

/** Draws the engine's newest frame, letterboxed on black, as an ordinary Compose node. */
@Composable
private fun VideoView(engine: VlcPlaybackEngine, modifier: Modifier) {
    var image by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(engine) {
        var previous: Bitmap? = null
        var generation = engine.generation
        try {
            while (true) {
                withFrameNanos { }
                if (engine.generation != generation) {
                    generation = engine.generation
                    image = null // black until the new channel's first frame, like Android's shutter
                }
                val frame = engine.takeFrame() ?: continue
                val bitmap = Bitmap()
                bitmap.installPixels(
                    ImageInfo(frame.width, frame.height, ColorType.BGRA_8888, ColorAlphaType.OPAQUE),
                    frame.pixels,
                    frame.width * 4,
                )
                bitmap.setImmutable()
                engine.recycle(frame)
                image = bitmap.asComposeImageBitmap()
                // The bitmap before this one was drawn in an earlier frame: free its native pixels now.
                previous?.close()
                previous = bitmap
            }
        } finally {
            previous?.close()
        }
    }
    Canvas(modifier.background(Color.Black)) {
        val img = image ?: return@Canvas
        val scale = minOf(size.width / img.width, size.height / img.height)
        val w = (img.width * scale).toInt()
        val h = (img.height * scale).toInt()
        drawImage(
            img,
            dstOffset = IntOffset(((size.width - w) / 2).toInt(), ((size.height - h) / 2).toInt()),
            dstSize = IntSize(w, h),
        )
    }
}
