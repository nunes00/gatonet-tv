package app.gatonet.tv.ui.guide

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DontMemoize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.gatonet.tv.core.epg.EpgLayout
import app.gatonet.tv.core.epg.EpgSegment
import app.gatonet.tv.core.epg.GuideTimeline
import app.gatonet.tv.core.model.EpgIndex
import app.gatonet.tv.core.model.EpgProgramme
import app.gatonet.tv.core.model.NumberedChannel
import app.gatonet.tv.core.model.favoriteKey
import app.gatonet.tv.ui.components.ChannelLogo
import app.gatonet.tv.ui.components.UiLocale
import app.gatonet.tv.ui.components.formatChannelNumber
import app.gatonet.tv.ui.components.mouseInput
import app.gatonet.tv.ui.components.rememberDateFormat
import app.gatonet.tv.ui.shared.components.Icon
import app.gatonet.tv.ui.shared.components.Text
import app.gatonet.tv.ui.shared.resources.Res
import app.gatonet.tv.ui.shared.resources.epg_details_future
import app.gatonet.tv.ui.shared.resources.epg_details_live
import app.gatonet.tv.ui.shared.resources.epg_details_no_desc
import app.gatonet.tv.ui.shared.resources.epg_details_past
import app.gatonet.tv.ui.shared.resources.favorite
import app.gatonet.tv.ui.shared.resources.guide_channel_count
import app.gatonet.tv.ui.shared.resources.guide_key_programmes
import app.gatonet.tv.ui.shared.resources.guide_minutes_left
import app.gatonet.tv.ui.shared.resources.guide_no_epg
import app.gatonet.tv.ui.shared.resources.guide_no_epg_detail
import app.gatonet.tv.ui.shared.resources.guide_starts_in
import app.gatonet.tv.ui.shared.theme.GatoNetColors
import app.gatonet.tv.ui.shared.theme.GatoNetTheme
import java.text.SimpleDateFormat
import java.util.Date
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Width of the channel column (number, logo, name, favorite star). */
private val ChannelColumn = 250.dp
private val SidePadding = 28.dp
private val RowHeight = 44.dp
private val PanelHeight = 150.dp
private val PanelTopRowHeight = 54.dp // channel cell + timeline at the top of the focused panel

/** The focused row is kept in this list position (third row) so the list scrolls under it. */
const val GUIDE_ANCHOR_ROW = 2

private val BlockShape = RoundedCornerShape(3.dp)
private fun anchoredFirstItem(index: Int): Int = (index - GUIDE_ANCHOR_ROW).coerceAtLeast(0)

/**
 * The channel under a point of the list (mouse, desktop), from the layout's fixed geometry: rows
 * of [RowHeight] from [anchoredFirstItem], the focused one [PanelHeight] tall. Null below the last.
 */
internal fun guideRowAt(yDp: Float, focusedIndex: Int, count: Int): Int? {
    if (yDp < 0f || count == 0) return null
    val first = anchoredFirstItem(focusedIndex)
    val row = RowHeight.value
    val panelTop = (focusedIndex - first) * row
    val at = when {
        yDp < panelTop -> first + (yDp / row).toInt()
        yDp < panelTop + PanelHeight.value -> focusedIndex
        else -> focusedIndex + 1 + ((yDp - panelTop - PanelHeight.value) / row).toInt()
    }
    return at.takeIf { it < count }
}
private val FavoriteColor = Color(0xFFE2B340)

/** Test tag of the focusable guide list. */
const val GUIDE_LIST_TAG = "guide_list"

/** Test tag of the focused channel's panel. */
const val GUIDE_PANEL_TAG = "guide_panel"

/** Test tag of the accent bar that marks the focused channel. */
const val GUIDE_FOCUS_BAR_TAG = "guide_focus_bar"

/** Width of the focused channel's accent bar (the now-line is 2dp; this one must read from the sofa). */
private val FocusBarWidth = 4.dp

