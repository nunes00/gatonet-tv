package app.gatonet.tv.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.os.ConfigurationCompat
import java.text.SimpleDateFormat
import java.util.Locale

/** Locale of the current UI (follows the device language), for dates and upper-casing. */
internal val UiLocale: Locale
    @Composable @ReadOnlyComposable
    get() = ConfigurationCompat.getLocales(LocalConfiguration.current)[0] ?: Locale.getDefault()

/** A [SimpleDateFormat] in the UI locale, recreated only when the pattern or the locale changes. */
@Composable
internal fun rememberDateFormat(pattern: String): SimpleDateFormat {
    val locale = UiLocale
    return remember(pattern, locale) { SimpleDateFormat(pattern, locale) }
}
