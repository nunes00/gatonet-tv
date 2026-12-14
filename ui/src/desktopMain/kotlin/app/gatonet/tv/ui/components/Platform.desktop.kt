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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.painter.Painter
import app.gatonet.tv.ui.shared.resources.Res
import app.gatonet.tv.ui.shared.resources.brand_cat
import app.gatonet.tv.ui.shared.resources.brand_cat_expressive
import app.gatonet.tv.ui.shared.resources.brand_wordmark
import app.gatonet.tv.ui.shared.theme.GatoNetTheme
import org.jetbrains.compose.resources.painterResource
import java.util.Locale

// Registered with DesktopBack, which the window drives from Escape / the mouse's back button.
@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
    val currentOnBack by rememberUpdatedState(onBack)
    val entry = remember { DesktopBack.Entry(enabled) { currentOnBack() } }
    SideEffect { entry.enabled = enabled }
    DisposableEffect(entry) {
        DesktopBack.add(entry)
        onDispose { DesktopBack.remove(entry) }
    }
}

@Composable
actual fun KeepScreenOn(enabled: Boolean) {
    val screen = LocalScreenAwake.current
    DisposableEffect(screen, enabled) {
        screen.keepAwake(enabled)
        onDispose { screen.keepAwake(false) }
    }
}

@Composable
@ReadOnlyComposable
internal actual fun platformUiLocale(): Locale = Locale.getDefault()

// The same generated vectors as Android's, as desktop-only Compose resources (composeResources/drawable).
@Composable
internal actual fun brandPainter(art: BrandArt): Painter = painterResource(
    when (art) {
        BrandArt.Cat -> Res.drawable.brand_cat
        BrandArt.CatExpressive -> Res.drawable.brand_cat_expressive
        BrandArt.Wordmark -> Res.drawable.brand_wordmark
    },
)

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

// PointerEvent.button (which button was pressed) is still marked experimental.
@OptIn(ExperimentalComposeUiApi::class)
actual fun Modifier.mouseInput(
    onClick: (Offset) -> Unit,
    onSecondaryClick: (Offset) -> Unit,
    onDoubleClick: ((Offset) -> Unit)?,
    onWheel: (Int) -> Unit,
): Modifier = composed {
    val click by rememberUpdatedState(onClick)
    val secondary by rememberUpdatedState(onSecondaryClick)
    val double by rememberUpdatedState(onDoubleClick)
    val wheel by rememberUpdatedState(onWheel)
    pointerInput(Unit) {
        val doubleClickMs = viewConfiguration.doubleTapTimeoutMillis
        var lastClick: Long? = null // the previous click's time, while it can still become a double
        var wheelRest = 0f // trackpads send fractions of a notch
        awaitPointerEventScope {
            var pressed: PointerButton? = null
            while (true) {
                // Initial pass: seen before the clickables below, which then ignore what we consume.
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull() ?: continue
                when (event.type) {
                    PointerEventType.Press -> {
                        pressed = event.button
                        change.consume()
                    }
                    PointerEventType.Release -> {
                        val button = pressed
                        pressed = null
                        change.consume()
                        when (button) {
                            PointerButton.Primary -> {
                                click(change.position)
                                val now = change.uptimeMillis
                                val handler = double
                                val previous = lastClick
                                if (handler != null && previous != null && now - previous <= doubleClickMs) {
                                    handler(change.position)
                                    lastClick = null
                                } else {
                                    lastClick = now
                                }
                            }
                            PointerButton.Secondary -> secondary(change.position)
                            else -> Unit
                        }
                    }
                    PointerEventType.Scroll -> {
                        wheelRest += change.scrollDelta.y
                        val notches = wheelRest.toInt()
                        if (notches != 0) {
                            wheelRest -= notches
                            wheel(notches)
                        }
                        change.consume()
                    }
                    else -> Unit
                }
            }
        }
    }
}

actual fun Modifier.onMousePress(onPress: () -> Unit): Modifier = composed {
    val press by rememberUpdatedState(onPress)
    pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.type == PointerEventType.Press) press() // not consumed: the click goes on
            }
        }
    }
}
