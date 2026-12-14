package app.gatonet.tv.ui.shared

import androidx.compose.runtime.Composable
import app.gatonet.tv.core.model.ParsedChannel

/** Proof of the shared module: common code that uses :core and a platform text component. */
@Composable
fun ChannelLabel(channel: ParsedChannel, number: Int) {
    PlatformText("%03d  %s".format(number, channel.name))
}

/** Android: tv-material3's Text (TV look unchanged); desktop: its own. */
@Composable
expect fun PlatformText(text: String)