/**
 * The unified channel list: one 2.5 h timeline row per channel (with or without EPG). Focus is a
 * single node — the list — and [focusedIndex]/[cursor] say which channel and moment are selected:
 * ▲/▼ (and CH+/CH−) change the channel, keeping the cursor time; ◀/▶ walk the programmes of the
 * focused row; OK watches; holding OK toggles the favorite. ▲ on the first row calls [onExitTop].
 * A new [resetKey] (the filters) puts the time window back on "now"; the caller resets [cursor].
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GuideList(
    channels: List<NumberedChannel>,
    epg: EpgIndex,
    now: Long,
    favorites: Set<String>,
    focusedIndex: Int,
    onFocusedIndexChange: (Int) -> Unit,
    cursor: Long?,
    onCursorChange: (Long?) -> Unit,
    resetKey: Any? = null,
    onWatch: (NumberedChannel) -> Unit,
    onToggleFavorite: (NumberedChannel) -> Unit,
    onExitTop: () -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
    onFocusChange: (Boolean) -> Unit = {},
) {
    val hourFmt = rememberDateFormat("HH:mm")
    val dayFmt = rememberDateFormat("EEE, dd MMM")
    var hasFocus by remember { mutableStateOf(false) }
    // One text-layout cache for every timeline row (titles repeat across rows and key presses).
    val measurer = rememberTextMeasurer(cacheSize = 256)
    val listState = rememberLazyListState()
    val index = focusedIndex.coerceIn(0, (channels.size - 1).coerceAtLeast(0))
    val focused = channels.getOrNull(index)
    val focusedProgrammes = remember(epg, focused) { focused?.let { epg.programmesFor(it.channel.tvgId) }.orEmpty() }

    // Shared time window for every row; follows the cursor and moves as little as possible.
    var storedStart by remember(resetKey) { mutableLongStateOf(GuideTimeline.defaultStart(now)) }
    val anchor = GuideTimeline.cursorTime(cursor, now)
    val windowStart = GuideTimeline.windowFor(storedStart, anchor)
    SideEffect { storedStart = windowStart }
    val windowEnd = windowStart + GuideTimeline.WINDOW_MS

    // Keep the focused row in the anchor slot; the list scrolls underneath. Key presses request
    // the scroll themselves (same frame as the focus change); this covers outside changes such as
    // returning from fullscreen or a new filter.
    LaunchedEffect(index, channels) {
        val first = anchoredFirstItem(index)
        if (channels.isNotEmpty() && listState.firstVisibleItemIndex != first) listState.requestScrollToItem(first)
    }

    fun moveChannel(delta: Int): Boolean {
        val target = index + delta
        if (target < 0) { onExitTop(); return true }
        if (target < channels.size) {
            // Scroll and focus change land in one layout pass, so the panel never jumps for a frame.
            listState.requestScrollToItem(anchoredFirstItem(target))
            onFocusedIndexChange(target)
        }
        return true // the list keeps focus at the bottom end
    }

    // Mouse (desktop): pick a channel, open the one already picked (so a double click watches).
    val density = LocalDensity.current
    fun rowAt(position: Offset): Int? = guideRowAt(with(density) { position.y.toDp().value }, index, channels.size)
    fun clickAt(position: Offset) {
        focusRequester.requestFocus()
        val row = rowAt(position) ?: return
        if (row == index) {
            focused?.let(onWatch)
        } else {
            listState.requestScrollToItem(anchoredFirstItem(row))
            onFocusedIndexChange(row)
        }
    }

    fun moveProgramme(delta: Int): Boolean {
        val next = GuideTimeline.step(focusedProgrammes, cursor, now, delta)
        if (next != GuideTimeline.NO_MOVE) onCursorChange(next)
        return true // ◀/▶ belong to the timeline; the top bar is reached with ▲
    }

    Column(modifier = modifier) {
        Ruler(
            label = "${dayFmt.format(Date(windowStart))} · ${pluralStringResource(Res.plurals.guide_channel_count, channels.size, channels.size)}",
            windowStart = windowStart,
            now = now,
            hourFmt = hourFmt,
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag(GUIDE_LIST_TAG)
                .focusRequester(focusRequester)
                .onFocusChanged { hasFocus = it.isFocused; onFocusChange(it.isFocused) }
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (event.key) {
                        Key.DirectionDown, Key.ChannelDown -> moveChannel(+1)
                        Key.DirectionUp, Key.ChannelUp -> moveChannel(-1)
                        Key.DirectionLeft -> moveProgramme(-1)
                        Key.DirectionRight -> moveProgramme(+1)
                        else -> false
                    }
                }
                // @DontMemoize: these call local functions, whose captures (index, channels) the Compose
                // compiler doesn't see; memoized, they kept the list from before a search and a click
                // watched the wrong channel (PreviewDoubleClickTest). A fresh lambda per composition is cheap.
                .mouseInput(
                    onClick = @DontMemoize { position -> clickAt(position) },
                    onSecondaryClick = @DontMemoize { position -> rowAt(position)?.let { channels[it] }?.let(onToggleFavorite) },
                    // The wheel walks the channels like ▲/▼, but never leaves the list for the search field.
                    onWheel = @DontMemoize { notches -> moveChannel(notches.coerceAtLeast(-index)) },
                )
                .combinedClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { focused?.let(onWatch) },
                    onLongClick = { focused?.let(onToggleFavorite) },
                ),
        ) {
            // Behind the rows: blocks are opaque, so the now-line shows only between them.
            if (channels.isNotEmpty()) NowLine(windowStart, now)
            LazyColumn(
                state = listState,
                userScrollEnabled = false,
                // Room below the last channel so it can still reach the anchor slot.
                contentPadding = PaddingValues(bottom = 360.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                // No item keys: a user playlist may repeat a stream URL (duplicate keys crash).
                itemsIndexed(
                    channels,
                    // Lets rows scrolling out be reused for rows scrolling in (no new compositions).
                    contentType = { _, item -> if (epg.hasEpg(item.channel.tvgId)) 1 else 0 },
                ) { i, item ->
                    val programmes = remember(epg, item.channel.tvgId) { epg.programmesFor(item.channel.tvgId) }
                    val isFavorite = item.channel.favoriteKey in favorites
                    // Every item is the same row; the focused one only grows to make room for the
                    // panel drawn over it. Nothing is created or destroyed when focus moves.
                    GuideRow(item, programmes, isFavorite, windowStart, windowEnd, now, hourFmt, measurer, expanded = i == index)
                }
            }
            // The focused channel's panel: one long-lived overlay at the anchor slot whose content
            // just updates on ▲/▼ (it used to be rebuilt inside a different list item each time).
            focused?.let { f ->
                Box(Modifier.offset(y = RowHeight * (index - anchoredFirstItem(index))).fillMaxWidth()) {
                    FocusedPanel(
                        f, focusedProgrammes, f.channel.favoriteKey in favorites,
                        windowStart, windowEnd, now, cursor, hasFocus, hourFmt, measurer,
                    )
                }
            }
        }
    }
}

@Composable
private fun Ruler(label: String, windowStart: Long, now: Long, hourFmt: SimpleDateFormat) {
    Row(
        modifier = Modifier.fillMaxWidth().height(28.dp).background(GatoNetColors.Ruler).padding(start = SidePadding, end = SidePadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = GatoNetColors.Muted, fontSize = 11.sp, maxLines = 1, modifier = Modifier.width(ChannelColumn))
        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxHeight()) {
            val slots = (GuideTimeline.WINDOW_MS / GuideTimeline.SLOT_MS).toInt()
            Row(Modifier.fillMaxSize()) {
                repeat(slots) { i ->
                    Row(Modifier.weight(1f).fillMaxHeight(), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.width(1.dp).fillMaxHeight().background(GatoNetColors.Hairline))
                        val slotStart = windowStart + i * GuideTimeline.SLOT_MS
                        Text(
                            hourFmt.format(Date(slotStart)),
                            // The "now" marker would sit on top of this label: show only the marker.
                            color = if (GuideTimeline.nowCoversLabel(slotStart, now)) Color.Transparent else GatoNetColors.Muted,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                }
            }
            val fraction = (now - windowStart).toFloat() / GuideTimeline.WINDOW_MS
            if (fraction in 0f..1f) {
                Text(
                    hourFmt.format(Date(now)),
                    color = GatoNetTheme.colors.onPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset(x = maxWidth * fraction - 18.dp)
                        .background(GatoNetTheme.colors.primary)
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                )
            }
        }
    }
}

/** Vertical accent line at "now" across the rows (drawn behind them). */
@Composable
private fun NowLine(windowStart: Long, now: Long) {
    val fraction = (now - windowStart).toFloat() / GuideTimeline.WINDOW_MS
    if (fraction !in 0f..1f) return
    Row(Modifier.fillMaxSize().padding(start = SidePadding + ChannelColumn, end = SidePadding)) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxHeight()) {
            Box(
                Modifier.offset(x = maxWidth * fraction - 1.dp).width(2.dp).fillMaxHeight()
                    .background(GatoNetTheme.colors.primary),
            )
        }
    }
}

