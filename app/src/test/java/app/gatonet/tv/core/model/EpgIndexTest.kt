package app.gatonet.tv.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EpgIndexTest {

    private fun prog(title: String, start: Long, stop: Long) =
        EpgProgramme("ESPN.br", title, null, start, stop, null)

    private val index = EpgIndex(
        mapOf("ESPN.br" to listOf(prog("Manhã", 0, 100), prog("Tarde", 100, 200), prog("Noite", 300, 400))),
    )

    @Test
    fun normalizeStripsIptvOrgFeedSuffix() {
        assertEquals("1001Noites.br", EpgIndex.normalize("1001Noites.br@SD"))
        assertEquals("ESPN.br", EpgIndex.normalize("ESPN.br"))
        assertNull(EpgIndex.normalize(null))
        assertNull(EpgIndex.normalize(""))
        assertNull(EpgIndex.normalize("@HD"))
    }

    @Test
    fun matchesPlaylistIdWithFeedSuffix() {
        assertTrue(index.hasEpg("ESPN.br@HD"))
        assertEquals(3, index.programmesFor("ESPN.br@HD").size)
        assertFalse(index.hasEpg("Globo.br"))
        assertFalse(index.hasEpg(null))
        assertTrue(index.programmesFor("Globo.br").isEmpty())
    }

    @Test
    fun currentUsesHalfOpenInterval() {
        assertEquals("Manhã", index.currentFor("ESPN.br", 0)?.title)
        assertEquals("Tarde", index.currentFor("ESPN.br", 100)?.title) // stop is exclusive
        assertNull(index.currentFor("ESPN.br", 250)) // hole in the guide
        assertNull(index.currentFor("ESPN.br", 400))
    }

    @Test
    fun nextIsFirstProgrammeStartingAfterNow() {
        assertEquals("Tarde", index.nextFor("ESPN.br", 50)?.title)
        assertEquals("Noite", index.nextFor("ESPN.br", 250)?.title)
        assertNull(index.nextFor("ESPN.br", 300))
    }

    @Test
    fun emptyIndex() {
        assertTrue(EpgIndex.EMPTY.isEmpty)
        assertEquals(0, EpgIndex.EMPTY.channelCount)
        assertEquals(1, index.channelCount)
    }

    @Test
    fun guideIdsWithFeedSuffixMatchPlaylistIds() {
        // Guides built with the iptv-org grabber (e.g. tv-guia-br) key channels as "<id>@<feed>".
        val guide = EpgIndex(mapOf("AELatinAmerica.us@Brazil" to listOf(prog("Filme", 0, 100))))
        assertTrue(guide.hasEpg("AELatinAmerica.us@SD"))
        assertTrue(guide.hasEpg("AELatinAmerica.us"))
        assertEquals("Filme", guide.currentFor("AELatinAmerica.us@SD", 50)?.title)
        assertEquals(setOf("AELatinAmerica.us"), guide.byChannel.keys)
    }

    @Test
    fun feedsCollapsingOnTheSameIdAreMergedInOrder() {
        val guide = EpgIndex(
            mapOf(
                "X.br@HD" to listOf(prog("Tarde", 100, 200)),
                "X.br@SD" to listOf(prog("Manhã", 0, 100)),
                "@" to listOf(prog("lixo", 0, 1)), // no id at all: dropped
            ),
        )
        assertEquals(listOf("Manhã", "Tarde"), guide.programmesFor("X.br").map { it.title })
        assertEquals(1, guide.channelCount)
    }
}
