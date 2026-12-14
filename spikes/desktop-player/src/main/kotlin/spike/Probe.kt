package spike

import app.gatonet.tv.core.playlist.M3uParser
import java.io.File
import java.net.URI
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.system.exitProcess
import uk.co.caprica.vlcj.factory.MediaPlayerFactory
import uk.co.caprica.vlcj.player.base.MediaPlayer
import uk.co.caprica.vlcj.player.base.MediaPlayerEventAdapter
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.BufferFormat
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.BufferFormatCallbackAdapter
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.RenderCallback
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.format.RV32BufferFormat

/**
 * Headless libVLC probe for CI: no window, no display. Proves on each OS/arch that vlcj finds
 * libVLC and decodes video through the same callback surface the Compose spike draws from.
 *
 * Plays a stable public HLS test stream (the pass/fail control) and a few channels of the real
 * playlist (informational: IPTV servers may refuse or geo-block datacenter IPs), for N seconds
 * each, counting decoded frames. Exit code 1 if libVLC can't load or the control decodes < 10 fps.
 *
 * Args: [seconds=12] · env PROBE_PLAYLIST (url or file, default iptv-org BR) · PROBE_CHANNELS.
 */
private const val CONTROL_URL = "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8"
private const val MIN_CONTROL_FPS = 10.0

private data class ProbeResult(
    val label: String,
    val firstFrameMs: Long?,
    val fps: Double,
    val resolution: String,
    val audioTracks: Int,
    val error: Boolean,
)

fun main(args: Array<String>) {
    val seconds = args.firstOrNull()?.toIntOrNull() ?: 12
    val os = "${System.getProperty("os.name")} ${System.getProperty("os.arch")} · JDK ${System.getProperty("java.version")}"

    val factory = try {
        MediaPlayerFactory("--quiet", "--aout=dummy", "--no-video-title-show", "--network-caching=1500")
    } catch (t: Throwable) {
        report(os, null, emptyList(), "libVLC failed to load: ${t.javaClass.simpleName}: ${t.message}")
        exitProcess(1)
    }
    val vlcVersion = factory.application().version()
    println("probe: $os · libVLC $vlcVersion")

    val targets = mutableListOf("Control: Mux HLS test stream" to CONTROL_URL)
    targets += playlistTargets()

    val results = targets.map { (label, url) -> probe(factory, label, url, seconds) }
    factory.release()

    val control = results.first()
    val ok = !control.error && control.fps >= MIN_CONTROL_FPS
    report(os, vlcVersion, results, if (ok) null else "control stream did not decode (≥ $MIN_CONTROL_FPS fps required)")
    exitProcess(if (ok) 0 else 1)
}

private fun playlistTargets(): List<Pair<String, String>> {
    val source = System.getenv("PROBE_PLAYLIST") ?: "https://iptv-org.github.io/iptv/countries/br.m3u"
    val ids = (System.getenv("PROBE_CHANNELS") ?: "GloboNews,RedeVida,TVCultura").split(',')
    return try {
        val text = if (source.startsWith("http")) URI(source).toURL().readText() else File(source).readText()
        val channels = M3uParser.parse(text).channels
        ids.mapNotNull { id -> channels.firstOrNull { it.tvgId?.startsWith("$id.", ignoreCase = true) == true } }
            .map { it.name to it.streamUrl }
    } catch (t: Throwable) {
        println("probe: playlist unavailable (${t.javaClass.simpleName}); control stream only")
        emptyList()
    }
}

private fun probe(factory: MediaPlayerFactory, label: String, url: String, seconds: Int): ProbeResult {
    val player = factory.mediaPlayers().newEmbeddedMediaPlayer()
    val frames = AtomicInteger()
    val error = AtomicBoolean()
    var width = 0
    var height = 0
    var firstFrameAt = 0L

    val format = object : BufferFormatCallbackAdapter() {
        override fun getBufferFormat(sourceWidth: Int, sourceHeight: Int): BufferFormat {
            width = sourceWidth; height = sourceHeight
            return RV32BufferFormat(sourceWidth, sourceHeight)
        }
    }
    val render = object : RenderCallback {
        override fun lock(mediaPlayer: MediaPlayer) = Unit
        override fun unlock(mediaPlayer: MediaPlayer) = Unit
        override fun display(mp: MediaPlayer, buffers: Array<ByteBuffer>, bf: BufferFormat, w: Int, h: Int) {
            if (frames.getAndIncrement() == 0) firstFrameAt = System.nanoTime()
        }
    }
    player.videoSurface().set(factory.videoSurfaces().newVideoSurface(format, render, true))
    player.events().addMediaPlayerEventListener(object : MediaPlayerEventAdapter() {
        override fun error(mediaPlayer: MediaPlayer) = error.set(true)
        override fun finished(mediaPlayer: MediaPlayer) = error.set(true)
    })

    val start = System.nanoTime()
    player.media().play(url)
    val deadline = start + seconds * 1_000_000_000L
    while (System.nanoTime() < deadline && !error.get()) Thread.sleep(200)
    val audioTracks = player.audio().trackCount()
    player.controls().stop()
    player.release()

    val n = frames.get()
    // fps over the time video was actually flowing (excludes connect/buffer time).
    val flowing = if (n > 1) (System.nanoTime().coerceAtMost(deadline) - firstFrameAt) / 1e9 else 0.0
    val result = ProbeResult(
        label = label,
        firstFrameMs = if (n > 0) (firstFrameAt - start) / 1_000_000 else null,
        fps = if (flowing > 0) n / flowing else 0.0,
        resolution = if (width > 0) "${width}x$height" else "—",
        audioTracks = audioTracks,
        error = error.get() && n == 0,
    )
    println("probe: %-32s first frame %6s ms · %5.1f fps · %-9s · audio tracks %d%s".format(
        label, result.firstFrameMs?.toString() ?: "—", result.fps, result.resolution, audioTracks,
        if (result.error) " · ERROR" else "",
    ))
    return result
}

/** Prints the result table and, on GitHub Actions, appends it to the job summary. */
private fun report(os: String, vlcVersion: String?, results: List<ProbeResult>, failure: String?) {
    val md = buildString {
        appendLine("### libVLC probe — $os")
        appendLine()
        appendLine("libVLC: ${vlcVersion ?: "not loaded"}${failure?.let { " · **FAIL: $it**" } ?: " · **PASS**"}")
        appendLine()
        if (results.isNotEmpty()) {
            appendLine("| Stream | First frame | Decoded fps | Resolution | Audio tracks |")
            appendLine("|---|---|---|---|---|")
            results.forEach {
                appendLine("| ${it.label} | ${it.firstFrameMs?.let { ms -> "$ms ms" } ?: "—"} | " +
                    (when {
                    it.error -> "error"
                    it.firstFrameMs == null -> "no video"
                    else -> "%.1f".format(it.fps)
                }) + " | ${it.resolution} | ${it.audioTracks} |")
            }
        }
    }
    println(md)
    System.getenv("GITHUB_STEP_SUMMARY")?.let { File(it).appendText(md + "\n") }
}
