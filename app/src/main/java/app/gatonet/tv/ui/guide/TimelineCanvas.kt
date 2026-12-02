package app.gatonet.tv.ui.guide

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import app.gatonet.tv.R
import app.gatonet.tv.core.epg.EpgLayout
import app.gatonet.tv.core.epg.EpgSegment
import app.gatonet.tv.core.model.EpgProgramme
import app.gatonet.tv.ui.theme.GatoNetColors
import java.text.SimpleDateFormat
import java.util.Date

/** Blocks shorter than this (≈36dp at 2.5 h per row on a 1080p TV) show no text. */
private const val MIN_TEXT_MS = 8 * 60_000L

private val SelectedDimmed = Color(0xFF2A3E5C)
private val TallBlock = Color(0xFF1E2026)
private val DashColor = Color(0xFF33353B)

/** One programme block, precomputed outside the draw pass. */
private class Block(
    val programme: EpgProgramme,
    val startFraction: Float,
    val endFraction: Float,
    val progress: Float?, // airing programme: fraction of its visible part already aired
    val timeLabel: String,
    val showText: Boolean,
)

/**
 * A row's programmes laid out to scale inside the window, drawn as **one** node: blocks, titles,
 * times and the progress bar of the programme on air. The Box/Column/Text-per-block version made
 * every ▲/▼ measure ~300 layout nodes, which was slow on the GP520. Text layouts are cached by
 * [measurer] (shared by all rows), and the row has its own graphics layer, so moving it while
 * scrolling does not redraw it. Channels without guide data show a dashed track with
 * "Sem suporte para EPG neste canal" instead of being hidden.
 */
@Composable
internal fun Timeline(
    programmes: List<EpgProgramme>,
    windowStart: Long,
    windowEnd: Long,
    now: Long,
    selected: EpgProgramme?,
    active: Boolean,
    tall: Boolean,
    hourFmt: SimpleDateFormat,
    measurer: TextMeasurer,
    modifier: Modifier,
) {
    val primary = MaterialTheme.colorScheme.primary
    val onBackground = MaterialTheme.colorScheme.onBackground
    val background = MaterialTheme.colorScheme.background
    val noEpg = stringResource(R.string.guide_no_epg)
    val blocks = remember(programmes, windowStart, windowEnd, now, hourFmt) {
        layoutBlocks(programmes, windowStart, windowEnd, now, hourFmt)
    }
    // Screen readers and UI tests see the row's programme titles (or the no-EPG notice).
    val description = remember(blocks, noEpg) {
        AnnotatedString(if (programmes.isEmpty()) noEpg else blocks.joinToString(" · ") { it.programme.title })
    }
    val titleStyle = remember(tall) { TextStyle(fontSize = if (tall) 14.sp else 12.sp) }
    val titleSelectedStyle = remember(tall) { titleStyle.copy(fontWeight = FontWeight.SemiBold) }
    val timeStyle = remember(tall) { TextStyle(fontSize = if (tall) 11.sp else 10.sp) }
    val noEpgStyle = remember { TextStyle(fontSize = 12.sp) }

    Spacer(
        modifier
            .graphicsLayer()
            .semantics { text = description }
            .drawBehind {
                if (programmes.isEmpty()) {
                    drawNoEpgTrack(noEpg, measurer, noEpgStyle, background)
                    return@drawBehind
                }
                blocks.forEach { b ->
                    val isSelected = b.programme == selected
                    val live = b.progress != null
                    val bg = when {
                        isSelected && active -> primary
                        isSelected -> SelectedDimmed
                        live -> GatoNetColors.BlockLive
                        tall -> TallBlock
                        else -> GatoNetColors.Block
                    }
                    val titleColor = when {
                        isSelected -> Color.White
                        live -> onBackground
                        else -> onBackground.copy(alpha = 0.82f)
                    }
                    val x = b.startFraction * size.width
                    val w = (b.endFraction - b.startFraction) * size.width - 3.dp.toPx() // 3dp gap
                    if (w <= 0f) return@forEach
                    drawRoundRect(bg, Offset(x, 0f), Size(w, size.height), CornerRadius(3.dp.toPx()))
                    if (b.showText) {
                        drawBlockText(
                            b, x, w, measurer,
                            if (isSelected) titleSelectedStyle else titleStyle, titleColor,
                            timeStyle, if (isSelected) Color.White.copy(alpha = 0.82f) else GatoNetColors.Muted,
                        )
                    }
                    b.progress?.let { p ->
                        val barH = (if (tall) 3.dp else 2.dp).toPx()
                        drawRect(
                            if (isSelected) Color.White.copy(alpha = 0.9f) else primary,
                            Offset(x, size.height - barH),
                            Size(w * p, barH),
                        )
                    }
                }
            },
    )
}

