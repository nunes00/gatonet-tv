package spike

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import app.gatonet.tv.core.model.ParsedChannel
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicLong
import javax.swing.SwingUtilities
import uk.co.caprica.vlcj.factory.MediaPlayerFactory
import uk.co.caprica.vlcj.player.base.MediaPlayer
import uk.co.caprica.vlcj.player.base.MediaPlayerEventAdapter
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.BufferFormat
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.BufferFormatCallbackAdapter
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.RenderCallback
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.format.RV32BufferFormat

enum class Status { IDLE, LOADING, BUFFERING, PLAYING, ERROR }

/** A decoded frame in BGRA (VLC's RV32 on little-endian), ready for Skia's BGRA_8888. */
class VideoFrame(val width: Int, val height: Int, val pixels: ByteArray)

/**
 * libVLC decodes; the "callback video surface" hands every frame to us as raw pixels, so the
 * video is drawn by Compose/Skia like any other node and Compose content can sit on top of it.
 * The decode thread copies into a back buffer and swaps it with the front one under a lock;
 * the UI takes the latest front buffer once per Compose frame (see [takeFrame]) and gives the
 * array back with [recycle], so steady-state playback allocates nothing.
 */
class VlcVideoPlayer {
    private val factory = MediaPlayerFactory("--no-video-title-show", "--quiet", "--network-caching=1500")
    private val player = factory.mediaPlayers().newEmbeddedMediaPlayer()

    private val lock = Any()
    private var back: ByteArray = ByteArray(0)
    private var front: VideoFrame? = null
    private var spare: ByteArray? = null
    val resolution get() = "${width}x$height"
    private var width = 0
    private var height = 0

    /** Incremented by the decode thread on every frame VLC displays. */
    val decodedFrames = AtomicLong()

    val status: MutableState<Status> = mutableStateOf(Status.IDLE)
    val bufferingPercent = mutableStateOf(0f)

    init {
        val formatCallback = object : BufferFormatCallbackAdapter() {
            override fun getBufferFormat(sourceWidth: Int, sourceHeight: Int): BufferFormat {
                synchronized(lock) {
                    width = sourceWidth
                    height = sourceHeight
                    back = ByteArray(sourceWidth * sourceHeight * 4)
                }
                return RV32BufferFormat(sourceWidth, sourceHeight)
            }
        }
        val renderCallback = object : RenderCallback {
            override fun lock(mediaPlayer: MediaPlayer) = Unit
            override fun unlock(mediaPlayer: MediaPlayer) = Unit

            override fun display(
                mediaPlayer: MediaPlayer,
                nativeBuffers: Array<ByteBuffer>,
                bufferFormat: BufferFormat,
                displayWidth: Int,
                displayHeight: Int,
            ) {
                val src = nativeBuffers[0]
                synchronized(lock) {
                    if (back.size != width * height * 4) return
                    src.rewind()
                    src.get(back, 0, back.size)
                    val size = back.size
                    // An untaken front frame is simply dropped and its array reused.
                    val dropped = front?.pixels
                    front = VideoFrame(width, height, back)
                    back = (dropped ?: spare)?.takeIf { it.size == size } ?: ByteArray(size)
                    if (dropped == null) spare = null
                }
                decodedFrames.incrementAndGet()
            }
        }
        player.videoSurface().set(factory.videoSurfaces().newVideoSurface(formatCallback, renderCallback, true))
        player.events().addMediaPlayerEventListener(object : MediaPlayerEventAdapter() {
            override fun opening(mediaPlayer: MediaPlayer) = ui { status.value = Status.LOADING }
            override fun buffering(mediaPlayer: MediaPlayer, newCache: Float) = ui {
                bufferingPercent.value = newCache
                if (newCache < 100f && status.value != Status.PLAYING) status.value = Status.BUFFERING
            }
            override fun playing(mediaPlayer: MediaPlayer) = ui { status.value = Status.PLAYING }
            override fun error(mediaPlayer: MediaPlayer) = ui { status.value = Status.ERROR }
            override fun finished(mediaPlayer: MediaPlayer) = ui { status.value = Status.ERROR }
        })
    }

    /** The newest frame if one arrived since the last call, else null (the UI keeps the old one). */
    fun takeFrame(): VideoFrame? = synchronized(lock) { front.also { front = null } }

    /** The UI is done with a frame's pixels: the decode thread may write into them again. */
    fun recycle(frame: VideoFrame) = synchronized(lock) { if (frame.pixels.size == back.size) spare = frame.pixels }

    fun play(channel: ParsedChannel) {
        status.value = Status.LOADING
        val options = buildList {
            channel.headers["user-agent"]?.let { add(":http-user-agent=$it") }
            channel.headers["referrer"]?.let { add(":http-referrer=$it") }
        }
        player.media().play(channel.streamUrl, *options.toTypedArray())
    }

    fun stop() = player.controls().stop()

    fun release() {
        player.controls().stop()
        player.release()
        factory.release()
    }

    private fun ui(block: () -> Unit) = SwingUtilities.invokeLater(block)
}
