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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.gatonet.tv.core.epg.GuideNotice
import app.gatonet.tv.core.model.EpgIndex
import app.gatonet.tv.core.model.NumberedChannel
import app.gatonet.tv.ui.ChannelsUiState
import app.gatonet.tv.ui.LoadError
import app.gatonet.tv.ui.components.BrandMessage
import app.gatonet.tv.ui.components.PrimaryButton
import app.gatonet.tv.ui.components.mouseInput
import app.gatonet.tv.ui.shared.components.Text
import app.gatonet.tv.ui.shared.resources.Res
import app.gatonet.tv.ui.shared.resources.action_retry
import app.gatonet.tv.ui.shared.resources.category_empty
import app.gatonet.tv.ui.shared.resources.category_empty_detail
import app.gatonet.tv.ui.shared.resources.channels_loading
import app.gatonet.tv.ui.shared.resources.channels_loading_detail
import app.gatonet.tv.ui.shared.resources.error_playlist_empty
import app.gatonet.tv.ui.shared.resources.error_playlist_title
import app.gatonet.tv.ui.shared.resources.error_unknown
import app.gatonet.tv.ui.shared.resources.favorites_empty
import app.gatonet.tv.ui.shared.resources.favorites_empty_detail
import app.gatonet.tv.ui.shared.resources.favorites_hint
import app.gatonet.tv.ui.shared.resources.search_empty
import app.gatonet.tv.ui.shared.resources.search_empty_detail
import app.gatonet.tv.ui.shared.theme.GatoNetColors
import app.gatonet.tv.ui.shared.theme.GatoNetTheme
import org.jetbrains.compose.resources.stringResource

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
                stringResource(Res.string.favorites_hint),
                color = GatoNetColors.Muted,
                fontSize = 12.sp,
                modifier = Modifier.padding(start = 28.dp, bottom = 6.dp),
            )
        }
        Box(Modifier.fillMaxWidth().weight(1f)) {
            when (state) {
                ChannelsUiState.Loading -> BrandMessage(
                    title = stringResource(Res.string.channels_loading),
                    detail = stringResource(Res.string.channels_loading_detail),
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
                            filters.favoritesOnly -> Res.string.favorites_empty to Res.string.favorites_empty_detail
                            filters.query.isNotBlank() -> Res.string.search_empty to Res.string.search_empty_detail
                            else -> Res.string.category_empty to Res.string.category_empty_detail
                        }
                        BrandMessage(title = stringResource(title), detail = stringResource(detail))
                    } else {
                        // Mouse (desktop): a double click on the video opens it fullscreen, like OK; a single
                        // click only gives the keys back to the guide (the row behind it doesn't react).
                        Box(
                            Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 28.dp, bottom = 24.dp)
                                .mouseInput(
                                    onClick = { runCatching { guideFocus.requestFocus() } },
                                    onDoubleClick = {
                                        channels.getOrNull(focusedIndex.coerceIn(0, channels.size - 1))?.let(onWatch)
                                    },
                                ),
                        ) { preview() }
                    }
                }
            }
        }
    }
}

@Composable
private fun ErrorBlock(error: LoadError, onReload: () -> Unit) {
    val detail = when (error) {
        LoadError.EmptyPlaylist -> stringResource(Res.string.error_playlist_empty)
        is LoadError.Network -> error.detail ?: stringResource(Res.string.error_unknown)
    }
    Column(Modifier.padding(horizontal = 28.dp, vertical = 24.dp)) {
        Text(
            stringResource(Res.string.error_playlist_title),
            color = GatoNetTheme.colors.onBackground,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.height(4.dp))
        Text(detail, color = GatoNetColors.Muted, fontSize = 13.sp)
        Spacer(Modifier.height(12.dp))
        PrimaryButton(stringResource(Res.string.action_retry), onClick = onReload)
    }
}
