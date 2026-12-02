package app.gatonet.tv.core.model

/** One channel entry parsed from an M3U playlist (stream URL preserved verbatim). */
data class ParsedChannel(
    val name: String,
    val streamUrl: String,
    val tvgId: String? = null,
    val tvgName: String? = null,
    val logoUrl: String? = null,
    val groupTitle: String? = null,
    val channelNumber: Int? = null,
    val headers: Map<String, String> = emptyMap(),
)

/** Result of parsing an M3U playlist: optional EPG URL + the channels. */
data class ParsedPlaylist(
    val epgUrl: String? = null,
    val channels: List<ParsedChannel> = emptyList(),
)
