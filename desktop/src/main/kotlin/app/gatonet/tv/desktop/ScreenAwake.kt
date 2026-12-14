package app.gatonet.tv.desktop

import app.gatonet.tv.ui.components.ScreenAwake
import com.sun.jna.platform.win32.Kernel32
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

/**
 * Keeps the display awake while video plays — watching is "idle" for the OS, as on the TV. One
 * mechanism per OS, each released as soon as playback stops:
 * - macOS: a `caffeinate -d -w <pid>` child (also ends by itself if the app dies);
 * - Windows: `SetThreadExecutionState(ES_CONTINUOUS | ES_DISPLAY_REQUIRED)` on the EDT (via JNA,
 *   which vlcj already brings);
 * - Linux: `xdg-screensaver reset` every 30 s (works across desktops; absent tool = no-op).
 * Called on the EDT. Failures are ignored: a screensaver is never worth breaking playback.
 */
class DesktopScreenAwake(osName: String = System.getProperty("os.name")) : ScreenAwake {
    private val os = osName.lowercase()
    private var awake = false
    private var caffeinate: Process? = null
    private var linuxTimer: ScheduledFuture<*>? = null
    private val scheduler by lazy {
        Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "screen-awake").apply { isDaemon = true } }
    }

    override fun keepAwake(enabled: Boolean) {
        if (enabled == awake) return
        awake = enabled
        runCatching {
            when {
                os.startsWith("mac") -> mac(enabled)
                os.startsWith("windows") -> windows(enabled)
                else -> linux(enabled)
            }
        }
    }

    private fun mac(enabled: Boolean) {
        caffeinate?.destroy()
        caffeinate = if (enabled) {
            ProcessBuilder("caffeinate", "-d", "-w", ProcessHandle.current().pid().toString()).start()
        } else null
    }

    private fun windows(enabled: Boolean) {
        val flags = if (enabled) ES_CONTINUOUS or ES_DISPLAY_REQUIRED else ES_CONTINUOUS
        Kernel32.INSTANCE.SetThreadExecutionState(flags)
    }

    private fun linux(enabled: Boolean) {
        linuxTimer?.cancel(false)
        linuxTimer = if (enabled) {
            scheduler.scheduleAtFixedRate({
                runCatching { ProcessBuilder("xdg-screensaver", "reset").start().waitFor(5, TimeUnit.SECONDS) }
            }, 0, 30, TimeUnit.SECONDS)
        } else null
    }

    private companion object {
        const val ES_CONTINUOUS = 0x80000000.toInt()
        const val ES_DISPLAY_REQUIRED = 0x00000002
    }
}
