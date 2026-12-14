package app.gatonet.tv

import android.content.Context
import android.util.Xml
import androidx.datastore.preferences.preferencesDataStore
import app.gatonet.tv.core.data.ChannelStore
import app.gatonet.tv.core.data.EpgRepository
import app.gatonet.tv.core.data.EpgStore
import app.gatonet.tv.core.data.PlaylistRepository
import app.gatonet.tv.core.datastore.SettingsRepository
import app.gatonet.tv.core.epg.XmltvParser
import app.gatonet.tv.core.network.EpgDownloader
import app.gatonet.tv.core.network.PlaylistDownloader
import okhttp3.OkHttpClient
import java.io.File

// Same file name as before :core existed ("settings"), so saved URLs and favorites carry over.
private val Context.settingsStore by preferencesDataStore(name = "settings")

/**
 * Manual dependency container (app-scoped singletons). Wires the platform-free `:core` to Android
 * (files dir, DataStore, the platform XML parser). Replaces ad-hoc construction inside
 * the ViewModel; swap for Hilt once the annotation-processor toolchain allows it.
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    /** One shared connection pool for playlist, guide and logos (each client derives timeouts). */
    val okHttp: OkHttpClient by lazy { OkHttpClient() }

    val settings: SettingsRepository by lazy { SettingsRepository(appContext.settingsStore) }

    val playlists: PlaylistRepository by lazy {
        PlaylistRepository(
            fetcher = PlaylistDownloader(okHttp),
            store = ChannelStore(File(appContext.filesDir, "channels.json")),
        )
    }

    val epg: EpgRepository by lazy {
        EpgRepository(
            fetcher = EpgDownloader(okHttp),
            store = EpgStore(File(appContext.filesDir, "epg.json")),
            parse = { xml -> XmltvParser.parse(xml, Xml::newPullParser) },
        )
    }
}
