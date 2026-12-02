package app.gatonet.tv

import android.content.Context
import android.content.res.Configuration
import android.media.AudioManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import app.gatonet.tv.core.datastore.LanguagePreference
import app.gatonet.tv.core.model.AppLanguage
import app.gatonet.tv.ui.MainScreen
import app.gatonet.tv.ui.theme.GatoNetTheme

class MainActivity : ComponentActivity() {

    // The chosen language replaces the device locale for this activity's resources (strings,
    // plurals) and for Compose's LocalConfiguration (dates via UiLocale).
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase.withLanguage(LanguagePreference(newBase).get()))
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

private fun Context.withLanguage(language: AppLanguage): Context {
    val locale = language.locale ?: return this
    val config = Configuration(resources.configuration)
    config.setLocale(locale)
    return createConfigurationContext(config)
}
