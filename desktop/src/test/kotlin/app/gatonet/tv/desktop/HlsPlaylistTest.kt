package app.gatonet.tv.desktop

import app.gatonet.tv.desktop.player.HlsPlaylist
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HlsPlaylistTest {
    // Shape of the master seen on the M1: the broken "Source" variant declares the lowest bandwidth.
    private val master = """
        #EXTM3U
        #EXT-X-VERSION:3
        #EXT-X-STREAM-INF:BANDWIDTH=140800,RESOLUTION=1280x720,CODECS="avc1.42c01f,mp4a.40.2"
        Source.m3u8

        #EXT-X-STREAM-INF:BANDWIDTH=360800,RESOLUTION=284x160,CODECS="avc1.42c00c,mp4a.40.2"
        160p.m3u8

        #EXT-X-STREAM-INF:BANDWIDTH=1240800,RESOLUTION=854x480,CODECS="avc1.42c01f,mp4a.40.2"
        https://cdn.example.test/live/480p.m3u8
    """.trimIndent().replace("\n", "\r\n") // that server sends CRLF

    @Test
    fun variantsComeHighestBandwidthFirstAndResolved() {
        assertEquals(
            listOf(
                "https://cdn.example.test/live/480p.m3u8",
                "https://example.test/hls/160p.m3u8",
                "https://example.test/hls/Source.m3u8",
            ),
            HlsPlaylist.variants(master, "https://example.test/hls/playlist.m3u8"),
        )
    }

    @Test
    fun aMediaPlaylistHasNoVariants() {
        assertEquals(emptyList<String>(), HlsPlaylist.variants("#EXTM3U\n#EXTINF:4.0,\nseg1.ts\n", "https://example.test/a.m3u8"))
    }

    @Test
    fun lastSegmentIsTheNewest() {
        val media = "#EXTM3U\r\n#EXT-X-TARGETDURATION:4\r\n#EXTINF:4.0,\r\nseg17333.ts\r\n#EXTINF:4.0,\r\nseg17334.ts\r\n"
        assertEquals("https://example.test/hls/seg17334.ts", HlsPlaylist.lastSegment(media, "https://example.test/hls/480p.m3u8"))
        assertNull(HlsPlaylist.lastSegment("#EXTM3U\n", "https://example.test/a.m3u8"))
    }
}
