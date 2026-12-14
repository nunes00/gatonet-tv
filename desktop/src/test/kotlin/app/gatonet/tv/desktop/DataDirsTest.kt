package app.gatonet.tv.desktop

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class DataDirsTest {
    @Test
    fun macUsesApplicationSupport() {
        assertEquals(
            File("/Users/ana/Library/Application Support/GatoNet TV"),
            DataDirs.forOs("Mac OS X", emptyMap(), "/Users/ana"),
        )
    }

    @Test
    fun windowsUsesAppData() {
        assertEquals(
            File("C:\\Users\\ana\\AppData\\Roaming", "GatoNet TV"),
            DataDirs.forOs("Windows 11", mapOf("APPDATA" to "C:\\Users\\ana\\AppData\\Roaming"), "C:\\Users\\ana"),
        )
    }

    @Test
    fun windowsWithoutAppDataFallsBackToHome() {
        assertEquals(
            File("C:\\Users\\ana\\AppData\\Roaming", "GatoNet TV"),
            DataDirs.forOs("Windows 10", emptyMap(), "C:\\Users\\ana"),
        )
    }

    @Test
    fun linuxFollowsXdgDataHome() {
        assertEquals(File("/data/ana", "gatonet-tv"), DataDirs.forOs("Linux", mapOf("XDG_DATA_HOME" to "/data/ana"), "/home/ana"))
    }

    @Test
    fun linuxDefaultsToLocalShare() {
        assertEquals(File("/home/ana/.local/share", "gatonet-tv"), DataDirs.forOs("Linux", mapOf("XDG_DATA_HOME" to ""), "/home/ana"))
    }
}
