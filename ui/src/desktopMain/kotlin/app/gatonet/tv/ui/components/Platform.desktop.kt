package app.gatonet.tv.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.painter.Painter
import app.gatonet.tv.ui.shared.theme.GatoNetTheme
import java.util.Locale

// Desktop: Back comes from Escape/mouse in the desktop app's own key handling (step 4).
@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) = Unit

// Desktop: screensaver inhibition is the desktop app's job (step 4).
@Composable
actual fun KeepScreenOn(enabled: Boolean) = Unit

@Composable
@ReadOnlyComposable
internal actual fun platformUiLocale(): Locale = Locale.getDefault()

// TODO(desktop, step 4): the brand drawings as Compose resources; transparent until then.
@Composable
internal actual fun brandPainter(art: BrandArt): Painter = ColorPainter(Color.Transparent)

@Composable
internal actual fun LoadingRing(compact: Boolean, modifier: Modifier) {
    val accent = GatoNetTheme.colors.primary
    val angle by rememberInfiniteTransition().animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1000, easing = LinearEasing), RepeatMode.Restart),
    )
    Canvas(modifier) {
        val stroke = Stroke(width = size.minDimension * 0.06f, cap = StrokeCap.Round)
        drawCircle(Color.White.copy(alpha = 0.15f), style = stroke)
        rotate(angle) { drawArc(accent, -90f, 90f, useCenter = false, style = stroke) }
    }
}
