package app.gatonet.tv.desktop

import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.ptr.IntByReference

/**
 * The window's title bar in the app's own dark colour, instead of the system's light one.
 *
 * - macOS: the title bar is made transparent and the app draws under it ([macTitleBarHeight] of
 *   background colour keeps the traffic lights off the guide); dark appearance for the buttons.
 * - Windows: DWM's dark title bar (Windows 10 20H1+) and, on Windows 11, the exact background colour.
 * - Linux: the window manager draws the title bar from the system theme; nothing to set.
 */
object TitleBar {
    private val os = System.getProperty("os.name").orEmpty()
    val isMac = os.startsWith("Mac", ignoreCase = true)
    private val isWindows = os.startsWith("Windows", ignoreCase = true)

    /** Height of the macOS title bar the app draws under (the traffic lights sit in it). */
    val macTitleBarHeight: Dp = 28.dp

    /** Before any window exists: the dark macOS appearance (traffic lights, menus, dialogs). */
    fun prepare() {
        if (isMac) System.setProperty("apple.awt.application.appearance", "NSAppearanceNameDarkAqua")
    }

    /** Once the window exists. [background] is 0xRRGGBB. */
    fun apply(window: ComposeWindow, background: Int) {
        when {
            isMac -> window.rootPane.apply {
                putClientProperty("apple.awt.fullWindowContent", true)
                putClientProperty("apple.awt.transparentTitleBar", true)
                putClientProperty("apple.awt.windowTitleVisible", false)
            }
            isWindows -> runCatching { windowsDark(window, background) } // older Windows: stays light
        }
    }

    private interface Dwm : Library {
        fun DwmSetWindowAttribute(hwnd: Pointer, attribute: Int, value: IntByReference, size: Int): Int
    }

    private fun windowsDark(window: ComposeWindow, background: Int) {
        val dwm = Native.load("dwmapi", Dwm::class.java)
        val hwnd = Pointer(window.windowHandle)
        val useDarkMode = 20 // DWMWA_USE_IMMERSIVE_DARK_MODE
        val captionColor = 35 // DWMWA_CAPTION_COLOR (Windows 11)
        dwm.DwmSetWindowAttribute(hwnd, useDarkMode, IntByReference(1), 4)
        dwm.DwmSetWindowAttribute(hwnd, captionColor, IntByReference(colorRef(background)), 4)
    }

    /** 0xRRGGBB → Windows' COLORREF (0x00BBGGRR). Pure. */
    fun colorRef(rgb: Int): Int {
        val r = rgb shr 16 and 0xFF
        val g = rgb shr 8 and 0xFF
        val b = rgb and 0xFF
        return (b shl 16) or (g shl 8) or r
    }
}
