package app.gatonet.tv.core.data

import app.gatonet.tv.core.model.ParsedChannel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ChannelStoreTest {

    @get:Rule val tmp = TemporaryFolder()

    private val full = ParsedChannel(
        name = "Globo",
        streamUrl = "http://s/globo.m3u8?token=a&b=c",
        tvgId = "Globo.br@SD",
        tvgName = "Globo",
        logoUrl = "http://logo/globo.png",
        groupTitle = "Abertos;Variedades",
        channelNumber = 5,
        headers = mapOf("User-Agent" to "VLC/3", "Referer" to "http://ref/"),
    )
    private val minimal = ParsedChannel(name = "Mínimo ção", streamUrl = "http://s/min")

    private fun store(file: File = File(tmp.root, "channels.json")) = ChannelStore(file, Dispatchers.Unconfined)

    @Test
    fun jsonRoundTripPreservesEveryField() {
        val list = listOf(full, minimal)
        assertEquals(list, ChannelJson.decode(ChannelJson.encode(list)))
    }

    @Test
    fun missingFileMeansEmptyCache() = runBlocking {
        assertEquals(emptyList<ParsedChannel>(), store().channels.first())
    }

    @Test
    fun corruptFileMeansEmptyCacheInsteadOfCrash() = runBlocking {
        val file = tmp.newFile("channels.json").apply { writeText("{not json") }
        assertEquals(emptyList<ParsedChannel>(), store(file).channels.first())
    }

    @Test
    fun saveIsVisibleToCollectorsAndToANewInstance() = runBlocking {
        val file = File(tmp.root, "channels.json")
        val first = store(file)
        first.save(listOf(full))
        assertEquals(listOf(full), first.channels.first())
        // Simulates an app restart: a fresh store reads what the previous one wrote.
        assertEquals(listOf(full), store(file).channels.first())
    }

    @Test
    fun atomicWriteLeavesNoTempFile() = runBlocking {
        val file = File(tmp.root, "channels.json")
        store(file).save(listOf(minimal))
        assertTrue(file.exists())
        assertFalse(File(tmp.root, "channels.json.tmp").exists())
    }
}
