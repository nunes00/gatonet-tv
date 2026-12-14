package app.gatonet.tv.desktop.player

import app.gatonet.tv.core.model.ParsedChannel
import app.gatonet.tv.core.player.FailureReason
import app.gatonet.tv.core.player.PlaybackEngine
import app.gatonet.tv.core.player.PlaybackEvent
import java.nio.ByteBuffer
import javax.swing.SwingUtilities
import okhttp3.OkHttpClient
import uk.co.caprica.vlcj.factory.MediaPlayerFactory
import uk.co.caprica.vlcj.log.LogEventListener
import uk.co.caprica.vlcj.log.LogLevel
import uk.co.caprica.vlcj.player.base.MediaPlayer
import uk.co.caprica.vlcj.player.base.MediaPlayerEventAdapter
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.BufferFormat
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.BufferFormatCallbackAdapter
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.RenderCallback
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.format.RV32BufferFormat

/** A decoded frame in BGRA (VLC's RV32 on little-endian), ready for Skia's BGRA_8888. */
class VideoFrame(val width: Int, val height: Int, val pixels: ByteArray)

/**
 * libVLC as the shared [PlaybackSession][app.gatonet.tv.core.player.PlaybackSession]'s engine.
 *
 * Video: the "callback video surface" hands every frame over as raw pixels, so Compose draws it
 * like any other node ([VideoView]) and the shared overlays sit on top. The decode thread copies
 * into a back buffer and swaps it with the front one under a lock; the UI takes the newest front
 * frame once per Compose frame ([takeFrame]) and gives the array back ([recycle]), so steady
 * playback allocates nothing. Software decoders pad the buffer (e.g. 1090 rows for 1080p): only
 * the visible size VLC reports in `display` is kept.
 *
 * Events come on libVLC's threads and are posted to the Swing EDT, the session's thread. The error
 * event has no reason, so the reason comes from libVLC's error log ([VlcErrors]), as Media3's error
 * codes do on Android.
 *
 * Zapping: libVLC tears the previous stream down on its own threads while the next one starts, so its
 * last frames, log lines and events can arrive after [load]. Each callback is tagged with the
 * [generation] it saw and dropped on the EDT if a newer load or stop came first; frames only count
 * once the new stream has set up its own video output ([getBufferFormat] after [load]).
 */
class VlcPlaybackEngine(http: OkHttpClient) : PlaybackEngine {
    override var onEvent: (PlaybackEvent) -> Unit = {}

    private val factory = MediaPlayerFactory("--no-video-title-show", "--quiet", "--network-caching=1500")

    init {
        // Which libVLC is in use: the installers embed one (BundledVlc), dev runs may use the system's.
        val origin = if (BundledVlc.libDir() != null) "embedded" else "system"
        System.err.println("GatoNet TV: libVLC ${factory.application().version()} ($origin)")
    }
    private val player = factory.mediaPlayers().newEmbeddedMediaPlayer()

    /** libVLC's error log: the only place that says why a stream failed (see [VlcErrors]). */
    private val log = factory.application().newLog().apply { level = LogLevel.ERROR }

    /** What the log said went wrong since the last [load]; null = nothing specific. */
    @Volatile private var failure: FailureReason? = null

    private val lock = Any()
    private var bufferWidth = 0
    private var bufferHeight = 0
    private var back = ByteArray(0)
    private var front: VideoFrame? = null
    private var spare: ByteArray? = null

    /** True from [load] until the first frame or full buffer: then the session hears [PlaybackEvent.Ready]. */
    @Volatile private var awaitingReady = false

    /** False from [load] until the new stream's video output exists: frames before it are the old stream's. */
    @Volatile private var outputReady = false

    /** The channel being played (its own URL, even when a substitute variant is what plays). */
    @Volatile private var current: ParsedChannel? = null
    private val hls = HlsFallback(http)

    /** The [generation] whose end (error or finish) was already reported: libVLC often sends both. */
    @Volatile private var endedFor = -1

    /** Changes on every load/stop, so the video view drops the previous channel's last frame. */
    @Volatile var generation = 0
        private set

