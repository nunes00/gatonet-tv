package app.gatonet.tv.core.model

/** One EPG programme (times are epoch millis, UTC). */
data class EpgProgramme(
    val channelId: String,
    val title: String,
    val desc: String?,
    val startUtc: Long,
    val stopUtc: Long,
    val category: String?,
)

/**
 * Parsed guide, keyed by normalized channel id (e.g. "ESPN.br"). The iptv-org "@feed" suffix is
 * stripped on **both** sides: from the playlist tvg-id ("ESPN.br@HD") and from the guide's own
 * channel id — guides built with the iptv-org grabber use ids like "AELatinAmerica.us@Brazil".
 * If several guide feeds collapse onto the same id, their programmes are merged by start time.
 */
class EpgIndex(byChannel: Map<String, List<EpgProgramme>>) {

    val byChannel: Map<String, List<EpgProgramme>> = normalizeKeys(byChannel)

    val isEmpty: Boolean get() = byChannel.isEmpty()
    val channelCount: Int get() = byChannel.size

    fun programmesFor(tvgId: String?): List<EpgProgramme> =
        byChannel[normalize(tvgId)] ?: emptyList()

    fun currentFor(tvgId: String?, nowMs: Long): EpgProgramme? =
        programmesFor(tvgId).firstOrNull { nowMs >= it.startUtc && nowMs < it.stopUtc }

    fun nextFor(tvgId: String?, nowMs: Long): EpgProgramme? =
        programmesFor(tvgId).firstOrNull { it.startUtc > nowMs }

    fun hasEpg(tvgId: String?): Boolean = normalize(tvgId)?.let { byChannel.containsKey(it) } == true

    companion object {
        val EMPTY = EpgIndex(emptyMap())
        fun normalize(id: String?): String? = id?.substringBefore('@')?.takeIf { it.isNotBlank() }

        private fun normalizeKeys(raw: Map<String, List<EpgProgramme>>): Map<String, List<EpgProgramme>> {
            if (raw.keys.all { normalize(it) == it }) return raw // common case: nothing to do
            val out = LinkedHashMap<String, List<EpgProgramme>>()
            raw.forEach { (key, programmes) ->
                val id = normalize(key) ?: return@forEach
                val existing = out[id]
                out[id] = if (existing == null) programmes else (existing + programmes).sortedBy { it.startUtc }
            }
            return out
        }
    }
}
