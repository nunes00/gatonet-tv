package app.gatonet.tv.core.playlist

import app.gatonet.tv.core.model.ParsedChannel
import app.gatonet.tv.core.model.ParsedPlaylist

/**
 * Tolerant, streaming M3U/M3U8 playlist parser.
 *
 * Supports: #EXTM3U (with url-tvg / x-tvg-url), #EXTINF (tvg-id, tvg-name, tvg-logo,
 * group-title, tvg-chno) and per-channel HTTP headers via #EXTVLCOPT. Stream URLs are
 * preserved exactly as provided. Missing attributes and malformed entries are handled
 * gracefully (an #EXTINF with no following URL is dropped). Pure Kotlin — no Android deps.
 */
object M3uParser {

    private val attrRegex = Regex("([A-Za-z0-9_-]+)=\"([^\"]*)\"")

    fun parse(content: String): ParsedPlaylist {
        var epgUrl: String? = null
        val channels = ArrayList<ParsedChannel>()

        var pendingExtinf: String? = null
        val pendingHeaders = LinkedHashMap<String, String>()

        for (raw in content.lineSequence()) {
            val line = raw.trim()
            if (line.isEmpty()) continue
            when {
                line.startsWith("#EXTM3U") -> {
                    val attrs = parseAttrs(line)
                    epgUrl = (attrs["url-tvg"] ?: attrs["x-tvg-url"])?.ifBlank { null } ?: epgUrl
                }
                line.startsWith("#EXTINF:") -> {
                    pendingExtinf = line
                    pendingHeaders.clear()
                }
                line.startsWith("#EXTVLCOPT:") -> {
                    val opt = line.removePrefix("#EXTVLCOPT:")
                    val key = opt.substringBefore('=', "").trim().lowercase()
                    val value = opt.substringAfter('=', "").trim()
                    if (value.isNotEmpty()) when (key) {
                        "http-user-agent" -> pendingHeaders["User-Agent"] = value
                        "http-referrer", "http-referer" -> pendingHeaders["Referer"] = value
                        "http-origin" -> pendingHeaders["Origin"] = value
                    }
                }
                line.startsWith("#") -> Unit // other directives ignored
                else -> {
                    val extinf = pendingExtinf
                    if (extinf != null) {
                        channels.add(buildChannel(extinf, line, pendingHeaders))
                    }
                    pendingExtinf = null
                    pendingHeaders.clear()
                }
            }
        }
        return ParsedPlaylist(epgUrl = epgUrl, channels = channels)
    }

    private fun parseAttrs(text: String): Map<String, String> =
        attrRegex.findAll(text).associate { it.groupValues[1].lowercase() to it.groupValues[2] }

    private fun buildChannel(
        extinf: String,
        url: String,
        headers: Map<String, String>,
    ): ParsedChannel {
        val content = extinf.removePrefix("#EXTINF:")
        val commaIdx = content.indexOf(',')
        val attrsPart = if (commaIdx >= 0) content.substring(0, commaIdx) else content
        val displayName = if (commaIdx >= 0) content.substring(commaIdx + 1).trim() else ""
        val attrs = parseAttrs(attrsPart)
        return ParsedChannel(
            name = displayName.ifBlank { attrs["tvg-name"].orEmpty() },
            streamUrl = url.trim(),
            tvgId = attrs["tvg-id"]?.ifBlank { null },
            tvgName = attrs["tvg-name"]?.ifBlank { null },
            logoUrl = attrs["tvg-logo"]?.ifBlank { null },
            groupTitle = attrs["group-title"]?.ifBlank { null },
            channelNumber = attrs["tvg-chno"]?.trim()?.toIntOrNull(),
            headers = LinkedHashMap(headers),
        )
    }
}