    init {
        log.addLogListener(LogEventListener { _, _, _, _, _, _, _, message ->
            VlcErrors.classify(message ?: return@LogEventListener)?.let { if (failure == null) failure = it }
        })
        val formatCallback = object : BufferFormatCallbackAdapter() {
            override fun getBufferFormat(sourceWidth: Int, sourceHeight: Int): BufferFormat {
                synchronized(lock) {
                    bufferWidth = sourceWidth
                    bufferHeight = sourceHeight
                    back = ByteArray(sourceWidth * sourceHeight * 4)
                    front = null
                    spare = null
                }
                outputReady = true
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
                if (!outputReady) return // the previous channel's last frames
                synchronized(lock) {
                    val size = bufferWidth * bufferHeight * 4
                    if (back.size != size || size == 0) return
                    val src = nativeBuffers[0]
                    src.rewind()
                    src.get(back, 0, size)
                    // Rows past the visible height are decoder padding: drawn they show as a green/garbage band.
                    val visibleHeight = displayHeight.coerceIn(1, bufferHeight)
                    val dropped = front?.pixels // an untaken frame is simply dropped and its array reused
                    front = VideoFrame(bufferWidth, visibleHeight, back)
                    back = (dropped ?: spare)?.takeIf { it.size == size } ?: ByteArray(size)
                    if (dropped == null) spare = null
                }
                if (awaitingReady) {
                    awaitingReady = false
                    failure = null // it plays: a later failure is judged on its own log lines
                    post(PlaybackEvent.Ready)
                }
            }
        }
        player.videoSurface().set(factory.videoSurfaces().newVideoSurface(formatCallback, renderCallback, true))
        player.events().addMediaPlayerEventListener(object : MediaPlayerEventAdapter() {
            override fun buffering(mediaPlayer: MediaPlayer, newCache: Float) {
                if (newCache >= 100f) {
                    // Full buffer: playing even when no frame comes (an audio-only channel).
                    if (awaitingReady) {
                        awaitingReady = false
                        failure = null
                        post(PlaybackEvent.Ready)
                    }
                } else if (!awaitingReady) {
                    awaitingReady = true // rebuffering mid-stream: Ready again once it refills
                    post(PlaybackEvent.Buffering)
                }
            }

            // Without a reason from the log it is a (retryable) network failure.
            override fun error(mediaPlayer: MediaPlayer) {
                if (endedFor == generation) return
                endedFor = generation
                failed(failure ?: FailureReason.NETWORK)
            }

            // libVLC also "finishes" a stream it could not open: the log tells the two apart.
            override fun finished(mediaPlayer: MediaPlayer) {
                if (endedFor == generation) return
                endedFor = generation
                failure?.let(::failed) ?: post(PlaybackEvent.Ended)
            }
        })
    }

    /** The newest frame if one arrived since the last call, else null (the UI keeps the old one). */
    fun takeFrame(): VideoFrame? = synchronized(lock) { front.also { front = null } }

    /** The UI is done with a frame's pixels: the decode thread may write into them again. */
    fun recycle(frame: VideoFrame) = synchronized(lock) { if (frame.pixels.size == back.size) spare = frame.pixels }

    override fun load(channel: ParsedChannel) {
        awaitingReady = true
        outputReady = false
        generation++
        failure = null
        // Per-media options: each channel sets its own headers, nothing carries over (clear-and-set).
        val headers = channel.headers.mapKeys { it.key.lowercase() }
        current = channel
        val options = buildList {
            add(":http-user-agent=${headers["user-agent"] ?: USER_AGENT}")
            headers["referer"]?.let { add(":http-referrer=$it") }
        }.toTypedArray()
        val url = channel.streamUrl
        // A broken-variant search still running (the retry came first): play once it is done.
        val search = hls.pendingFor(url)
        if (search == null) {
            player.media().play(hls.substituteFor(url) ?: url, *options)
        } else {
            val loadedAs = generation
            search.thenAccept { variant -> if (generation == loadedAs) player.media().play(variant ?: url, *options) }
        }
    }

    override fun stop() {
        awaitingReady = false
        current = null
        outputReady = false
        generation++
        player.controls().stop()
        synchronized(lock) { front = null }
    }

    override fun release() {
        hls.release()
        log.release()
        player.controls().stop()
        player.release()
        factory.release()
    }

    private fun failed(reason: FailureReason) {
        // Unreadable: the session's retry will ask for another variant (once per load, see [endedFor]); [HlsFallback] looks for a working variant.
        if (reason == FailureReason.SOURCE) current?.let { hls.unreadable(it.streamUrl, httpHeaders(it)) }
        post(PlaybackEvent.Error(reason))
    }

    /** Delivers [event] on the EDT unless a newer [load]/[stop] happened since libVLC raised it. */
    private fun post(event: PlaybackEvent) {
        val raisedFor = generation
        SwingUtilities.invokeLater { if (generation == raisedFor) onEvent(event) }
    }

    /** What libVLC sends for [channel], for the fallback's own requests. */
    private fun httpHeaders(channel: ParsedChannel): Map<String, String> {
        val headers = channel.headers.mapKeys { it.key.lowercase() }
        return buildMap {
            put("User-Agent", headers["user-agent"] ?: USER_AGENT)
            headers["referer"]?.let { put("Referer", it) }
        }
    }

    private companion object {
        const val USER_AGENT = "GatoNetTV/1.0" // same as the Android app
    }
}
