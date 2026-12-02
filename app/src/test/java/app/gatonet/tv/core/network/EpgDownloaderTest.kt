package app.gatonet.tv.core.network

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream

class EpgDownloaderTest {

    private val xml = "<tv><programme channel=\"Canal.br\"><title>Programação</title></programme></tv>"

    @Test
    fun plainBodyIsDecodedAsUtf8() {
        assertEquals(xml, EpgDownloader.decodeBody(xml.toByteArray(Charsets.UTF_8)))
    }

    @Test
    fun gzipBodyIsDetectedByMagicBytesAndInflated() {
        val gz = ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { it.write(xml.toByteArray()) } }.toByteArray()
        assertEquals(xml, EpgDownloader.decodeBody(gz))
    }

    @Test
    fun tinyBodiesAreNotMistakenForGzip() {
        assertEquals("", EpgDownloader.decodeBody(ByteArray(0)))
        assertEquals("x", EpgDownloader.decodeBody(byteArrayOf('x'.code.toByte())))
    }
}
