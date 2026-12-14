package spike

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import app.gatonet.tv.core.model.ParsedChannel
import app.gatonet.tv.core.playlist.M3uParser
import java.io.File
import java.net.URI
import kotlin.system.exitProcess
import kotlinx.coroutines.delay

private val Accent = Color(0xFF2176E0)
private val Graphite = Color(0xFF0E0E10)

/**
 * Spike: can libVLC video live inside a Compose Desktop window with Compose drawn over it?
 *
 * Args: <playlist url or file> [--auto] [--only=GloboNews,AgroCanal,...]
 * Keys: ▲▼ zap · G guide (video as PiP) / fullscreen · F window fullscreen · Esc quit.
 * --auto runs a scripted pass (zaps and mode switches) and prints stats, then quits.
 */
fun main(args: Array<String>) {
    val source = args.firstOrNull { !it.startsWith("--") }
        ?: "https://iptv-org.github.io/iptv/countries/br.m3u"
    val auto = "--auto" in args
    val soak = args.firstOrNull { it.startsWith("--soak=") }?.removePrefix("--soak=")?.toLong()
    val only = args.firstOrNull { it.startsWith("--only=") }?.removePrefix("--only=")?.split(',')

    val text = if (source.startsWith("http")) URI(source).toURL().readText() else File(source).readText()
    val all = M3uParser.parse(text).channels
    val channels = if (only == null) all else only.mapNotNull { id ->
        all.firstOrNull { it.tvgId?.startsWith("$id.", ignoreCase = true) == true }
    }
    println("spike: ${all.size} channels parsed by the app's M3uParser; zapping over ${channels.size}")
    require(channels.isNotEmpty()) { "no channels" }

    val player = VlcVideoPlayer()
    startStatsPrinter(player)

    application {
        val windowState = rememberWindowState(width = 1280.dp, height = 760.dp)
        var index by remember { mutableIntStateOf(0) }
        var guide by remember { mutableStateOf(false) }
        val channel = channels[index]
        LaunchedEffect(index) { player.play(channel) }

        fun zap(delta: Int) { index = (index + delta).mod(channels.size) }

        if (soak != null) LaunchedEffect(Unit) {
            // Soak: zap every 30 s, alternate fullscreen/PiP every minute, quit after N seconds.
            var elapsed = 0L
            while (elapsed < soak) {
                delay(30_000); elapsed += 30
                zap(+1); if (elapsed % 60 == 0L) guide = !guide
            }
            player.release(); exitProcess(0)
        }
        if (auto) LaunchedEffect(Unit) {
            // Scripted pass: 20 s fullscreen, guide/PiP 10 s, zap twice, back to fullscreen 10 s.
            delay(20_000); guide = true
            delay(10_000); zap(+1)
            delay(10_000); zap(+1); guide = false
            delay(12_000)
            player.release(); exitProcess(0)
        }

        Window(
            onCloseRequest = { player.release(); exitApplication() },
            state = windowState,
            title = "GatoNet TV — desktop spike",
        ) {
            val focus = remember { FocusRequester() }
            LaunchedEffect(Unit) { focus.requestFocus() }
            Box(
                Modifier.fillMaxSize().background(Graphite)
                    .focusRequester(focus).focusable()
                    .onPreviewKeyEvent { e ->
                        if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        when (e.key) {
                            Key.DirectionUp -> zap(-1)
                            Key.DirectionDown -> zap(+1)
                            Key.G -> guide = !guide
                            Key.F -> windowState.placement =
                                if (windowState.placement == WindowPlacement.Fullscreen) WindowPlacement.Floating
                                else WindowPlacement.Fullscreen
                            Key.Escape -> { player.release(); exitApplication() }
                            else -> return@onPreviewKeyEvent false
                        }
                        true
                    },
            ) {
                if (guide) GuideMock(channels, index, player) else FullscreenMode(channel, index, player)
                StatsHud(player, Modifier.align(Alignment.TopEnd).padding(12.dp))
            }
        }
    }
}

@Composable
private fun FullscreenMode(channel: ParsedChannel, index: Int, player: VlcVideoPlayer) {
    Box(Modifier.fillMaxSize()) {
        VideoView(player, Modifier.fillMaxSize())
        StatusOverlay(player, Modifier.align(Alignment.Center))
        // Info bar drawn by Compose over the video: the thing a heavyweight video panel can't do.
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(24.dp)
                .background(Color(0xCC16161A), RoundedCornerShape(12.dp)).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                "%03d".format(index + 1), color = Color.White, fontWeight = FontWeight.Bold,
                modifier = Modifier.background(Accent, RoundedCornerShape(6.dp)).padding(8.dp, 4.dp),
            )
            Column {
                Text(channel.name, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Text(channel.groupTitle ?: "", color = Color(0xFFB0B0B8), fontSize = 14.sp)
            }
        }
    }
}

