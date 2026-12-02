package app.gatonet.tv.core.datastore

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "settings")

/** Local settings persistence (DataStore): playlist URL, guide URL and favorite keys. */
class SettingsRepository(private val context: Context) {

    private val keyM3uUrl = stringPreferencesKey("m3u_url")
    private val keyEpgUrl = stringPreferencesKey("epg_url")
    private val keyFavorites = stringSetPreferencesKey("favorites")

    val m3uUrl: Flow<String?> = context.dataStore.data.map { prefs -> prefs[keyM3uUrl] }
    val epgUrl: Flow<String?> = context.dataStore.data.map { prefs -> prefs[keyEpgUrl] }
    val favorites: Flow<Set<String>> = context.dataStore.data.map { prefs -> prefs[keyFavorites] ?: emptySet() }

    suspend fun setUrls(m3u: String, epg: String) {
        context.dataStore.edit { prefs ->
            prefs[keyM3uUrl] = m3u
            if (epg.isNotBlank()) prefs[keyEpgUrl] = epg
        }
    }

    suspend fun toggleFavorite(key: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[keyFavorites] ?: emptySet()
            prefs[keyFavorites] = if (key in current) current - key else current + key
        }
    }
}
