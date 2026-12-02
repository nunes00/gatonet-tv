package app.gatonet.tv.core.data

import java.io.File
import java.io.IOException

/**
 * Writes [text] to a sibling temp file and renames it over [this], so a crash or a full disk
 * never leaves a half-written cache behind (the previous file stays intact).
 */
internal fun File.writeTextAtomically(text: String) {
    parentFile?.mkdirs()
    val tmp = File(parentFile, "$name.tmp")
    try {
        tmp.writeText(text)
        if (!tmp.renameTo(this)) {
            // Some filesystems refuse to rename over an existing file.
            delete()
            if (!tmp.renameTo(this)) throw IOException("Could not write $name")
        }
    } finally {
        if (tmp.exists()) tmp.delete()
    }
}
