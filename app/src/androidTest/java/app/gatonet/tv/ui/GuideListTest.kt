package app.gatonet.tv.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.gatonet.tv.core.epg.GuideTimeline
import app.gatonet.tv.core.model.ChannelQueries
import app.gatonet.tv.core.model.EpgIndex
import app.gatonet.tv.core.model.EpgProgramme
import app.gatonet.tv.core.model.NumberedChannel
import app.gatonet.tv.core.model.ParsedChannel
import app.gatonet.tv.ui.guide.GUIDE_FOCUS_BAR_TAG
import app.gatonet.tv.ui.guide.GUIDE_LIST_TAG
import app.gatonet.tv.ui.guide.GUIDE_PANEL_TAG
import app.gatonet.tv.ui.guide.GuideList
import app.gatonet.tv.ui.shared.resources.Res
import app.gatonet.tv.ui.shared.resources.guide_no_epg
import app.gatonet.tv.ui.shared.resources.guide_no_epg_detail
import app.gatonet.tv.ui.shared.theme.GatoNetTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class GuideListTest {

    @get:Rule val rule = createComposeRule()

    private val min = 60_000L
    private val now = GuideTimeline.floorSlot(System.currentTimeMillis()) + 10 * min // hh:10 or hh:40
    private val news = ParsedChannel("Canal Notícias", "http://s/1", tvgId = "News.br@SD")
    private val noGuide = ParsedChannel("Canal Sem Guia", "http://s/2")
    private val sport = ParsedChannel("Canal Esporte", "http://s/3", tvgId = "Sport.br")
    private val epg = EpgIndex(
        mapOf(
            "News.br" to listOf(
                EpgProgramme("News.br", "Manhã Cedo", "Programa da manhã", now - 70 * min, now - 10 * min, null),
                EpgProgramme("News.br", "Jornal Agora", "Notícias do dia", now - 10 * min, now + 20 * min, null),
                EpgProgramme("News.br", "Debate Depois", "Convidados discutem", now + 20 * min, now + 50 * min, null),
            ),
            "Sport.br" to listOf(EpgProgramme("Sport.br", "Futebol", "Rodada do campeonato", now - 30 * min, now + 60 * min, null)),
        ),
    )
    private val channels: List<NumberedChannel> = ChannelQueries.numbered(listOf(news, noGuide, sport))
    private val focus = FocusRequester()

    private var watched: String? = null
    private var exitedTop = 0

    @Before
    fun noTouchMode() {
        // TV is key-driven; in touch mode clickable nodes do not take focus.
        InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
    }

    // Hoisted like MainScreen's filters and cursor, so a test can change them from outside.
    private val filterKey = mutableIntStateOf(0)
    private val cursorState = mutableStateOf<Long?>(null)

    private fun show() {
        rule.setContent {
            var index by remember { mutableIntStateOf(0) }
            var cursor by cursorState
            GatoNetTheme {
                GuideList(
                    channels = channels,
                    epg = epg,
                    now = now,
                    favorites = emptySet(),
                    focusedIndex = index,
                    onFocusedIndexChange = { index = it },
                    cursor = cursor,
                    onCursorChange = { cursor = it },
                    resetKey = filterKey.intValue,
                    onWatch = { watched = it.channel.name },
                    onToggleFavorite = {},
                    onExitTop = { exitedTop++ },
                    focusRequester = focus,
                )
            }
        }
        rule.onNodeWithTag(GUIDE_LIST_TAG).requestFocus()
    }

    private fun press(key: Key) {
        rule.onNodeWithTag(GUIDE_LIST_TAG).performKeyInput { pressKey(key) }
        rule.waitForIdle()
    }

    @Test
    fun everyChannelIsListedAndChannelsWithoutGuideSaySo() {
        show()
        rule.onNodeWithText("Canal Sem Guia").assertIsDisplayed()
        // The row draws an empty track; the notice stays in its semantics for screen readers.
        rule.onNodeWithText(str(Res.string.guide_no_epg)).assertIsDisplayed()
        rule.onNodeWithText("Notícias do dia").assertIsDisplayed() // focused row shows the live programme
    }

    @Test
    fun rightAndLeftWalkTheProgrammesOfTheFocusedRow() {
        show()
        press(Key.DirectionRight)
        rule.onNodeWithText("Convidados discutem").assertIsDisplayed()
        press(Key.DirectionLeft)
        rule.onNodeWithText("Notícias do dia").assertIsDisplayed()
    }

    @Test
    fun downMovesTheFocusedPanelAndOkWatchesThatChannel() {
        show()
        press(Key.DirectionDown)
        press(Key.DirectionDown)
        rule.onNodeWithText("Rodada do campeonato").assertIsDisplayed()
        rule.onNodeWithText("Notícias do dia").assertDoesNotExist() // only the focused row has details
        press(Key.DirectionCenter)
        assertEquals("Canal Esporte", watched)
    }

    @Test
    fun upOnTheFirstChannelLeavesToTheTopBar() {
        show()
        press(Key.DirectionUp)
        assertEquals(1, exitedTop)
    }

    @Test
    fun aSingleAccentBarMarksTheFocusedChannelAndFollowsIt() {
        show()
        rule.onAllNodesWithTag(GUIDE_FOCUS_BAR_TAG, useUnmergedTree = true).assertCountEquals(1)
        val bar = rule.onNodeWithTag(GUIDE_FOCUS_BAR_TAG, useUnmergedTree = true).assertIsDisplayed().getBoundsInRoot()
        val list = rule.onNodeWithTag(GUIDE_LIST_TAG).getBoundsInRoot()
        assertEquals(list.left, bar.left) // at the very start of the row
        assertTrue(bar.bottom - bar.top > bar.right - bar.left) // a vertical stripe
        val topBefore = bar.top
        press(Key.DirectionDown)
        rule.onAllNodesWithTag(GUIDE_FOCUS_BAR_TAG, useUnmergedTree = true).assertCountEquals(1)
        // Second channel: the panel (and its bar) moved one row down, with the new channel's details.
        assertTrue(rule.onNodeWithTag(GUIDE_FOCUS_BAR_TAG, useUnmergedTree = true).getBoundsInRoot().top > topBefore)
    }

    @Test
    fun panelOfAChannelWithoutGuideDoesNotRepeatTheChannelName() {
        show()
        fun inPanel(text: String) = rule.onAllNodes(hasText(text) and hasAnyAncestor(hasTestTag(GUIDE_PANEL_TAG)), useUnmergedTree = true)
        // With a guide: name once (channel cell), programme as the headline.
        inPanel("Canal Notícias").assertCountEquals(1)
        inPanel("Jornal Agora").assertCountEquals(1)
        press(Key.DirectionDown) // "Canal Sem Guia"
        inPanel("Canal Sem Guia").assertCountEquals(1) // no headline repeating the name
        inPanel(str(Res.string.guide_no_epg)).assertCountEquals(1) // the notice is said once
        rule.onNodeWithText(str(Res.string.guide_no_epg_detail)).assertIsDisplayed()
    }

    @Test
    fun aNewFilterBringsTheGuideBackToNow() {
        show()
        val hour = SimpleDateFormat("HH:mm", Locale.getDefault())
        // Last ruler label of the live window; a window moved back an hour doesn't reach it.
        val liveEnd = hour.format(Date(GuideTimeline.defaultStart(now) + GuideTimeline.WINDOW_MS - GuideTimeline.SLOT_MS))
        press(Key.DirectionLeft) // earlier programme: the window moves back an hour
        rule.onNodeWithText("Programa da manhã").assertIsDisplayed()
        rule.onNodeWithText(liveEnd).assertDoesNotExist()

        // What MainScreen does when a filter changes (search, category, favorites).
        rule.runOnIdle { filterKey.intValue++; cursorState.value = null }

        rule.onNodeWithText("Notícias do dia").assertIsDisplayed() // the programme on air again
        rule.onNodeWithText(liveEnd).assertIsDisplayed() // and the window back on "now"
    }
}
