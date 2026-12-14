package app.gatonet.tv.ui.components

import android.graphics.drawable.Animatable
import android.view.View
import android.widget.ImageView
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.os.ConfigurationCompat
import app.gatonet.tv.ui.shared.R
import java.util.Locale

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) = BackHandler(enabled, onBack)

// FLAG_KEEP_SCREEN_ON through the host view.
@Composable
actual fun KeepScreenOn(enabled: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, enabled) {
        view.keepScreenOn = enabled
        onDispose { view.keepScreenOn = false }
    }
}

@Composable
@ReadOnlyComposable
internal actual fun platformUiLocale(): Locale =
    ConfigurationCompat.getLocales(LocalConfiguration.current)[0] ?: Locale.getDefault()

// Android vector drawables (res/drawable/brand_*.xml), drawn by the platform like before.
@Composable
internal actual fun brandPainter(art: BrandArt): Painter = painterResource(
    when (art) {
        BrandArt.Cat -> R.drawable.brand_cat
        BrandArt.CatExpressive -> R.drawable.brand_cat_expressive
        BrandArt.Wordmark -> R.drawable.brand_wordmark
    },
)

// A native AnimatedVectorDrawable (`drawable/loading_ring*.xml`) spinning on the RenderThread at 60 fps.
@Composable
internal actual fun LoadingRing(compact: Boolean, modifier: Modifier) {
    val ringRes = if (compact) R.drawable.loading_ring_small else R.drawable.loading_ring
    AndroidView(
        factory = { context ->
            ImageView(context).apply {
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                setImageResource(ringRes)
                (drawable as? Animatable)?.start()
            }
        },
        onRelease = { view -> (view.drawable as? Animatable)?.stop() },
        modifier = modifier,
    )
}

// The TV has no pointer: no modifier node at all, so the guide costs exactly what it did.
actual fun Modifier.mouseInput(
    onClick: (Offset) -> Unit,
    onSecondaryClick: (Offset) -> Unit,
    onDoubleClick: ((Offset) -> Unit)?,
    onWheel: (Int) -> Unit,
): Modifier = this

actual fun Modifier.onMousePress(onPress: () -> Unit): Modifier = this
