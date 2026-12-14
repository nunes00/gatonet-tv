package app.gatonet.tv.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.gatonet.tv.core.model.AppLanguage
import app.gatonet.tv.ui.components.BrandCat
import app.gatonet.tv.ui.components.BrandLockup
import app.gatonet.tv.ui.components.BrandSignature
import app.gatonet.tv.ui.components.PrimaryButton
import app.gatonet.tv.ui.components.TvTextField
import app.gatonet.tv.ui.components.requestFocusAfterLayout
import app.gatonet.tv.ui.shared.components.Text
import app.gatonet.tv.ui.shared.resources.Res
import app.gatonet.tv.ui.shared.resources.action_load
import app.gatonet.tv.ui.shared.resources.action_reload
import app.gatonet.tv.ui.shared.resources.action_save
import app.gatonet.tv.ui.shared.resources.language_english
import app.gatonet.tv.ui.shared.resources.language_label
import app.gatonet.tv.ui.shared.resources.language_portuguese
import app.gatonet.tv.ui.shared.resources.language_system
import app.gatonet.tv.ui.shared.resources.sources_description
import app.gatonet.tv.ui.shared.resources.sources_epg_label
import app.gatonet.tv.ui.shared.resources.sources_m3u_label
import app.gatonet.tv.ui.shared.resources.url_placeholder
import app.gatonet.tv.ui.shared.theme.GatoNetColors
import app.gatonet.tv.ui.shared.theme.GatoNetTheme
import org.jetbrains.compose.resources.stringResource

/**
 * Playlist + guide URL form under the brand header, plus the UI language. First run (lockup)
 * shows only "Load"; Settings ([onReload] set, cat + title, signature footer) shows "Save" and
 * "Reload". The language is on both, so a TV with an English system can switch on the very first screen.
 */
@Composable
fun SourcesForm(
    title: String,
    initialM3u: String,
    initialEpg: String,
    onSubmit: (m3u: String, epg: String) -> Unit,
    language: AppLanguage = AppLanguage.SYSTEM,
    onLanguageChange: (AppLanguage) -> Unit = {},
    onReload: (() -> Unit)? = null,
) {
    var m3u by rememberSaveable(initialM3u) { mutableStateOf(initialM3u) }
    var epg by rememberSaveable(initialEpg) { mutableStateOf(initialEpg) }
    val submitFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { submitFocus.requestFocusAfterLayout() }
    val placeholder = stringResource(Res.string.url_placeholder)

    val firstRun = onReload == null
    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            if (firstRun) {
                // First contact with the app: the full lockup introduces the brand.
                BrandLockup(64.dp)
                Spacer(Modifier.height(22.dp))
                Text(title, color = GatoNetTheme.colors.onBackground, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BrandCat(40.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(title, color = GatoNetTheme.colors.onBackground, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(stringResource(Res.string.sources_description), color = GatoNetColors.Muted, fontSize = 14.sp)
            Spacer(Modifier.height(18.dp))

            Text(stringResource(Res.string.sources_m3u_label), color = GatoNetColors.Muted, fontSize = 12.sp)
            Spacer(Modifier.height(6.dp))
            TvTextField(m3u, { m3u = it }, placeholder, Modifier.widthIn(max = 1000.dp))
            Spacer(Modifier.height(16.dp))

            Text(stringResource(Res.string.sources_epg_label), color = GatoNetColors.Muted, fontSize = 12.sp)
            Spacer(Modifier.height(6.dp))
            TvTextField(epg, { epg = it }, placeholder, Modifier.widthIn(max = 1000.dp))
            Spacer(Modifier.height(20.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PrimaryButton(
                    label = stringResource(if (onReload != null) Res.string.action_save else Res.string.action_load),
                    focusRequester = submitFocus,
                ) {
                    if (m3u.isNotBlank()) onSubmit(m3u, epg)
                }
                if (onReload != null) {
                    PrimaryButton(stringResource(Res.string.action_reload), primary = false, onClick = onReload)
                }
            }
            Spacer(Modifier.height(24.dp))
            LanguagePicker(language, onLanguageChange)
        }
        if (!firstRun) {
            BrandSignature(Modifier.align(Alignment.BottomStart).padding(start = 48.dp, bottom = 24.dp))
        }
    }
}

/** One button per language; the current one is marked with ✓ and highlighted. */
@Composable
fun LanguagePicker(current: AppLanguage, onChange: (AppLanguage) -> Unit) {
    Text(stringResource(Res.string.language_label), color = GatoNetColors.Muted, fontSize = 12.sp)
    Spacer(Modifier.height(6.dp))
    // Same height for all: the ✓ glyph is taller than plain text.
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        AppLanguage.entries.forEach { language ->
            val name = stringResource(
                when (language) {
                    AppLanguage.SYSTEM -> Res.string.language_system
                    AppLanguage.ENGLISH -> Res.string.language_english
                    AppLanguage.PORTUGUESE -> Res.string.language_portuguese
                },
            )
            val selected = language == current
            PrimaryButton(
                label = if (selected) "✓ $name" else name,
                modifier = Modifier.fillMaxHeight(),
                primary = selected,
                onClick = { onChange(language) },
            )
        }
    }
}
