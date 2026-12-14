package app.gatonet.tv.core.data

import app.gatonet.tv.core.model.ParsedChannel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Local persistence of the channel list as a JSON file (no annotation processor needed).
 * Gives the same user benefit as a DB: the list appears instantly on launch and works
 * offline. (Room is blocked on this AGP 9.5 + KSP toolchain; this is the stopgap.)
 *
 * The file is read lazily on [io] the first time [channels] is collected — never on the
 * main thread — and writes are atomic.
 */
class ChannelStore(
    private val file: File,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val mutex = Mutex()
    private val cache = MutableStateFlow<List<ParsedChannel>?>(null)

    /** Cached channels; emits the file contents first, then every successful [save]. */
    val channels: Flow<List<ParsedChannel>> = flow {
        ensureLoaded()
        emitAll(cache.filterNotNull())
    }

    /** Persists [list] and publishes it. A failed disk write still updates the session's list. */
    suspend fun save(list: List<ParsedChannel>) {
        mutex.withLock {
            withContext(io) { runCatching { file.writeTextAtomically(ChannelJson.encode(list)) } }
            cache.value = list
        }
    }

    private suspend fun ensureLoaded() {
        if (cache.value != null) return
        mutex.withLock {
            if (cache.value == null) {
                cache.value = withContext(io) {
                    runCatching { if (file.exists()) ChannelJson.decode(file.readText()) else emptyList() }
                        .getOrDefault(emptyList())
                }
            }
        }
    }
}

/** JSON (de)serialization of the channel cache. */
internal object ChannelJson {

    fun encode(list: List<ParsedChannel>): String {
        val arr = JSONArray()
        list.forEach { c ->
            val headers = JSONObject()
            c.headers.forEach { (k, v) -> headers.put(k, v) }
            arr.put(
                JSONObject()
                    .put("name", c.name)
                    .put("streamUrl", c.streamUrl)
                    .put("tvgId", c.tvgId ?: JSONObject.NULL)
                    .put("tvgName", c.tvgName ?: JSONObject.NULL)
                    .put("logoUrl", c.logoUrl ?: JSONObject.NULL)
                    .put("groupTitle", c.groupTitle ?: JSONObject.NULL)
                    .put("channelNumber", c.channelNumber ?: JSONObject.NULL)
                    .put("headers", headers),
            )
        }
        return arr.toString()
    }

    fun decode(json: String): List<ParsedChannel> {
        val arr = JSONArray(json)
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val headersObj = o.optJSONObject("headers") ?: JSONObject()
            val headers = headersObj.keys().asSequence().associateWith { headersObj.getString(it) }
            ParsedChannel(
                name = o.getString("name"),
                streamUrl = o.getString("streamUrl"),
                tvgId = o.optStringOrNull("tvgId"),
                tvgName = o.optStringOrNull("tvgName"),
                logoUrl = o.optStringOrNull("logoUrl"),
                groupTitle = o.optStringOrNull("groupTitle"),
                channelNumber = if (o.isNull("channelNumber")) null else o.optInt("channelNumber"),
                headers = headers,
            )
        }
    }

    private fun JSONObject.optStringOrNull(key: String): String? =
        if (isNull(key)) null else optString(key).ifBlank { null }
}
