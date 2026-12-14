package app.gatonet.tv.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Local settings persistence (DataStore): playlist URL, guide URL and favorite keys.
 * The platform creates the store (Android: the `settings` preferences file; desktop: a file path).
 */
class SettingsRepository(private val dataStore: DataStore<Preferences>) {

    private val keyM3uUrl = stringPreferencesKey("m3u_url")
    private val keyEpgUrl = stringPreferencesKey("epg_url")
    private val keyFavorites = stringSetPreferencesKey("favorites")

    val m3uUrl: Flow<String?> = dataStore.data.map { prefs -> prefs[keyM3uUrl] }
    val epgUrl: Flow<String?> = dataStore.data.map { prefs -> prefs[keyEpgUrl] }
    val favorites: Flow<Set<String>> = dataStore.data.map { prefs -> prefs[keyFavorites] ?: emptySet() }

    suspend fun setUrls(m3u: String, epg: String) {
        dataStore.edit { prefs ->
            prefs[keyM3uUrl] = m3u
            if (epg.isNotBlank()) prefs[keyEpgUrl] = epg
        }
    }

    suspend fun toggleFavorite(key: String) {
        dataStore.edit { prefs ->
            val current = prefs[keyFavorites] ?: emptySet()
            prefs[keyFavorites] = if (key in current) current - key else current + key
        }
    }
}
