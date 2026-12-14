package app.gatonet.tv.desktop.player

import java.io.File
import uk.co.caprica.vlcj.factory.discovery.provider.DiscoveryDirectoryProvider

/**
 * The libVLC the installers embed (desktop/vlc/prepare_vlc.sh puts it in the app's resources under
 * `vlc/`). Compose tells the app where its resources are with `compose.application.resources.dir`,
 * in the installed app and in `./gradlew :desktop:run` alike.
 */
object BundledVlc {
    /** Where libvlc sits: `vlc/lib` on macOS (plugins in `vlc/plugins`), `vlc` elsewhere. Pure. */
    fun libDir(resourcesDir: String?, osName: String): File? {
        val vlc = File(resourcesDir ?: return null, "vlc")
        val lib = if (osName.startsWith("Mac", ignoreCase = true)) File(vlc, "lib") else vlc
        return lib.takeIf { it.isDirectory }
    }

    fun libDir(): File? = libDir(System.getProperty("compose.application.resources.dir"), System.getProperty("os.name").orEmpty())
}

/**
 * Makes vlcj's native discovery try the embedded libVLC first (registered in
 * META-INF/services). vlcj's own strategies then set the plugin path next to it. Without an
 * embedded copy (a dev run without prepare_vlc.sh) the next providers find an installed VLC.
 */
class BundledVlcDirectoryProvider : DiscoveryDirectoryProvider {
    override fun priority(): Int = 10 // above all of vlcj's own (config file = 1, the rest below 0)

    override fun directories(): Array<String> = BundledVlc.libDir()?.let { arrayOf(it.absolutePath) } ?: emptyArray()

    override fun supported(): Boolean = BundledVlc.libDir() != null
}
