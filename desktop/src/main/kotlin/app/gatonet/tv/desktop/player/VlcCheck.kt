package app.gatonet.tv.desktop.player

import java.io.File
import uk.co.caprica.vlcj.factory.MediaPlayerFactory

/**
 * `GatoNet TV --check-vlc`: loads libVLC the way the player does and checks its plugins load (audio
 * outputs only exist then), without a window. The release workflow runs it on every installer's app,
 * so a broken embedded libVLC fails the build instead of the user's first channel. Exit code 0 = ok.
 * The result also goes to `gatonet-vlc-check.txt` in the working directory: a Windows GUI app has no
 * console to print to.
 */
object VlcCheck {
    fun run(): Int {
        val report = StringBuilder()
        val ok = runCatching {
            val factory = MediaPlayerFactory("--quiet")
            try {
                val outputs = factory.audio().audioOutputs().map { it.name }
                val embedded = BundledVlc.libDir()
                report.appendLine("libVLC ${factory.application().version()}")
                report.appendLine("embedded: ${embedded != null}")
                report.appendLine("audio outputs: ${outputs.joinToString()}")
                embedded != null && outputs.isNotEmpty()
            } finally {
                factory.release()
            }
        }.getOrElse { e ->
            report.appendLine("failed: $e")
            false
        }
        report.appendLine(if (ok) "OK" else "FAILED")
        print(report)
        runCatching { File("gatonet-vlc-check.txt").writeText(report.toString()) }
        return if (ok) 0 else 1
    }
}