private fun layoutBlocks(
    programmes: List<EpgProgramme>,
    windowStart: Long,
    windowEnd: Long,
    now: Long,
    hourFmt: SimpleDateFormat,
): List<Block> {
    val span = (windowEnd - windowStart).toFloat()
    var cursor = windowStart
    val out = ArrayList<Block>()
    EpgLayout.layoutRow(programmes, windowStart, windowEnd, now).forEach { seg ->
        val from = cursor
        cursor += seg.weight
        if (seg !is EpgSegment.Slot) return@forEach
        val p = seg.programme
        out += Block(
            programme = p,
            startFraction = (from - windowStart) / span,
            endFraction = (cursor - windowStart) / span,
            progress = if (seg.isCurrent) ((now - from).toFloat() / (cursor - from).coerceAtLeast(1)).coerceIn(0f, 1f) else null,
            timeLabel = "${hourFmt.format(Date(p.startUtc))} – ${hourFmt.format(Date(p.stopUtc))}",
            showText = cursor - from >= MIN_TEXT_MS,
        )
    }
    return out
}

/** Title (ellipsized) over the time range (clipped), vertically centred inside the block. */
private fun DrawScope.drawBlockText(
    b: Block,
    x: Float,
    w: Float,
    measurer: TextMeasurer,
    titleStyle: TextStyle,
    titleColor: Color,
    timeStyle: TextStyle,
    timeColor: Color,
) {
    val pad = 8.dp.toPx()
    val maxW = (w - 2 * pad).toInt()
    if (maxW <= 0) return
    val title = measure(measurer, b.programme.title, titleStyle, maxW, TextOverflow.Ellipsis)
    val time = measure(measurer, b.timeLabel, timeStyle, maxW, TextOverflow.Clip)
    val top = (size.height - title.size.height - time.size.height) / 2f
    clipRect(x, 0f, x + w, size.height) {
        drawText(title, color = titleColor, topLeft = Offset(x + pad, top))
        drawText(time, color = timeColor, topLeft = Offset(x + pad, top + title.size.height))
    }
}

private fun measure(measurer: TextMeasurer, text: String, style: TextStyle, maxWidth: Int, overflow: TextOverflow): TextLayoutResult =
    measurer.measure(
        text = text,
        style = style,
        overflow = overflow,
        softWrap = false,
        maxLines = 1,
        constraints = Constraints(maxWidth = maxWidth),
    )

/** Dashed, opaque track (it hides the now-line) with the no-EPG notice. */
private fun DrawScope.drawNoEpgTrack(text: String, measurer: TextMeasurer, style: TextStyle, background: Color) {
    val w = size.width - 3.dp.toPx()
    val radius = CornerRadius(3.dp.toPx())
    drawRoundRect(background, Offset.Zero, Size(w, size.height), radius)
    drawRoundRect(
        DashColor, Offset.Zero, Size(w, size.height), radius,
        style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))),
    )
    val pad = 12.dp.toPx()
    val layout = measure(measurer, text, style, (w - 2 * pad).toInt().coerceAtLeast(1), TextOverflow.Ellipsis)
    drawText(layout, color = GatoNetColors.Dim, topLeft = Offset(pad, (size.height - layout.size.height) / 2f))
}
