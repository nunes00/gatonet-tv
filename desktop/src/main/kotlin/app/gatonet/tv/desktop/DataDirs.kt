package app.gatonet.tv.desktop

import java.io.File

/**
 * Where the app keeps its files (channel/guide caches, settings, language) on each OS, following
 * each platform's convention for per-user application data. Pure: OS name, environment and home
 * come in as arguments, so it is tested without touching the real machine.
 */
object DataDirs {
    const val APP_DIR = "GatoNet TV"
    const val APP_DIR_LINUX = "gatonet-tv"

    fun forOs(osName: String, env: Map<String, String>, home: String): File {
        val os = osName.lowercase()
        return when {
            os.startsWith("mac") || os.startsWith("darwin") ->
                File(home, "Library/Application Support/$APP_DIR")
            os.startsWith("windows") ->
                File(env["APPDATA"]?.takeIf { it.isNotBlank() } ?: "$home\\AppData\\Roaming", APP_DIR)
            else ->
                File(env["XDG_DATA_HOME"]?.takeIf { it.isNotBlank() } ?: "$home/.local/share", APP_DIR_LINUX)
        }
    }

    /** This machine's directory, created if missing. */
    fun current(): File =
        forOs(System.getProperty("os.name"), System.getenv(), System.getProperty("user.home")).apply { mkdirs() }
}
