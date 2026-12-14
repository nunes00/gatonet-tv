package spike

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import java.util.concurrent.atomic.AtomicLong
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo

/** Frames actually handed to Skia (vs. [VlcVideoPlayer.decodedFrames]). */
val shownFrames = AtomicLong()

/** Draws the player's latest frame, letterboxed, as an ordinary Compose node. */
@Composable
fun VideoView(player: VlcVideoPlayer, modifier: Modifier = Modifier) {
    var image by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(player) {
        var previous: Bitmap? = null
        while (true) {
            withFrameNanos { }
            val frame = player.takeFrame() ?: continue
            val bitmap = Bitmap()
            bitmap.installPixels(
                ImageInfo(frame.width, frame.height, ColorType.BGRA_8888, ColorAlphaType.OPAQUE),
                frame.pixels,
                frame.width * 4,
            )
            bitmap.setImmutable()
            player.recycle(frame)
            image = bitmap.asComposeImageBitmap()
            // The bitmap before this one was drawn in an earlier frame: free its native pixels now.
            previous?.close()
            previous = bitmap
            shownFrames.incrementAndGet()
        }
    }
    Canvas(modifier) {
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
