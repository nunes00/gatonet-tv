package app.gatonet.tv.ui.guide

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import app.gatonet.tv.R
import app.gatonet.tv.core.epg.GuideNotice
import app.gatonet.tv.ui.theme.GatoNetColors

/** One line under the top bar explaining why no channel shows a schedule. Never focusable. */
@Composable
fun GuideNoticeBar(notice: GuideNotice, modifier: Modifier = Modifier) {
    val text = when (notice) {
        GuideNotice.Loading -> stringResource(R.string.guide_epg_loading)
        is GuideNotice.Failed -> stringResource(R.string.epg_failed, notice.detail ?: stringResource(R.string.error_unknown))
        GuideNotice.EmptyGuide -> stringResource(R.string.epg_failed_empty)
        GuideNotice.NoMatch -> stringResource(R.string.epg_no_match)
    }
    Text(
        text,
        // Loading is routine; a problem must stand out from the quiet, empty rows of channels without a schedule.
        color = if (notice == GuideNotice.Loading) GatoNetColors.Muted else MaterialTheme.colorScheme.onBackground,
        fontSize = 13.sp,
        maxLines = 2,
        modifier = modifier.padding(start = 28.dp, end = 28.dp, bottom = 6.dp),
    )
}
