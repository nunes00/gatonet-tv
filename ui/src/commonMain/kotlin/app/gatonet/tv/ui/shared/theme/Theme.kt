package app.gatonet.tv.ui.shared.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** The theme's main colour roles (same names as the Material colour scheme they map to on Android). */
@Immutable
class GatoNetPalette(
    val primary: Color,
    val onPrimary: Color,
    val background: Color,
    val onBackground: Color,
    val surface: Color,
    val onSurface: Color,
    val surfaceVariant: Color,
)

// Sober graphite theme (ref: TiviMate-style mockup): neutral dark greys,
// blue accent for focus and the current programme, light text.
internal val DarkPalette = GatoNetPalette(
    primary = Color(0xFF2176E0),
    onPrimary = Color(0xFFFFFFFF),
    background = Color(0xFF0E0E10),
    onBackground = Color(0xFFEDEEF0),
    surface = Color(0xFF17181B),
    onSurface = Color(0xFFEDEEF0),
    surfaceVariant = Color(0xFF1E1F23),
)

private val LocalPalette = staticCompositionLocalOf { DarkPalette }

/** Theme of every screen. On Android it also sets up TV Material with the same colours. */
@Composable
fun GatoNetTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalPalette provides DarkPalette) {
        PlatformTheme(DarkPalette, content)
    }
}

/** Reads the current theme: `GatoNetTheme.colors.primary`. */
object GatoNetTheme {
    val colors: GatoNetPalette
        @Composable @ReadOnlyComposable
        get() = LocalPalette.current
}

/** Platform design system under the theme (TV Material on Android). */
@Composable
internal expect fun PlatformTheme(palette: GatoNetPalette, content: @Composable () -> Unit)

/** Extra colour tokens not covered by the palette. */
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
