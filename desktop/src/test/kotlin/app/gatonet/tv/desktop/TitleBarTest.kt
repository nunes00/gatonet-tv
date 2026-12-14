package app.gatonet.tv.desktop

import org.junit.Assert.assertEquals
import org.junit.Test

class TitleBarTest {
    @Test
    fun colorRefSwapsRedAndBlue() {
        assertEquals(0x00100E0E, TitleBar.colorRef(0x0E0E10)) // the app background
        assertEquals(0x00FF0000, TitleBar.colorRef(0x0000FF))
    }
}
