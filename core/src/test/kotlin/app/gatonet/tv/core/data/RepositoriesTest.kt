package app.gatonet.tv.core.data

import app.gatonet.tv.core.model.ParsedChannel
import app.gatonet.tv.core.network.TextFetcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.kxml2.io.KXmlParser
import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException

/** Reload suite: a refresh replaces the cache only when it succeeds with content. */
class RepositoriesTest {

    @get:Rule val tmp = TemporaryFolder()

    private val io = Dispatchers.Unconfined

    private val previous = listOf(ParsedChannel(name = "Antigo", streamUrl = "http://s/antigo"))

    private val validM3u = """
        #EXTM3U
        #EXTINF:-1 tvg-id="A.br",Canal A
        http://s/a
        #EXTINF:-1 tvg-id="B.br",Canal B
        http://s/b
    """.trimIndent()

    private val validXml = """
        <tv><programme start="20261119120000 +0000" stop="20261119130000 +0000" channel="A.br"><title>Jornal</title></programme></tv>
    """.trimIndent()

    private fun fetcherReturning(body: String) = TextFetcher { body }
    private fun fetcherThrowing(e: Exception) = TextFetcher { throw e }

    private suspend fun playlistRepo(fetcher: TextFetcher): Pair<PlaylistRepository, ChannelStore> {
        val store = ChannelStore(File(tmp.root, "channels.json"), io).also { it.save(previous) }
        return PlaylistRepository(fetcher, store, cpu = io) to store
    }

    private fun epgRepo(fetcher: TextFetcher, store: EpgStore = EpgStore(File(tmp.root, "epg.json"), io)) =
        EpgRepository(fetcher, store, parse = { app.gatonet.tv.core.epg.XmltvParser.parse(it) { KXmlParser() } }, cpu = io)

    // ---- Playlist ----

    @Test
    fun playlistSuccessReplacesCache() = runBlocking {
        val (repo, store) = playlistRepo(fetcherReturning(validM3u))
        assertEquals(RefreshResult.Updated(2), repo.refresh("http://x"))
        assertEquals(listOf("Canal A", "Canal B"), store.channels.first().map { it.name })
    }

    @Test
    fun playlistHttpErrorKeepsPrevious() = runBlocking {
        val (repo, store) = playlistRepo(fetcherThrowing(IOException("HTTP 404")))
        val result = repo.refresh("http://x")
        assertTrue(result is RefreshResult.Failed)
        assertEquals("HTTP 404", (result as RefreshResult.Failed).cause.message)
        assertEquals(previous, store.channels.first())
    }

    @Test
    fun playlistTimeoutKeepsPrevious() = runBlocking {
        val (repo, store) = playlistRepo(fetcherThrowing(SocketTimeoutException("timeout")))
        assertTrue(repo.refresh("http://x") is RefreshResult.Failed)
        assertEquals(previous, store.channels.first())
    }

    @Test
    fun playlistWithoutChannelsKeepsPrevious() = runBlocking {
        val (repo, store) = playlistRepo(fetcherReturning("#EXTM3U\n"))
        assertEquals(RefreshResult.EmptyIgnored, repo.refresh("http://x"))
        assertEquals(previous, store.channels.first())
    }

    @Test
    fun playlistGarbageKeepsPrevious() = runBlocking {
        val (repo, store) = playlistRepo(fetcherReturning("<html>Not Found</html>"))
        assertEquals(RefreshResult.EmptyIgnored, repo.refresh("http://x"))
        assertEquals(previous, store.channels.first())
    }

    @Test
    fun playlistFailedSaveSurvivesRestart() = runBlocking {
        val (repo, _) = playlistRepo(fetcherThrowing(IOException("offline")))
        repo.refresh("http://x")
        assertEquals(previous, ChannelStore(File(tmp.root, "channels.json"), io).channels.first())
    }

    @Test(expected = CancellationException::class)
    fun cancellationIsNotReportedAsFailure() = runBlocking<Unit> {
        val (repo, _) = playlistRepo(fetcherThrowing(CancellationException("cancelled")))
        repo.refresh("http://x")
    }

    // ---- EPG ----

    @Test
    fun epgSuccessPublishesAndPersists() = runBlocking {
        val store = EpgStore(File(tmp.root, "epg.json"), io)
        val repo = epgRepo(fetcherReturning(validXml), store)
        assertEquals(RefreshResult.Updated(1), repo.refresh("http://x"))
        assertEquals("Jornal", repo.index.value.programmesFor("A.br@SD").single().title)
        assertEquals(1, store.load().channelCount)
    }

    @Test
    fun epgFailureOrEmptyKeepsPreviousGuide() = runBlocking {
        val store = EpgStore(File(tmp.root, "epg.json"), io)
        epgRepo(fetcherReturning(validXml), store).refresh("http://x")

        val failing = epgRepo(fetcherThrowing(IOException("HTTP 500")), store).apply { loadCached() }
        val before = failing.index.value
        assertTrue(failing.refresh("http://x") is RefreshResult.Failed)
        assertSame(before, failing.index.value)

        val empty = epgRepo(fetcherReturning("<tv></tv>"), store)
        assertEquals(RefreshResult.EmptyIgnored, empty.refresh("http://x"))
        assertEquals(1, store.load().channelCount) // cache on disk untouched
    }

    @Test
    fun epgMalformedXmlIsAFailure() = runBlocking {
        val mismatched = "<tv><programme channel=\"c\"><title>x</tv>"
        assertTrue(epgRepo(fetcherReturning(mismatched)).refresh("http://x") is RefreshResult.Failed)
    }

    @Test
    fun epgTruncatedXmlNeverReplacesTheGuide() = runBlocking {
        val repo = epgRepo(fetcherReturning("<tv><programme>"))
        val result = repo.refresh("http://x")
        assertTrue(result !is RefreshResult.Updated)
        assertTrue(repo.index.value.isEmpty)
    }

    @Test
    fun lateCacheReadDoesNotOverwriteFresherGuide() = runBlocking {
        val store = EpgStore(File(tmp.root, "epg.json"), io)
        epgRepo(fetcherReturning(validXml), store).refresh("http://x") // cache on disk: "Jornal"

        val newer = validXml.replace("Jornal", "Novela")
        val repo = epgRepo(fetcherReturning(newer), store)
        repo.refresh("http://x")
        repo.loadCached() // arrives after the network result
        assertEquals("Novela", repo.index.value.programmesFor("A.br").single().title)
    }
}