/** Main-guide stand-in: a list drawn by Compose with the video as a 224×126 PiP in the corner. */
@Composable
private fun GuideMock(channels: List<ParsedChannel>, index: Int, player: VlcVideoPlayer) {
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(24.dp)) {
            val first = (index - 3).coerceAtLeast(0)
            channels.subList(first, minOf(channels.size, first + 12)).forEachIndexed { i, ch ->
                val focused = first + i == index
                Row(
                    Modifier.fillMaxWidth().height(48.dp).padding(vertical = 2.dp)
                        .background(if (focused) Color(0xFF23232A) else Color(0xFF16161A), RoundedCornerShape(6.dp))
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("%03d  ${ch.name}".format(first + i + 1), color = Color.White)
                }
            }
        }
        Box(
            Modifier.align(Alignment.BottomEnd).padding(24.dp).size(224.dp, 126.dp)
                .border(2.dp, Accent, RoundedCornerShape(8.dp)).background(Color.Black),
        ) {
            VideoView(player, Modifier.fillMaxSize())
            StatusOverlay(player, Modifier.align(Alignment.Center).size(40.dp))
        }
    }
}

/** The spinning ring from the Android app, redrawn in Compose (no AnimatedVectorDrawable here). */
@Composable
private fun StatusOverlay(player: VlcVideoPlayer, modifier: Modifier = Modifier) {
    val status by player.status
    when (status) {
        Status.LOADING, Status.BUFFERING -> {
            val angle by rememberInfiniteTransition().animateFloat(
                0f, 360f, infiniteRepeatable(tween(1000, easing = LinearEasing), RepeatMode.Restart),
            )
            Canvas(modifier.size(72.dp)) {
                rotate(angle) {
                    drawArc(Accent, 0f, 270f, false, style = Stroke(6.dp.toPx(), cap = StrokeCap.Round))
                }
            }
        }
        Status.ERROR -> Text(
            "Channel unavailable", color = Color.White,
            modifier = modifier.background(Color(0xCC16161A), RoundedCornerShape(8.dp)).padding(16.dp),
        )
        else -> Unit
    }
}

@Composable
private fun StatsHud(player: VlcVideoPlayer, modifier: Modifier) {
    var line by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        var frames = 0
        var start = System.nanoTime()
        var lastDecoded = player.decodedFrames.get()
        var lastShown = shownFrames.get()
        while (true) {
            withFrameNanos { }
            frames++
            val now = System.nanoTime()
            if (now - start >= 1_000_000_000L) {
                val secs = (now - start) / 1e9
                val decoded = player.decodedFrames.get()
                val shown = shownFrames.get()
                line = "ui %.0f fps · video %.0f fps · shown %.0f fps · %s".format(
                    frames / secs, (decoded - lastDecoded) / secs, (shown - lastShown) / secs, player.status.value,
                )
                uiFps = frames / secs
                frames = 0; start = now; lastDecoded = decoded; lastShown = shown
            }
        }
    }
    Text(line, color = Color.White, fontSize = 12.sp,
        modifier = modifier.background(Color(0x99000000), RoundedCornerShape(4.dp)).padding(6.dp))
}

@Volatile private var uiFps = 0.0

/** Prints one stats line every 2 s to stdout (for the scripted run). */
private fun startStatsPrinter(player: VlcVideoPlayer) {
    Thread {
        var lastDecoded = 0L
        var lastShown = 0L
        val rt = Runtime.getRuntime()
        var t = 0
        while (true) {
            Thread.sleep(2000); t += 2
            val d = player.decodedFrames.get()
            val s = shownFrames.get()
            val heapMb = (rt.totalMemory() - rt.freeMemory()) / 1_048_576
            println("t=%3ds status=%-9s video=%4.1f fps shown=%4.1f fps ui=%4.1f fps heap=%d MB %s".format(
                t, player.status.value, (d - lastDecoded) / 2.0, (s - lastShown) / 2.0, uiFps, heapMb, player.resolution,
            ))
            lastDecoded = d; lastShown = s
        }
    }.apply { isDaemon = true }.start()
}
