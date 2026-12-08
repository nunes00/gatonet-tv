package app.gatonet.tv.core.model

import java.text.Collator
import java.util.Locale

/** Stable key for favorites: tvg-id when present, else the channel name. */
val ParsedChannel.favoriteKey: String
    get() = tvgId?.ifBlank { null } ?: name

/** Categories of a channel, from `group-title` (iptv-org separates several with ";"). */
fun ParsedChannel.categories(): List<String> =
    groupTitle?.split(';')?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()

/** A channel paired with the number shown in the list (tvg-chno, else its 1-based position). */
data class NumberedChannel(val number: Int, val channel: ParsedChannel)

/** Pure list operations used by the UI (kept here so they are unit-testable). */
object ChannelQueries {

    /** `null` category means "all channels". */
    fun byCategory(channels: List<ParsedChannel>, category: String?): List<ParsedChannel> =
        if (category == null) channels else channels.filter { category in it.categories() }

    fun favoritesOnly(channels: List<ParsedChannel>, favorites: Set<String>): List<ParsedChannel> =
        channels.filter { it.favoriteKey in favorites }

    /**
     * Category name to channel count, in alphabetical order. Ignores case and accents
     * ("Educação" sits between "Documentário" and "Esportes"); names come from the playlist,
     * so the order is the same whatever the UI language.
     */
    fun categoryCounts(channels: List<ParsedChannel>): List<Pair<String, Int>> {
        val collator = Collator.getInstance(Locale.ROOT).apply { strength = Collator.PRIMARY }
        return channels.flatMap { it.categories() }
            .groupingBy { it }
            .eachCount()
            .toList()
            .sortedWith(compareBy<Pair<String, Int>, String>(collator) { it.first }.thenBy { it.first })
    }

    fun numbered(channels: List<ParsedChannel>): List<NumberedChannel> =
        channels.mapIndexed { i, c -> NumberedChannel(c.channelNumber ?: (i + 1), c) }

    /** Case-insensitive name search; a blank query returns everything. */
    fun search(items: List<NumberedChannel>, query: String): List<NumberedChannel> {
        val q = query.trim()
        return if (q.isEmpty()) items else items.filter { it.channel.name.contains(q, ignoreCase = true) }
    }

    /**
     * The main guide's list: favorites (when [favoritesOnly]) or [category], numbered, then
     * narrowed by the search [query]. Numbers come from the list before the search, so a channel
     * keeps its number while the user types.
     */
    fun guide(
        channels: List<ParsedChannel>,
        favorites: Set<String>,
        favoritesOnly: Boolean,
        category: String?,
        query: String,
    ): List<NumberedChannel> {
        val base = byCategory(channels, category).let { if (favoritesOnly) favoritesOnly(it, favorites) else it }
        return search(numbered(base), query)
    }

    /**
     * Channel [delta] steps away from [current] in [items], wrapping around both ends (zap).
     * If [current] is not in the list, zapping starts from its first entry.
     */
    fun neighbor(items: List<NumberedChannel>, current: ParsedChannel, delta: Int): NumberedChannel? {
        if (items.isEmpty()) return null
        val index = items.indexOfFirst { it.channel == current }
        if (index < 0) return items.first()
        return items[Math.floorMod(index + delta, items.size)]
    }
}
