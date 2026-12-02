package app.gatonet.tv.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme

// Sober graphite theme (ref: TiviMate-style mockup): neutral dark greys,
// blue accent for focus and the current programme, light text.
private val DarkColors = darkColorScheme(
    primary = Color(0xFF2176E0),
    onPrimary = Color(0xFFFFFFFF),
    background = Color(0xFF0E0E10),
    onBackground = Color(0xFFEDEEF0),
    surface = Color(0xFF17181B),
    onSurface = Color(0xFFEDEEF0),
    surfaceVariant = Color(0xFF1E1F23),
)

@Composable
fun GatoNetTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        content = content,
    )
}

/** Extra colour tokens not covered by the TV Material colour scheme. */
object GatoNetColors {
    /** Secondary text (subtitles, hints, counters). */
    val Muted = Color(0xFF9A9CA3)

    /** 1dp separators between list rows. */
    val Hairline = Color(0xFF2A2B30)

    /** Dimmer text for "no data" states (e.g. channels without EPG). */
    val Dim = Color(0xFF6E7078)

    /** Guide: programme block, the block on air, and the focused channel's panel. */
    val Block = Color(0xFF18191D)
    val BlockLive = Color(0xFF1C2230)
    val Panel = Color(0xFF15171B)

    /** Guide ruler band behind the hour labels. */
    val Ruler = Color(0xFF121316)
}
