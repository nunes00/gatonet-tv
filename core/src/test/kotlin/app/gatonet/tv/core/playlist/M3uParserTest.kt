package app.gatonet.tv.core.playlist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class M3uParserTest {

    @Test
    fun parsesValidPlaylistWithAttributes() {
        val m3u = """
            #EXTM3U url-tvg="http://epg.example/guide.xml"
            #EXTINF:-1 tvg-id="globo.br" tvg-name="Globo" tvg-logo="http://logo/globo.png" group-title="Abertos",TV Globo
            http://stream.example/globo.m3u8
            #EXTINF:-1 tvg-id="sbt.br" group-title="Abertos",SBT
            http://stream.example/sbt.m3u8
        """.trimIndent()

        val result = M3uParser.parse(m3u)

        assertEquals("http://epg.example/guide.xml", result.epgUrl)
        assertEquals(2, result.channels.size)
        val globo = result.channels[0]
        assertEquals("TV Globo", globo.name)
        assertEquals("globo.br", globo.tvgId)
        assertEquals("Globo", globo.tvgName)
        assertEquals("http://logo/globo.png", globo.logoUrl)
        assertEquals("Abertos", globo.groupTitle)
        assertEquals("http://stream.example/globo.m3u8", globo.streamUrl)
    }

    @Test
    fun emptyPlaylistHasNoChannels() {
        val result = M3uParser.parse("#EXTM3U\n")
        assertEquals(0, result.channels.size)
        assertNull(result.epgUrl)
    }

    @Test
    fun handlesMissingMetadata() {
        val m3u = "#EXTM3U\n#EXTINF:-1,Canal Simples\nhttp://s/x.ts\n"
        val result = M3uParser.parse(m3u)
        assertEquals(1, result.channels.size)
        val ch = result.channels[0]
        assertEquals("Canal Simples", ch.name)
        assertNull(ch.tvgId)
        assertNull(ch.logoUrl)
        assertNull(ch.groupTitle)
        assertNull(ch.channelNumber)
    }

    @Test
    fun extractsEpgFromXTvgUrlFallback() {
        val m3u = "#EXTM3U x-tvg-url=\"http://epg/x.xml\"\n#EXTINF:-1,A\nhttp://s/a\n"
        assertEquals("http://epg/x.xml", M3uParser.parse(m3u).epgUrl)
    }

    @Test
    fun preservesStreamUrlWithQueryVerbatim() {
        val url = "http://s.example/live?token=AbC123&user=x&ext=.m3u8"
        val m3u = "#EXTM3U\n#EXTINF:-1,A\n$url\n"
        assertEquals(url, M3uParser.parse(m3u).channels[0].streamUrl)
    }

    @Test
    fun parsesVlcOptHeaders() {
        val m3u = """
            #EXTM3U
            #EXTINF:-1,Com Header
            #EXTVLCOPT:http-user-agent=MyPlayer/1.0
            #EXTVLCOPT:http-referrer=http://ref.example/
            http://s/withheader.ts
        """.trimIndent()
        val ch = M3uParser.parse(m3u).channels[0]
        assertEquals("MyPlayer/1.0", ch.headers["User-Agent"])
        assertEquals("http://ref.example/", ch.headers["Referer"])
    }

    @Test
    fun skipsMalformedEntryWithoutUrl() {
        val m3u = """
            #EXTM3U
            #EXTINF:-1,Sem URL
            #EXTINF:-1,Com URL
            http://s/ok.ts
        """.trimIndent()
        val result = M3uParser.parse(m3u)
        assertEquals(1, result.channels.size)
        assertEquals("Com URL", result.channels[0].name)
    }

    @Test
    fun handlesUtf8AndDuplicates() {
        val m3u = """
            #EXTM3U
            #EXTINF:-1,Canção & Notícias ção
            http://s/a.ts
            #EXTINF:-1,Canção & Notícias ção
            http://s/a.ts
        """.trimIndent()
        val result = M3uParser.parse(m3u)
        assertEquals(2, result.channels.size)
        assertEquals("Canção & Notícias ção", result.channels[0].name)
        assertTrue(result.channels[0].name == result.channels[1].name)
    }

    @Test
    fun parsesChannelNumberFromTvgChno() {
        val m3u = "#EXTM3U\n#EXTINF:-1 tvg-chno=\"12\",Doze\nhttp://s/12.ts\n"
        assertEquals(12, M3uParser.parse(m3u).channels[0].channelNumber)
    }

    @Test
    fun ignoresBlankLinesAndUnknownDirectives() {
        val m3u = """
            #EXTM3U

            #EXTGRP:News
            #EXTINF:-1,Canal

            http://s/canal.ts
        """.trimIndent()
        val result = M3uParser.parse(m3u)
        assertEquals(1, result.channels.size)
        assertEquals("Canal", result.channels[0].name)
    }
}
