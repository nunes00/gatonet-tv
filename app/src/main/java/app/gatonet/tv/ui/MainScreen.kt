package app.gatonet.tv.ui

import app.gatonet.tv.ui.shared.resources.Res
import app.gatonet.tv.ui.shared.resources.sources_title_first_run
import app.gatonet.tv.ui.shared.resources.sources_title_settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.tv.material3.MaterialTheme
import app.gatonet.tv.core.model.ChannelQueries
import app.gatonet.tv.core.model.ParsedChannel
import app.gatonet.tv.ui.categories.CategoryPanel
import app.gatonet.tv.ui.components.ExitDialog
import app.gatonet.tv.ui.components.KeepScreenOn
import app.gatonet.tv.ui.components.rememberCurrentTimeMillis
import app.gatonet.tv.ui.components.requestFocusAfterLayout
import app.gatonet.tv.ui.guide.FloatingPreview
import app.gatonet.tv.ui.guide.GuideFilters
import app.gatonet.tv.ui.guide.GuideScreen
import app.gatonet.tv.ui.player.FullscreenPlayer
import app.gatonet.tv.core.player.keepsScreenOn
import app.gatonet.tv.ui.player.rememberPlayerController
import app.gatonet.tv.ui.settings.SourcesForm
import app.gatonet.tv.core.epg.GuideNotice
import app.gatonet.tv.core.model.AppLanguage
import kotlinx.coroutines.delay

/** Preview waits this long after focus settles before tuning (avoids thrash while scrolling). */
private const val PREVIEW_DEBOUNCE_MS = 800L

private enum class Screen { GUIDE, SETTINGS }

/**
 * Root screen: the guide (top bar + timeline list + floating preview), settings, and the
 * fullscreen player on top. Voltar: list → search field; top bar → clears filters, then "Sair?";
 * settings → guide.
 */
