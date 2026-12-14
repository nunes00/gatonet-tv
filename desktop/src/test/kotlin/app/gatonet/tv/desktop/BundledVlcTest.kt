package app.gatonet.tv.desktop

import app.gatonet.tv.desktop.player.BundledVlc
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BundledVlcTest {
    private val resources: File = Files.createTempDirectory("res").toFile()

    @Test
    fun macOsLooksInLib() {
        File(resources, "vlc/lib").mkdirs()
        assertEquals(File(resources, "vlc/lib"), BundledVlc.libDir(resources.path, "Mac OS X"))
    }

    @Test
    fun windowsAndLinuxLookInVlc() {
        File(resources, "vlc").mkdirs()
        assertEquals(File(resources, "vlc"), BundledVlc.libDir(resources.path, "Windows 11"))
        assertEquals(File(resources, "vlc"), BundledVlc.libDir(resources.path, "Linux"))
    }

    @Test
    fun nothingEmbeddedMeansTheSystemVlc() {
        assertNull(BundledVlc.libDir(resources.path, "Linux"))
        assertNull(BundledVlc.libDir(null, "Linux"))
    }
}
