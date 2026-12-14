package app.gatonet.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.gatonet.tv.core.model.ChannelQueries
import app.gatonet.tv.core.model.EpgIndex
import app.gatonet.tv.core.model.ParsedChannel
import app.gatonet.tv.ui.guide.GUIDE_LIST_TAG
import app.gatonet.tv.ui.guide.GuideFilters
import app.gatonet.tv.ui.guide.GuideScreen
import app.gatonet.tv.ui.shared.theme.GatoNetTheme
import kotlin.test.Test
import kotlin.test.assertEquals

// Reported on the M1: after a search, a double click on the guide opened the channel focused
// before the search (1001 Noites) instead of the one playing in the preview (a Globo channel).
@OptIn(ExperimentalTestApi::class)
class PreviewDoubleClickTest {
    private val all = listOf("1001 Noites", "AgroCanal", "Globo News", "Globo SP").map {
        ParsedChannel(name = it, streamUrl = "https://example.test/${it.replace(' ', '_')}.m3u8")
    }

    private fun withGuide(test: androidx.compose.ui.test.ComposeUiTest.(watched: () -> String?) -> Unit) = runComposeUiTest {
        var watched: String? = null
        var filters by mutableStateOf(GuideFilters())
        setContent {
            GatoNetTheme {
                // Same wiring as MainScreen: the filtered list, and the focus back on top on a new filter.
                var focusedIndex by remember { mutableIntStateOf(0) }
                val channels = remember(filters) { ChannelQueries.guide(all, emptySet(), false, null, filters.query) }
                LaunchedEffect(filters) { focusedIndex = 0 }
                GuideScreen(
                    state = ChannelsUiState.Success(all),
                    channels = channels,
                    filters = filters,
                    onFiltersChange = { filters = it },
                    onPickCategory = {},
                    onOpenSettings = {},
                    epg = EpgIndex.EMPTY,
                    notice = null,
                    now = 0L,
                    favorites = emptySet(),
                    focusedIndex = focusedIndex,
                    onFocusedIndexChange = { focusedIndex = it },
                    cursor = null,
                    onCursorChange = {},
                    onWatch = { watched = it.channel.name },
                    onToggleFavorite = {},
                    onReload = {},
                    guideFocus = remember { FocusRequester() },
                    searchFocus = remember { FocusRequester() },
                    modifier = Modifier.fillMaxSize(),
                    preview = { Box(Modifier.size(224.dp, 126.dp).background(Color.Black).testTag("preview")) },
                )
            }
        }
        waitForIdle()
        // As the user does it: click the search and type.
        onNode(hasSetTextAction()).performMouseInput { click(center) }
        waitForIdle()
        onNode(hasSetTextAction()).performTextInput("globo")
        waitForIdle()
        test { watched }
    }

    @Test
    fun doubleClickOnThePreviewWatchesTheFilteredChannel() = withGuide { watched ->
        onNodeWithTag("preview").performMouseInput { doubleClick() }
        waitForIdle()
        assertEquals("Globo News", watched())
    }

    // The case seen in the log: the list's click handler still saw the 4 channels from before the search.
    @Test
    fun doubleClickOnTheFocusedRowWatchesTheFilteredChannel() = withGuide { watched ->
        onNodeWithTag(GUIDE_LIST_TAG).performMouseInput { doubleClick(Offset(400f, 20f)) } // the focused panel
        waitForIdle()
        assertEquals("Globo News", watched())
    }

    @Test
    fun clickOnAnotherRowSelectsItInTheFilteredList() = withGuide { watched ->
        // Rows are 44dp; the focused panel (150dp) is on top, so the next row starts at 150dp.
        onNodeWithTag(GUIDE_LIST_TAG).performMouseInput { doubleClick(Offset(400f, with(density) { 170.dp.toPx() })) }
        waitForIdle()
        assertEquals("Globo SP", watched())
    }
}
