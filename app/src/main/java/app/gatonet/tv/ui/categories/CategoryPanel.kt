package app.gatonet.tv.ui.categories

import app.gatonet.tv.ui.shared.resources.Res
import app.gatonet.tv.ui.shared.resources.category_all
import app.gatonet.tv.ui.shared.resources.nav_categories
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import app.gatonet.tv.ui.components.requestFocusAfterLayout
import app.gatonet.tv.core.model.ChannelQueries
import app.gatonet.tv.core.model.ParsedChannel
import app.gatonet.tv.ui.components.HairlineDivider
import app.gatonet.tv.ui.theme.GatoNetColors

/** Category picker (group-title with counts). `null` = all channels. */
@Composable
fun CategoryPanel(
    channels: List<ParsedChannel>,
    selected: String?,
    onPick: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val categories = remember(channels) { ChannelQueries.categoryCounts(channels) }
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(categories.size) { firstFocus.requestFocusAfterLayout() }

    Column(modifier = modifier) {
        Text(
            stringResource(Res.string.nav_categories),
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(12.dp))
        LazyColumn(modifier = Modifier.fillMaxWidth().focusGroup()) {
            item {
                CategoryRow(
                    name = stringResource(Res.string.category_all),
                    count = channels.size,
                    active = selected == null,
                    onClick = { onPick(null) },
                    modifier = Modifier.focusRequester(firstFocus),
                )
                HairlineDivider()
            }
            items(categories, key = { it.first }) { (name, count) ->
                CategoryRow(name, count, selected == name, onClick = { onPick(name) })
                HairlineDivider()
            }
        }
    }
}

@Composable
private fun CategoryRow(name: String, count: Int, active: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val fg = if (focused) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    val bg = when {
        focused -> MaterialTheme.colorScheme.primary
        active -> MaterialTheme.colorScheme.surfaceVariant
        else -> Color.Transparent
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(bg)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(name, color = fg, fontSize = 15.sp, maxLines = 1, modifier = Modifier.weight(1f))
        Text("$count", color = if (focused) MaterialTheme.colorScheme.onPrimary else GatoNetColors.Muted, fontSize = 13.sp)
    }
}