@Composable
private fun ChannelCell(item: NumberedChannel, isFavorite: Boolean, large: Boolean) {
    Row(Modifier.width(ChannelColumn).fillMaxHeight(), verticalAlignment = Alignment.CenterVertically) {
        if (large) {
            // Focused channel: the number sits in an accent badge, like the "now" badge on the ruler.
            Box(Modifier.width(52.dp), contentAlignment = Alignment.CenterStart) {
                Text(
                    formatChannelNumber(item.number),
                    color = GatoNetTheme.colors.onPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(BlockShape)
                        .background(GatoNetTheme.colors.primary)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        } else {
            Text(
                formatChannelNumber(item.number),
                color = GatoNetColors.Muted,
                fontSize = 12.sp,
                modifier = Modifier.width(40.dp),
            )
        }
        ChannelLogo(item.channel.logoUrl, Modifier.size(if (large) 36.dp else 26.dp))
        Spacer(Modifier.width(12.dp))
        Text(
            item.channel.name,
            color = GatoNetTheme.colors.onBackground,
            fontSize = if (large) 16.sp else 14.sp,
            fontWeight = if (large) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (isFavorite) {
            Icon(
                Icons.Filled.Star,
                contentDescription = stringResource(Res.string.favorite),
                tint = FavoriteColor,
                modifier = Modifier.padding(horizontal = 8.dp).size(14.dp),
            )
        }
    }
}

/** A collapsed channel row: channel column + its timeline (or the no-EPG notice). */
@Composable
private fun GuideRow(
    item: NumberedChannel,
    programmes: List<EpgProgramme>,
    isFavorite: Boolean,
    windowStart: Long,
    windowEnd: Long,
    now: Long,
    hourFmt: SimpleDateFormat,
    measurer: TextMeasurer,
    expanded: Boolean,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(if (expanded) PanelHeight else RowHeight)
            // Under the panel overlay: keep the nodes (cheap to show again) but hide them.
            .then(if (expanded) Modifier.graphicsLayer { alpha = 0f }.clearAndSetSemantics {} else Modifier),
    ) {
        Row(
            Modifier.fillMaxWidth().height(RowHeight).padding(horizontal = SidePadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ChannelCell(item, isFavorite, large = false)
            Timeline(programmes, windowStart, windowEnd, now, selected = null, active = false, tall = false, hourFmt = hourFmt, measurer = measurer,
                modifier = Modifier.weight(1f).fillMaxHeight().padding(vertical = 4.dp))
        }
    }
}

/**
 * The focused channel: its timeline with bigger blocks and the selected programme in accent, then
 * the programme's details. [active] is false while focus is in the top bar (selection dims).
 */
@Composable
private fun FocusedPanel(
    item: NumberedChannel,
    programmes: List<EpgProgramme>,
    isFavorite: Boolean,
    windowStart: Long,
    windowEnd: Long,
    now: Long,
    cursor: Long?,
    active: Boolean,
    hourFmt: SimpleDateFormat,
    measurer: TextMeasurer,
) {
    val selected = remember(programmes, cursor, now) { GuideTimeline.programmeAt(programmes, GuideTimeline.cursorTime(cursor, now)) }
    Box(Modifier.fillMaxWidth().height(PanelHeight).background(GatoNetColors.Panel).testTag(GUIDE_PANEL_TAG)) {
        // Accent bar at the start of the row, same colour as the now-line, so the focused channel is
        // obvious at a glance; it dims with the selection while focus is in the top bar.
        Box(
            Modifier.width(FocusBarWidth).fillMaxHeight().testTag(GUIDE_FOCUS_BAR_TAG)
                .background(GatoNetTheme.colors.primary.copy(alpha = if (active) 1f else 0.4f)),
        )
        if (programmes.isEmpty()) {
            // No guide for this channel: the channel stays where it always is (nothing jumps while
            // zapping) and the whole area to its right becomes one centred notice, said once.
            Row(Modifier.fillMaxSize().padding(horizontal = SidePadding)) {
                Box(Modifier.height(PanelTopRowHeight)) { ChannelCell(item, isFavorite, large = true) }
                NoGuideNotice(Modifier.weight(1f).fillMaxHeight())
            }
            return@Box
        }
        Column(
            Modifier.fillMaxSize().padding(horizontal = SidePadding),
        ) {
            Row(Modifier.fillMaxWidth().height(PanelTopRowHeight), verticalAlignment = Alignment.CenterVertically) {
                ChannelCell(item, isFavorite, large = true)
                Timeline(programmes, windowStart, windowEnd, now, selected = selected, active = active, tall = true, hourFmt = hourFmt, measurer = measurer,
                    modifier = Modifier.weight(1f).fillMaxHeight().padding(vertical = 5.dp))
            }
            ProgrammeDetails(selected, now, hourFmt, Modifier.fillMaxWidth().weight(1f))
        }
    }
}

/** The focused panel of a channel without guide data: a headline and one supporting line, centred. */
@Composable
private fun NoGuideNotice(modifier: Modifier) {
    Column(
        modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(Res.string.guide_no_epg),
            color = GatoNetColors.Muted,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            stringResource(Res.string.guide_no_epg_detail),
            color = GatoNetColors.Muted.copy(alpha = 0.8f),
            fontSize = 12.sp,
            lineHeight = 17.sp,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 420.dp),
        )
    }
}

@Composable
private fun ProgrammeDetails(
    programme: EpgProgramme?,
    now: Long,
    hourFmt: SimpleDateFormat,
    modifier: Modifier,
) {
    Row(modifier.padding(top = 6.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1.5f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // No programme: the channel name is already in the row above, so nothing is repeated here.
            if (programme != null) {
                StatusLine(programme, now, hourFmt)
                Text(
                    programme.title,
                    color = GatoNetTheme.colors.onBackground,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(24.dp))
        Text(
            when {
                programme == null -> stringResource(Res.string.guide_no_epg) + ". " + stringResource(Res.string.guide_no_epg_detail)
                else -> programme.desc ?: stringResource(Res.string.epg_details_no_desc)
            },
            color = if (programme?.desc != null) GatoNetTheme.colors.onBackground.copy(alpha = 0.7f) else GatoNetColors.Dim,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1.2f),
        )
        Spacer(Modifier.width(24.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (programme != null) KeyHint("◀ ▶", stringResource(Res.string.guide_key_programmes))
        }
    }
}

@Composable
private fun StatusLine(p: EpgProgramme, now: Long, hourFmt: SimpleDateFormat) {
    val live = EpgLayout.isLive(p, now)
    val past = p.stopUtc <= now
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(if (live) Res.string.epg_details_live else if (past) Res.string.epg_details_past else Res.string.epg_details_future).uppercase(UiLocale),
            color = if (live) Color(0xFF8DBBF3) else GatoNetTheme.colors.onSurface,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            modifier = Modifier
                .clip(BlockShape)
                .background(if (live) GatoNetTheme.colors.primary.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f))
                .padding(horizontal = 6.dp, vertical = 2.dp),
        )
        Spacer(Modifier.width(10.dp))
        val start = hourFmt.format(Date(p.startUtc))
        val stop = hourFmt.format(Date(p.stopUtc))
        if (live) {
            Text(start, color = GatoNetColors.Muted, fontSize = 12.sp, maxLines = 1, softWrap = false)
            Box(
                Modifier.padding(horizontal = 8.dp).width(64.dp).height(3.dp).clip(BlockShape).background(GatoNetColors.Hairline),
            ) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(GuideTimeline.progress(p, now)).background(GatoNetTheme.colors.primary))
            }
            Text(stop, color = GatoNetColors.Muted, fontSize = 12.sp, maxLines = 1, softWrap = false)
            Text(" · " + stringResource(Res.string.guide_minutes_left, GuideTimeline.minutesLeft(p, now)), color = GatoNetColors.Muted, fontSize = 12.sp, maxLines = 1, softWrap = false)
        } else {
            Text("$start – $stop", color = GatoNetColors.Muted, fontSize = 12.sp, maxLines = 1, softWrap = false)
            if (!past) {
                Text(" · " + stringResource(Res.string.guide_starts_in, GuideTimeline.minutesUntil(p, now)), color = GatoNetColors.Muted, fontSize = 12.sp, maxLines = 1, softWrap = false)
            }
        }
    }
}

@Composable
private fun KeyHint(key: String, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            key,
            color = GatoNetTheme.colors.onSurface,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .drawBehind {
                    drawRoundRect(Color(0xFF3A3C42), style = Stroke(1.dp.toPx()), cornerRadius = CornerRadius(3.dp.toPx()))
                }
                .padding(horizontal = 6.dp, vertical = 2.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(label, color = GatoNetColors.Muted, fontSize = 12.sp, maxLines = 1, softWrap = false)
    }
}