@Composable
fun MainScreen(
    onExitApp: () -> Unit,
    language: AppLanguage = AppLanguage.SYSTEM,
    onLanguageChange: (AppLanguage) -> Unit = {},
    vm: MainViewModel = viewModel(factory = MainViewModel.Factory),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val epg by vm.epg.collectAsStateWithLifecycle()
    val epgStatus by vm.epgStatus.collectAsStateWithLifecycle()
    val saved by vm.savedUrls.collectAsStateWithLifecycle()
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val now = rememberCurrentTimeMillis() // advances every minute: now-line, progress, window
    val controller = rememberPlayerController()
    val playbackStatus by controller.status.collectAsStateWithLifecycle()
    // Watching TV is "idle" for the system (no key presses): without this the screensaver starts mid-show.
    KeepScreenOn(enabled = playbackStatus.keepsScreenOn)

    val guideFocus = remember { FocusRequester() }
    val searchFocus = remember { FocusRequester() }
    var screen by rememberSaveable { mutableStateOf(Screen.GUIDE) }
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    var focusedIndex by rememberSaveable { mutableIntStateOf(0) }
    var cursor by remember { mutableStateOf<Long?>(null) } // null = live (follows now)
    var fullscreen by remember { mutableStateOf<ParsedChannel?>(null) }
    var pickingCategory by remember { mutableStateOf(false) }
    var confirmExit by rememberSaveable { mutableStateOf(false) }
    var guideHasFocus by remember { mutableStateOf(false) }
    var refocusGuide by remember { mutableIntStateOf(0) }

    val filters = GuideFilters(query, category, favoritesOnly)

    // Every filter change (search, category, favorites, Back clearing them) goes through here: a new
    // list must start "now", not on the programme picked with ◀/▶ in the previous one. Set in the same
    // frame as the filters, so the time window never follows the old cursor.
    fun applyFilters(f: GuideFilters) {
        if (f != filters) cursor = null
        query = f.query
        category = f.category
        favoritesOnly = f.favoritesOnly
    }
    val allChannels = (state as? ChannelsUiState.Success)?.channels.orEmpty()
    // What the list shows — also the zap order in fullscreen.
    val channels = remember(allChannels, favorites, favoritesOnly, category, query) {
        ChannelQueries.guide(allChannels, favorites, favoritesOnly, category, query)
    }
    val focusedChannel = channels.getOrNull(focusedIndex)?.channel
    // Checked against the whole playlist, not the filtered view: a search must not trigger it.
    val epgNotice = remember(epgStatus, epg, allChannels) { GuideNotice.of(epgStatus, epg, allChannels) }
    val isSuccess = state is ChannelsUiState.Success

    // A new filter starts the list from the top.
    LaunchedEffect(query, category, favoritesOnly) { focusedIndex = 0 }

    // The list takes the remote when it appears, after settings, the category picker and fullscreen.
    LaunchedEffect(screen, isSuccess, refocusGuide) {
        if (screen == Screen.GUIDE && isSuccess) guideFocus.requestFocusAfterLayout()
    }

    // Only the guide shows the preview; in settings the player must stop (audio + bandwidth).
    val previewVisible = isSuccess && screen == Screen.GUIDE

    // Fullscreen tunes immediately; the preview is debounced.
    LaunchedEffect(fullscreen, focusedChannel, previewVisible) {
        val target = fullscreen ?: focusedChannel?.takeIf { previewVisible }
        if (target == null) {
            controller.stop()
            return@LaunchedEffect
        }
        if (fullscreen == null) delay(PREVIEW_DEBOUNCE_MS)
        controller.play(target)
    }

    // The fullscreen player registers its own BackHandler later, so it wins while visible.
    BackHandler(enabled = fullscreen == null) {
        when {
            screen == Screen.SETTINGS -> screen = Screen.GUIDE
            guideHasFocus -> runCatching { searchFocus.requestFocus() }
            state is ChannelsUiState.NeedsUrl -> confirmExit = true
            filters.isActive -> applyFilters(GuideFilters())
            else -> confirmExit = true
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        when {
            state is ChannelsUiState.NeedsUrl -> SourcesForm(
                title = stringResource(Res.string.sources_title_first_run),
                initialM3u = saved.m3u ?: MainViewModel.SUGGESTED_URL,
                initialEpg = saved.epg ?: MainViewModel.DEFAULT_EPG_URL,
                onSubmit = vm::saveUrls,
                language = language,
                onLanguageChange = onLanguageChange,
            )

            screen == Screen.SETTINGS -> SourcesForm(
                title = stringResource(Res.string.sources_title_settings),
                initialM3u = saved.m3u ?: MainViewModel.SUGGESTED_URL,
                initialEpg = saved.epg ?: MainViewModel.DEFAULT_EPG_URL,
                onSubmit = { m3u, epgUrl -> vm.saveUrls(m3u, epgUrl); screen = Screen.GUIDE },
                onReload = vm::reload,
                language = language,
                onLanguageChange = onLanguageChange,
            )

            else -> GuideScreen(
                state = state,
                channels = channels,
                filters = filters,
                onFiltersChange = ::applyFilters,
                onPickCategory = { pickingCategory = true },
                onOpenSettings = { screen = Screen.SETTINGS },
                epg = epg,
                notice = epgNotice,
                now = now,
                favorites = favorites,
                focusedIndex = focusedIndex,
                onFocusedIndexChange = { focusedIndex = it },
                cursor = cursor,
                onCursorChange = { cursor = it },
                onWatch = { fullscreen = it.channel },
                onToggleFavorite = { vm.toggleFavorite(it.channel) },
                onReload = vm::reload,
                guideFocus = guideFocus,
                searchFocus = searchFocus,
                onGuideFocusChange = { guideHasFocus = it },
                modifier = Modifier.fillMaxSize(),
                preview = { FloatingPreview(controller, showVideo = fullscreen == null) },
            )
        }

        if (pickingCategory) {
            Dialog(onDismissRequest = { pickingCategory = false }) {
                CategoryPanel(
                    channels = allChannels,
                    selected = category,
                    onPick = { picked ->
                        applyFilters(filters.copy(category = picked))
                        pickingCategory = false
                        refocusGuide++
                    },
                    modifier = Modifier
                        .size(width = 460.dp, height = 420.dp)
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(24.dp),
                )
            }
        }

        if (confirmExit) {
            ExitDialog(onConfirm = onExitApp, onDismiss = { confirmExit = false })
        }

        fullscreen?.let { ch ->
            FullscreenPlayer(
                controller = controller,
                channel = ch,
                number = channels.firstOrNull { it.channel == ch }?.number,
                epg = epg,
                onZap = { delta ->
                    ChannelQueries.neighbor(channels, ch, delta)?.let { next ->
                        fullscreen = next.channel
                        focusedIndex = channels.indexOf(next)
                    }
                },
                onExit = {
                    // Back to the list, focused on the channel that was being watched.
                    channels.indexOfFirst { it.channel == ch }.takeIf { it >= 0 }?.let { focusedIndex = it }
                    fullscreen = null
                    refocusGuide++
                },
            )
        }
    }
}
