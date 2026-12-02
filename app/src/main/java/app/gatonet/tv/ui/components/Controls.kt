package app.gatonet.tv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusProperties
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import app.gatonet.tv.R
import app.gatonet.tv.ui.theme.GatoNetColors
import coil3.compose.AsyncImage

/** Focusable flat button; [primary] picks the accent-tinted style. */
@Composable
fun PrimaryButton(
    label: String,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
    focusRequester: FocusRequester? = null,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val bg = when {
        focused -> MaterialTheme.colorScheme.primary
        primary -> MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    Box(
        modifier = modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .background(bg)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center, // matters when a row stretches buttons to one height
    ) {
        Text(
            label,
            color = if (focused) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

/**
 * Single-line text input with a TV focus highlight, optional leading icon and placeholder.
 * With [keyboardOnFocus] = false the field can be focused without popping up the TV keyboard
 * (e.g. Voltar jumping to the search); OK then opens it.
 */
@Composable
fun TvTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    fontSize: TextUnit = 15.sp,
    keyboardOnFocus: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    val fieldFocused by interaction.collectIsFocusedAsState()
    val outerInteraction = remember { MutableInteractionSource() }
    val outerFocused by outerInteraction.collectIsFocusedAsState()
    val focused = fieldFocused || outerFocused
    val focusManager = LocalFocusManager.current
    var editing by remember { mutableStateOf(keyboardOnFocus) }
    val fieldFocus = remember { FocusRequester() }
    LaunchedEffect(editing) { if (editing && !keyboardOnFocus) fieldFocus.requestFocusAfterLayout() }
    Row(
        modifier = modifier
            .then(
                if (keyboardOnFocus) Modifier
                else Modifier
                    .onFocusChanged { if (!it.hasFocus) editing = false }
                    .clickable(interactionSource = outerInteraction, indication = null) { editing = true },
            )
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .background(if (focused) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else Color.Transparent)
            // A single-line field swallows Up/Down (cursor moves), trapping a D-pad user inside it.
            // On TV they must move focus to the neighbouring control instead.
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionDown -> focusManager.moveFocus(FocusDirection.Down)
                    Key.DirectionUp -> focusManager.moveFocus(FocusDirection.Up)
                    else -> false
                }
            }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            Icon(
                leadingIcon,
                contentDescription = null,
                tint = if (focused) MaterialTheme.colorScheme.primary else GatoNetColors.Muted,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
        }
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) Text(placeholder, color = GatoNetColors.Muted, fontSize = fontSize)
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                // The keyboard's ✓ closes it and moves on, like pressing Down.
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focusManager.moveFocus(FocusDirection.Down) }),
                textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = fontSize),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                interactionSource = interaction,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(fieldFocus)
                    .focusProperties { canFocus = editing },
            )
        }
    }
}

/** Round channel logo (Coil); a neutral disc when the playlist has none. */
@Composable
fun ChannelLogo(url: String?, modifier: Modifier = Modifier) {
    val base = modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)
    if (url.isNullOrBlank()) {
        Box(modifier = base)
    } else {
        AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = base)
    }
}

/** 1dp row separator. */
@Composable
fun HairlineDivider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(GatoNetColors.Hairline))
}

/** Three-digit channel number as shown in lists ("007"). */
fun formatChannelNumber(number: Int): String = number.toString().padStart(3, '0')

/**
 * Requests focus once the next frame is laid out. Lazy list items are composed during
 * measure, so a request made straight from a LaunchedEffect can run before the target
 * exists and silently fail.
 */
suspend fun FocusRequester.requestFocusAfterLayout() {
    withFrameNanos { }
    runCatching { requestFocus() }
}

/**
 * Wall-clock time that recomposes on every [tickMs] boundary (default: each minute), so "now"
 * markers — the EPG now-line, "Agora ·" labels, progress bars — advance on their own.
 */
@Composable
fun rememberCurrentTimeMillis(tickMs: Long = 60_000L): Long {
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            val current = System.currentTimeMillis()
            kotlinx.coroutines.delay(tickMs - current % tickMs)
            value = System.currentTimeMillis()
        }
    }
    return now
}

/**
 * Keeps the display on while [enabled] (FLAG_KEEP_SCREEN_ON through the host view), and releases it
 * when disabled or when this leaves the composition.
 */
@Composable
fun KeepScreenOn(enabled: Boolean) {
    val view = androidx.compose.ui.platform.LocalView.current
    androidx.compose.runtime.DisposableEffect(view, enabled) {
        view.keepScreenOn = enabled
        onDispose { view.keepScreenOn = false }
    }
}
