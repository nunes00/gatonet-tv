package app.gatonet.tv.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChannelQueriesTest {

    private fun ch(name: String, tvgId: String? = null, group: String? = null, chno: Int? = null) =
        ParsedChannel(name = name, streamUrl = "http://s/$name", tvgId = tvgId, groupTitle = group, channelNumber = chno)

    private val globo = ch("Globo", tvgId = "Globo.br@SD", group = "Abertos")
    private val sbt = ch("SBT", tvgId = "SBT.br", group = "Abertos;Variedades")
    private val espn = ch("ESPN", group = "Esportes")
    private val semGrupo = ch("Local", tvgId = " ")

    @Test
    fun favoriteKeyUsesTvgIdOrFallsBackToName() {
        assertEquals("Globo.br@SD", globo.favoriteKey)
        assertEquals("ESPN", espn.favoriteKey)
        assertEquals("Local", semGrupo.favoriteKey) // blank tvg-id is ignored
    }

    @Test
    fun categoriesSplitOnSemicolonAndTrim() {
        assertEquals(listOf("Abertos", "Variedades"), sbt.categories())
        assertEquals(emptyList<String>(), semGrupo.categories())
        assertEquals(emptyList<String>(), ch("X", group = " ; ").categories())
    }

    @Test
    fun byCategoryNullReturnsEverything() {
        val all = listOf(globo, sbt, espn)
        assertEquals(all, ChannelQueries.byCategory(all, null))
    }

    @Test
    fun byCategoryMatchesAnyOfTheChannelGroups() {
        val all = listOf(globo, sbt, espn)
        assertEquals(listOf(globo, sbt), ChannelQueries.byCategory(all, "Abertos"))
        assertEquals(listOf(sbt), ChannelQueries.byCategory(all, "Variedades"))
        assertTrue(ChannelQueries.byCategory(all, "Inexistente").isEmpty())
    }

    @Test
    fun favoritesOnlyKeepsOrderAndUsesStableKey() {
        val all = listOf(globo, sbt, espn)
        val favorites = setOf("ESPN", "Globo.br@SD", "removido.br")
        assertEquals(listOf(globo, espn), ChannelQueries.favoritesOnly(all, favorites))
        assertTrue(ChannelQueries.favoritesOnly(all, emptySet()).isEmpty())
    }

    @Test
    fun favoriteSurvivesPlaylistReloadWhenKeyIsStable() {
        val reloaded = globo.copy(streamUrl = "http://novo/globo.m3u8", logoUrl = "http://logo")
        assertEquals(listOf(reloaded), ChannelQueries.favoritesOnly(listOf(reloaded), setOf(globo.favoriteKey)))
    }

    @Test
    fun categoryCountsSortedAlphabeticallyNotByCount() {
        val many = listOf(ch("A", group = "Variedades"), ch("B", group = "Variedades"), ch("C", group = "Variedades"))
        val counts = ChannelQueries.categoryCounts(listOf(globo, sbt, espn, semGrupo) + many)
        assertEquals(listOf("Abertos" to 2, "Esportes" to 1, "Variedades" to 4), counts)
    }

    @Test
    fun categoryCountsIgnoreCaseAndAccents() {
        val groups = listOf("music", "Educação", "Esportes", "Animation", "Documentário", "Ébano")
        val counts = ChannelQueries.categoryCounts(groups.map { ch(it, group = it) })
        assertEquals(
            listOf("Animation", "Documentário", "Ébano", "Educação", "Esportes", "music"),
            counts.map { it.first },
        )
    }

    @Test
    fun numberedUsesTvgChnoOrPosition() {
        val numbered = ChannelQueries.numbered(listOf(globo, ch("Canal 50", chno = 50), espn))
        assertEquals(listOf(1, 50, 3), numbered.map { it.number })
    }

    @Test
    fun searchIsCaseInsensitiveAndTrimmed() {
        val items = ChannelQueries.numbered(listOf(globo, sbt, espn))
        assertEquals(listOf("ESPN"), ChannelQueries.search(items, "  esp ").map { it.channel.name })
        assertEquals(items, ChannelQueries.search(items, "   "))
        assertTrue(ChannelQueries.search(items, "zzz").isEmpty())
    }

    @Test
    fun neighborZapsBothWaysAndWraps() {
        val items = ChannelQueries.numbered(listOf(globo, sbt, espn))
        assertEquals("SBT", ChannelQueries.neighbor(items, globo, +1)?.channel?.name)
        assertEquals("ESPN", ChannelQueries.neighbor(items, globo, -1)?.channel?.name) // wraps to the end
        assertEquals("Globo", ChannelQueries.neighbor(items, espn, +1)?.channel?.name) // wraps to the start
        assertEquals(3, ChannelQueries.neighbor(items, sbt, +1)?.number)
    }

    @Test
    fun guideCombinesCategoryFavoritesAndSearchKeepingNumbers() {
        val all = listOf(globo, sbt, espn)
        val favs = setOf(sbt.favoriteKey, espn.favoriteKey)
        assertEquals(listOf("Globo", "SBT", "ESPN"), ChannelQueries.guide(all, favs, false, null, "").map { it.channel.name })
        assertEquals(listOf("SBT"), ChannelQueries.guide(all, favs, true, "Abertos", "").map { it.channel.name })
        val searched = ChannelQueries.guide(all, favs, false, null, "espn")
        assertEquals(listOf(3), searched.map { it.number }) // number from the unsearched list
        assertTrue(ChannelQueries.guide(all, emptySet(), true, null, "").isEmpty())
    }

    @Test
    fun neighborHandlesEmptyListAndUnknownChannel() {
        assertEquals(null, ChannelQueries.neighbor(emptyList(), globo, +1))
        val items = ChannelQueries.numbered(listOf(sbt, espn))
        assertEquals("SBT", ChannelQueries.neighbor(items, globo, +1)?.channel?.name)
    }
}
