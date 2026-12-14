package app.gatonet.tv.ui.shared.theme

import androidx.compose.runtime.Composable

@Composable
internal actual fun PlatformTheme(palette: GatoNetPalette, content: @Composable () -> Unit) = content()
