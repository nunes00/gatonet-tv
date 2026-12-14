package app.gatonet.tv.ui.guide

import app.gatonet.tv.ui.shared.resources.Res
import app.gatonet.tv.ui.shared.resources.category_all
import app.gatonet.tv.ui.shared.resources.guide_category
import app.gatonet.tv.ui.shared.resources.guide_search_hint
import app.gatonet.tv.ui.shared.resources.nav_favorites
import app.gatonet.tv.ui.shared.resources.nav_settings
import app.gatonet.tv.ui.components.rememberDateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import app.gatonet.tv.ui.components.BrandCat
import app.gatonet.tv.ui.components.TvTextField
import app.gatonet.tv.ui.theme.GatoNetColors
import java.text.SimpleDateFormat
import java.util.Date

private val ToolbarShape = RoundedCornerShape(4.dp)

/**
 * Top bar of the guide: brand cat, search field, category picker, favorites filter, settings and clock.
 * [searchFocus] is where Voltar / ▲ from the first channel land.
 */
@Composable
fun GuideToolbar(
    query: String,
    onQueryChange: (String) -> Unit,
    category: String?,
    onPickCategory: () -> Unit,
    favoritesOnly: Boolean,
    onToggleFavorites: () -> Unit,
    onOpenSettings: () -> Unit,
    now: Long,
    searchFocus: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val hourFmt = rememberDateFormat("HH:mm")
    val dayFmt = rememberDateFormat("EEE, dd MMM")
    Row(
        modifier = modifier.fillMaxWidth().height(64.dp).focusGroup().padding(horizontal = 28.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        BrandCat(38.dp, Modifier.padding(end = 4.dp))
        TvTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = stringResource(Res.string.guide_search_hint),
            leadingIcon = Icons.Filled.Search,
            fontSize = 14.sp,
            keyboardOnFocus = false,
            modifier = Modifier.width(260.dp).clip(ToolbarShape).focusRequester(searchFocus),
        )
        ToolbarButton(onClick = onPickCategory) { fg ->
            Text(stringResource(Res.string.guide_category), color = GatoNetColors.Muted, fontSize = 14.sp)
            Spacer(Modifier.width(6.dp))
            Text(category ?: stringResource(Res.string.category_all), color = fg, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = GatoNetColors.Muted, modifier = Modifier.size(18.dp))
        }
        ToolbarButton(onClick = onToggleFavorites, active = favoritesOnly) { fg ->
            Icon(Icons.Filled.Star, contentDescription = null, tint = if (favoritesOnly) Color(0xFFE2B340) else fg, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(Res.string.nav_favorites), color = fg, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }
        Spacer(Modifier.weight(1f))
        SettingsButton(onClick = onOpenSettings)
        Spacer(Modifier.width(6.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(hourFmt.format(Date(now)), color = MaterialTheme.colorScheme.onBackground, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Text(dayFmt.format(Date(now)), color = GatoNetColors.Muted, fontSize = 11.sp)
        }
    }
}

/** Flat toolbar control; [active] marks a filter that is on (e.g. favorites). */
@Composable
private fun ToolbarButton(
    onClick: () -> Unit,
    active: Boolean = false,
    content: @Composable (fg: Color) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val fg = if (focused) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier
            .height(44.dp)
            .clip(ToolbarShape)
            .background(if (focused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
            .then(if (active && !focused) Modifier.border(1.dp, MaterialTheme.colorScheme.primary, ToolbarShape) else Modifier)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) { content(fg) }
}

/**
 * Icon-only settings button: a 44dp square with a 26dp gear, big enough to read from the sofa
 * and to show a clear focus state (the old text glyph was too small).
 */
@Composable
private fun SettingsButton(onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val label = stringResource(Res.string.nav_settings)
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(ToolbarShape)
            .background(if (focused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Filled.Settings,
            contentDescription = null,
            tint = if (focused) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(26.dp),
        )
    }
}
