package app.gatonet.tv.ui.guide

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.gatonet.tv.core.epg.GuideNotice
import app.gatonet.tv.ui.shared.components.Text
import app.gatonet.tv.ui.shared.resources.Res
import app.gatonet.tv.ui.shared.resources.epg_failed
import app.gatonet.tv.ui.shared.resources.epg_failed_empty
import app.gatonet.tv.ui.shared.resources.epg_no_match
import app.gatonet.tv.ui.shared.resources.error_unknown
import app.gatonet.tv.ui.shared.resources.guide_epg_loading
import app.gatonet.tv.ui.shared.theme.GatoNetColors
import app.gatonet.tv.ui.shared.theme.GatoNetTheme
import org.jetbrains.compose.resources.stringResource

/** One line under the top bar explaining why no channel shows a schedule. Never focusable. */
@Composable
fun GuideNoticeBar(notice: GuideNotice, modifier: Modifier = Modifier) {
    val text = when (notice) {
        GuideNotice.Loading -> stringResource(Res.string.guide_epg_loading)
        is GuideNotice.Failed -> stringResource(Res.string.epg_failed, notice.detail ?: stringResource(Res.string.error_unknown))
        GuideNotice.EmptyGuide -> stringResource(Res.string.epg_failed_empty)
        GuideNotice.NoMatch -> stringResource(Res.string.epg_no_match)
    }
    Text(
        text,
        // Loading is routine; a problem must stand out from the quiet, empty rows of channels without a schedule.
        color = if (notice == GuideNotice.Loading) GatoNetColors.Muted else GatoNetTheme.colors.onBackground,
        fontSize = 13.sp,
        maxLines = 2,
        modifier = modifier.padding(start = 28.dp, end = 28.dp, bottom = 6.dp),
    )
}
