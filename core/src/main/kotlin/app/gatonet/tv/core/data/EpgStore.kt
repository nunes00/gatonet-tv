package app.gatonet.tv.core.data

import app.gatonet.tv.core.model.EpgIndex
import app.gatonet.tv.core.model.EpgProgramme
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Local cache of the parsed EPG as a JSON file, so the guide also opens offline. */
class EpgStore(
    private val file: File,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    suspend fun load(): EpgIndex = withContext(io) {
        runCatching { if (file.exists()) EpgJson.decode(file.readText()) else EpgIndex.EMPTY }
            .getOrDefault(EpgIndex.EMPTY)
    }

    suspend fun save(index: EpgIndex) {
        withContext(io) { runCatching { file.writeTextAtomically(EpgJson.encode(index)) } }
    }
}

/**
 * JSON (de)serialization of the EPG cache. Keys are the guide channel ids; each programme
 * uses short keys to keep the file small (t=title, d=desc, s=start, e=stop, c=category).
 */
internal object EpgJson {

    fun encode(index: EpgIndex): String {
        val root = JSONObject()
        index.byChannel.forEach { (channelId, programmes) ->
            val arr = JSONArray()
            programmes.forEach { p ->
                arr.put(
                    JSONObject()
                        .put("t", p.title)
                        .put("d", p.desc ?: JSONObject.NULL)
                        .put("s", p.startUtc)
                        .put("e", p.stopUtc)
                        .put("c", p.category ?: JSONObject.NULL),
                )
            }
            root.put(channelId, arr)
        }
        return root.toString()
    }

    fun decode(json: String): EpgIndex {
        val root = JSONObject(json)
        val map = HashMap<String, List<EpgProgramme>>()
        root.keys().forEach { channelId ->
            val arr = root.getJSONArray(channelId)
            map[channelId] = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                EpgProgramme(
                    channelId = channelId,
                    title = o.getString("t"),
                    desc = if (o.isNull("d")) null else o.optString("d").ifBlank { null },
                    startUtc = o.getLong("s"),
                    stopUtc = o.getLong("e"),
                    category = if (o.isNull("c")) null else o.optString("c").ifBlank { null },
                )
            }
        }
        return EpgIndex(map)
    }
}
