package app.gatonet.tv.ui.guide

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.gatonet.tv.ui.player.PlayerController
import app.gatonet.tv.ui.player.PlaybackStatusOverlay
import app.gatonet.tv.ui.player.PlayerSurface

private val PreviewShape = RoundedCornerShape(4.dp)

/**
 * Picture-in-picture preview of the focused channel, floating over the guide's bottom-right
 * corner (16:9, 224×126dp ≈ 448×252 px on a 1080p TV). Never focusable: the guide keeps the remote.
 * [showVideo] is false while fullscreen owns the player surface.
 */
@Composable
fun FloatingPreview(controller: PlayerController, showVideo: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(width = 224.dp, height = 126.dp)
            .shadow(16.dp, PreviewShape)
            .clip(PreviewShape)
            .background(Color.Black)
            .border(1.dp, Color.White.copy(alpha = 0.16f), PreviewShape),
    ) {
        if (showVideo) {
            PlayerSurface(controller = controller, modifier = Modifier.fillMaxSize())
            val status by controller.status.collectAsStateWithLifecycle()
            PlaybackStatusOverlay(status = status, compact = true)
        }
    }
}
