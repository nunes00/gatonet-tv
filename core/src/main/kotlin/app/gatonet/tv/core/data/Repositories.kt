package app.gatonet.tv.core.data

import app.gatonet.tv.core.epg.XmltvParser
import app.gatonet.tv.core.model.EpgIndex
import app.gatonet.tv.core.model.EpgProgramme
import app.gatonet.tv.core.model.ParsedChannel
import app.gatonet.tv.core.model.ParsedPlaylist
import app.gatonet.tv.core.network.TextFetcher
import app.gatonet.tv.core.playlist.M3uParser
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

/** Outcome of a refresh. The cache is replaced only on [Updated] (validate-then-swap). */
sealed interface RefreshResult {
    data class Updated(val count: Int) : RefreshResult

    /** Download and parse worked but produced nothing: the previous cache is kept. */
    data object EmptyIgnored : RefreshResult

    /** Download or parse failed: the previous cache is kept. */
    data class Failed(val cause: Throwable) : RefreshResult
}

/** Channel list: served from the local cache, refreshed from the playlist URL. */
class PlaylistRepository(
    private val fetcher: TextFetcher,
    private val store: ChannelStore,
    private val parse: (String) -> ParsedPlaylist = M3uParser::parse,
    private val cpu: CoroutineDispatcher = Dispatchers.Default,
) {
    val channels: Flow<List<ParsedChannel>> get() = store.channels

    suspend fun refresh(url: String): RefreshResult = guarded {
        val channels = withContext(cpu) { parse(fetcher.fetch(url)).channels }
        if (channels.isEmpty()) {
            RefreshResult.EmptyIgnored
        } else {
            store.save(channels)
            RefreshResult.Updated(channels.size)
        }
    }
}

/**
 * Programme guide: [index] starts from the local cache and is replaced only by a successful,
 * non-empty refresh. A late cache read never overwrites a fresher network result.
 */
class EpgRepository(
    private val fetcher: TextFetcher,
    private val store: EpgStore,
    /** XMLTV → programmes by channel; the platform supplies the XML pull parser (see [XmltvParser]). */
    private val parse: (String) -> Map<String, List<EpgProgramme>>,
    private val cpu: CoroutineDispatcher = Dispatchers.Default,
) {
    private val _index = MutableStateFlow(EpgIndex.EMPTY)
    val index: StateFlow<EpgIndex> = _index.asStateFlow()

    suspend fun loadCached() {
        val cached = store.load()
        if (!cached.isEmpty) _index.compareAndSet(EpgIndex.EMPTY, cached)
    }

    suspend fun refresh(url: String): RefreshResult = guarded {
        val parsed = withContext(cpu) { EpgIndex(parse(fetcher.fetch(url))) }
        if (parsed.isEmpty) {
            RefreshResult.EmptyIgnored
        } else {
            store.save(parsed)
            _index.value = parsed
            RefreshResult.Updated(parsed.channelCount)
        }
    }
}

/** Maps any failure to [RefreshResult.Failed] but never swallows coroutine cancellation. */
private inline fun guarded(block: () -> RefreshResult): RefreshResult =
    try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        RefreshResult.Failed(e)
    }
