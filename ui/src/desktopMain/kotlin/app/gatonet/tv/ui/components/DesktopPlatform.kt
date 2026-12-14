package app.gatonet.tv.ui.components

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Back for the desktop: the window sends Escape (and the mouse's back button) to [dispatch], which
 * runs the most recently registered enabled [PlatformBackHandler] — the same rule as Android's
 * OnBackPressedDispatcher, so the shared screens behave the same. EDT only.
 */
object DesktopBack {
    internal class Entry(var enabled: Boolean, var onBack: () -> Unit)

    private val entries = mutableListOf<Entry>()

    internal fun add(entry: Entry) { entries += entry }

    internal fun remove(entry: Entry) { entries -= entry }

    /** Runs the active handler; false when none is enabled (the window may then ignore the key). */
    fun dispatch(): Boolean {
        val entry = entries.lastOrNull { it.enabled } ?: return false
        entry.onBack()
        return true
    }
}

/** Keeps the display awake while video plays (the desktop app implements it per OS). */
fun interface ScreenAwake {
    fun keepAwake(enabled: Boolean)
}

/** Provided by the desktop app; the default does nothing. */
val LocalScreenAwake = staticCompositionLocalOf { ScreenAwake { } }
