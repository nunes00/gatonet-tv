package app.gatonet.tv.ui.guide

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import app.gatonet.tv.R
import app.gatonet.tv.core.epg.GuideNotice
import app.gatonet.tv.core.model.EpgIndex
import app.gatonet.tv.core.model.NumberedChannel
import app.gatonet.tv.ui.ChannelsUiState
import app.gatonet.tv.ui.LoadError
import app.gatonet.tv.ui.components.BrandMessage
import app.gatonet.tv.ui.components.PrimaryButton
import app.gatonet.tv.ui.theme.GatoNetColors

/** Filters typed or picked in the top bar. */
data class GuideFilters(val query: String = "", val category: String? = null, val favoritesOnly: Boolean = false) {
    val isActive: Boolean get() = query.isNotBlank() || category != null || favoritesOnly
}

/**
 * Main screen body without the sidebar: top bar + unified timeline list + floating preview
 * ([preview] is drawn over the list's bottom-right corner).
 */
@Composable
fun GuideScreen(
    state: ChannelsUiState,
    channels: List<NumberedChannel>,
    filters: GuideFilters,
    onFiltersChange: (GuideFilters) -> Unit,
    onPickCategory: () -> Unit,
    onOpenSettings: () -> Unit,
    epg: EpgIndex,
    notice: GuideNotice?,
    now: Long,
    favorites: Set<String>,
    focusedIndex: Int,
    onFocusedIndexChange: (Int) -> Unit,
    cursor: Long?,
    onCursorChange: (Long?) -> Unit,
    onWatch: (NumberedChannel) -> Unit,
    onToggleFavorite: (NumberedChannel) -> Unit,
    onReload: () -> Unit,
    guideFocus: FocusRequester,
    searchFocus: FocusRequester,
    modifier: Modifier = Modifier,
    onGuideFocusChange: (Boolean) -> Unit = {},
    preview: @Composable () -> Unit = {},
) {
    Column(modifier = modifier) {
        GuideToolbar(
            query = filters.query,
            onQueryChange = { onFiltersChange(filters.copy(query = it)) },
            category = filters.category,
            onPickCategory = onPickCategory,
            favoritesOnly = filters.favoritesOnly,
            onToggleFavorites = { onFiltersChange(filters.copy(favoritesOnly = !filters.favoritesOnly)) },
            onOpenSettings = onOpenSettings,
            now = now,
            searchFocus = searchFocus,
        )
        if (notice != null && state is ChannelsUiState.Success) GuideNoticeBar(notice)
        if (filters.favoritesOnly && channels.isNotEmpty()) {
            // How to add/remove favorites — shown on the favorites filter only.
            Text(
                stringResource(R.string.favorites_hint),
                color = GatoNetColors.Muted,
                fontSize = 12.sp,
                modifier = Modifier.padding(start = 28.dp, bottom = 6.dp),
            )
        }
        Box(Modifier.fillMaxWidth().weight(1f)) {
            when (state) {
                ChannelsUiState.Loading -> BrandMessage(
                    title = stringResource(R.string.channels_loading),
                    detail = stringResource(R.string.channels_loading_detail),
                    expressive = false,
                )
                ChannelsUiState.NeedsUrl -> Unit
                is ChannelsUiState.Error -> ErrorBlock(state.error, onReload)
                is ChannelsUiState.Success -> {
                    GuideList(
                        channels = channels,
                        epg = epg,
                        now = now,
                        favorites = favorites,
                        focusedIndex = focusedIndex,
                        onFocusedIndexChange = onFocusedIndexChange,
                        cursor = cursor,
                        onCursorChange = onCursorChange,
                        resetKey = filters,
                        onWatch = onWatch,
                        onToggleFavorite = onToggleFavorite,
                        onExitTop = { runCatching { searchFocus.requestFocus() } },
                        focusRequester = guideFocus,
                        onFocusChange = onGuideFocusChange,
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (channels.isEmpty()) {
                        val (title, detail) = when {
                            filters.favoritesOnly -> R.string.favorites_empty to R.string.favorites_empty_detail
                            filters.query.isNotBlank() -> R.string.search_empty to R.string.search_empty_detail
                            else -> R.string.category_empty to R.string.category_empty_detail
                        }
                        BrandMessage(title = stringResource(title), detail = stringResource(detail))
                    } else {
                        Box(Modifier.align(Alignment.BottomEnd).padding(end = 28.dp, bottom = 24.dp)) { preview() }
                    }
                }
            }
        }
    }
}

@Composable
private fun ErrorBlock(error: LoadError, onReload: () -> Unit) {
    val detail = when (error) {
        LoadError.EmptyPlaylist -> stringResource(R.string.error_playlist_empty)
        is LoadError.Network -> error.detail ?: stringResource(R.string.error_unknown)
    }
    Column(Modifier.padding(horizontal = 28.dp, vertical = 24.dp)) {
        Text(
            stringResource(R.string.error_playlist_title),
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.height(4.dp))
        Text(detail, color = GatoNetColors.Muted, fontSize = 13.sp)
        Spacer(Modifier.height(12.dp))
        PrimaryButton(stringResource(R.string.action_retry), onClick = onReload)
    }
}
