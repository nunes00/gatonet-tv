package app.gatonet.tv

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.media.AudioManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.os.ConfigurationCompat
import app.gatonet.tv.core.datastore.LanguagePreference
import app.gatonet.tv.core.model.AppLanguage
import app.gatonet.tv.ui.MainScreen
import app.gatonet.tv.ui.shared.theme.GatoNetTheme
import java.util.Locale

class MainActivity : ComponentActivity() {

    // The chosen language replaces the device locale for this activity's resources and Compose's
    // LocalConfiguration (dates via UiLocale), and becomes the JVM default locale, which is what the
    // shared :ui module's Compose Resources strings follow. Runs again on recreate() after a change.
    override fun attachBaseContext(newBase: Context) {
        val language = LanguagePreference(newBase).get()
        Locale.setDefault(language.locale ?: systemLocale())
        super.attachBaseContext(newBase.withLanguage(language))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Hardware volume keys control media (stream) volume.
        volumeControlStream = AudioManager.STREAM_MUSIC
        val languagePreference = LanguagePreference(this)
        val language = languagePreference.get()
        setContent {
            GatoNetTheme {
                MainScreen(
                    onExitApp = ::finish,
                    language = language,
                    onLanguageChange = { chosen ->
                        if (chosen != language) {
                            languagePreference.set(chosen)
                            recreate() // screen state is rememberSaveable, the ViewModel survives
                        }
                    },
                )
            }
        }
    }
}

/** The device language (not the process default, which [MainActivity] may have overridden). */
private fun systemLocale(): Locale =
    ConfigurationCompat.getLocales(Resources.getSystem().configuration)[0] ?: Locale.getDefault()

private fun Context.withLanguage(language: AppLanguage): Context {
    val locale = language.locale ?: return this
    val config = Configuration(resources.configuration)
    config.setLocale(locale)
    return createConfigurationContext(config)
}
