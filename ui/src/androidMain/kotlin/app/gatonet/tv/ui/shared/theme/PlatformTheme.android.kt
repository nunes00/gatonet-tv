package app.gatonet.tv.ui.shared.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme

@Composable
internal actual fun PlatformTheme(palette: GatoNetPalette, content: @Composable () -> Unit) {
    val colorScheme = remember(palette) {
        darkColorScheme(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            background = palette.background,
            onBackground = palette.onBackground,
            surface = palette.surface,
            onSurface = palette.onSurface,
            surfaceVariant = palette.surfaceVariant,
        )
    }
    MaterialTheme(colorScheme = colorScheme, content = content)
}
