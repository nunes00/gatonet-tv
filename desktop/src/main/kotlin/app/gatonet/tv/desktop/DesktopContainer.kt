package app.gatonet.tv.desktop

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import app.gatonet.tv.core.data.ChannelStore
import app.gatonet.tv.core.data.EpgRepository
import app.gatonet.tv.core.data.EpgStore
import app.gatonet.tv.core.data.PlaylistRepository
import app.gatonet.tv.core.datastore.SettingsRepository
import app.gatonet.tv.core.epg.XmltvParser
import app.gatonet.tv.core.network.EpgDownloader
import app.gatonet.tv.core.network.PlaylistDownloader
import okhttp3.OkHttpClient
import org.kxml2.io.KXmlParser
import java.io.File

/**
 * The desktop's manual dependency container, the twin of the Android `AppContainer`: the same
 * `:core` pieces wired to this machine (the per-user data directory, a file-backed DataStore and
 * kxml2 as the XML pull parser).
 */
class DesktopContainer(val dataDir: File = DataDirs.current()) {

    /** One shared connection pool for playlist, guide and logos. */
    val okHttp: OkHttpClient by lazy { OkHttpClient() }

    val settings: SettingsRepository by lazy {
        SettingsRepository(PreferenceDataStoreFactory.create { File(dataDir, "settings.preferences_pb") })
    }

    val playlists: PlaylistRepository by lazy {
        PlaylistRepository(
            fetcher = PlaylistDownloader(okHttp),
            store = ChannelStore(File(dataDir, "channels.json")),
        )
    }

    val epg: EpgRepository by lazy {
        EpgRepository(
            fetcher = EpgDownloader(okHttp),
            store = EpgStore(File(dataDir, "epg.json")),
            parse = { xml -> XmltvParser.parse(xml) { KXmlParser() } },
        )
    }

    val language: LanguageFile by lazy { LanguageFile(File(dataDir, "ui.properties")) }
}
