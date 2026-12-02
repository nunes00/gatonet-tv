package app.gatonet.tv.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.gatonet.tv.GatoNetApp
import app.gatonet.tv.core.data.EpgRepository
import app.gatonet.tv.core.data.PlaylistRepository
import app.gatonet.tv.core.data.RefreshResult
import app.gatonet.tv.core.datastore.SettingsRepository
import app.gatonet.tv.core.epg.EpgStatus
import app.gatonet.tv.core.model.EpgIndex
import app.gatonet.tv.core.model.ParsedChannel
import app.gatonet.tv.core.model.favoriteKey
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Why the channel list could not be shown; the UI maps it to a localized message. */
sealed interface LoadError {
    data object EmptyPlaylist : LoadError
    data class Network(val detail: String?) : LoadError
}

sealed interface ChannelsUiState {
    data object NeedsUrl : ChannelsUiState
    data object Loading : ChannelsUiState
    data class Success(val channels: List<ParsedChannel>) : ChannelsUiState
    data class Error(val error: LoadError) : ChannelsUiState
}

/** Saved source URLs (null until the user configures them). */
data class SourceUrls(val m3u: String?, val epg: String?)

/**
 * Channels come from the local cache, so the list appears instantly and offline; a refresh
 * downloads/parses the playlist and swaps the cache only on success. The EPG follows the
 * same pattern through [EpgRepository].
 */
class MainViewModel(
    private val settings: SettingsRepository,
    private val playlists: PlaylistRepository,
    private val guide: EpgRepository,
) : ViewModel() {

    private sealed interface Refresh {
        data object Idle : Refresh
        data object Running : Refresh
        data class Error(val error: LoadError) : Refresh
    }

    private val refresh = MutableStateFlow<Refresh>(Refresh.Idle)
    private var refreshJob: Job? = null
    private var epgJob: Job? = null
    private var lastM3u: String? = null
    private var currentEpgUrl: String = DEFAULT_EPG_URL

    val epg: StateFlow<EpgIndex> = guide.index

    private val _epgStatus = MutableStateFlow<EpgStatus>(EpgStatus.Idle)

    /** Where the guide refresh stands; the guide turns it into a notice via `GuideNotice.of`. */
    val epgStatus: StateFlow<EpgStatus> = _epgStatus

    val savedUrls: StateFlow<SourceUrls> =
        combine(settings.m3uUrl, settings.epgUrl, ::SourceUrls)
            .stateIn(viewModelScope, SharingStarted.Eagerly, SourceUrls(null, null))

    val favorites: StateFlow<Set<String>> =
        settings.favorites.stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    /** has-url? + cached channels + refresh status. A non-empty cache wins over spinner/error. */
    val state: StateFlow<ChannelsUiState> =
        combine(settings.m3uUrl, playlists.channels, refresh) { url, channels, status ->
            when {
                url.isNullOrBlank() -> ChannelsUiState.NeedsUrl
                channels.isNotEmpty() -> ChannelsUiState.Success(channels)
                status is Refresh.Error -> ChannelsUiState.Error(status.error)
                else -> ChannelsUiState.Loading
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, ChannelsUiState.Loading)

    init {
        // Guide from cache first (offline); the network refresh replaces it later.
        viewModelScope.launch { guide.loadCached() }
        viewModelScope.launch {
            savedUrls.collect { (m3u, epgUrl) ->
                currentEpgUrl = epgUrl?.ifBlank { null } ?: DEFAULT_EPG_URL
                when {
                    m3u.isNullOrBlank() -> lastM3u = null
                    m3u != lastM3u -> {
                        lastM3u = m3u
                        refreshChannels(m3u)
                        refreshEpg()
                    }
                    else -> refreshEpg() // only the guide URL changed
                }
            }
        }
    }

    fun saveUrls(m3u: String, epgUrl: String) {
        viewModelScope.launch { settings.setUrls(m3u.trim(), epgUrl.trim()) }
    }

    fun toggleFavorite(channel: ParsedChannel) {
        viewModelScope.launch { settings.toggleFavorite(channel.favoriteKey) }
    }

    fun reload() {
        val url = lastM3u ?: return
        refreshChannels(url)
        refreshEpg()
    }

    private fun refreshChannels(url: String) {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            refresh.value = Refresh.Running
            refresh.value = when (val result = playlists.refresh(url)) {
                is RefreshResult.Updated -> Refresh.Idle
                RefreshResult.EmptyIgnored -> Refresh.Error(LoadError.EmptyPlaylist)
                is RefreshResult.Failed -> Refresh.Error(LoadError.Network(result.cause.message))
            }
        }
    }

    private fun refreshEpg() {
        epgJob?.cancel()
        // Failures keep the previous guide; the notice only appears when no channel has a schedule.
        epgJob = viewModelScope.launch {
            _epgStatus.value = EpgStatus.Loading
            _epgStatus.value = when (val result = guide.refresh(currentEpgUrl)) {
                is RefreshResult.Updated -> EpgStatus.Idle
                RefreshResult.EmptyIgnored -> EpgStatus.Empty
                is RefreshResult.Failed -> EpgStatus.Failed(result.cause.message)
            }
        }
    }

    companion object {
        const val SUGGESTED_URL = "https://iptv-org.github.io/iptv/countries/br.m3u"
        /** Best coverage for the default playlist (175/399 channels) — see .claude/skills/gatonet-smoke-emulator/EPG_SOURCES.md. */
        const val DEFAULT_EPG_URL = "https://marcelinollima.github.io/tv-guia-br/guia.xml.gz"

        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as GatoNetApp).container
                MainViewModel(container.settings, container.playlists, container.epg)
            }
        }
    }
}
