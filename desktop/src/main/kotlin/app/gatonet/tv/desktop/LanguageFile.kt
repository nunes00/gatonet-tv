package app.gatonet.tv.desktop

import app.gatonet.tv.core.model.AppLanguage
import java.io.File
import java.util.Properties

/** The in-app UI language on the desktop (Android: `LanguagePreference`), read synchronously at start. */
class LanguageFile(private val file: File) {

    fun get(): AppLanguage = AppLanguage.fromTag(load().getProperty(KEY))

    fun set(language: AppLanguage) {
        val props = load()
        if (language.tag == null) props.remove(KEY) else props.setProperty(KEY, language.tag)
        file.parentFile?.mkdirs()
        file.outputStream().use { props.store(it, null) }
    }

    private fun load() = Properties().apply {
        if (file.isFile) file.inputStream().use(::load)
    }

    private companion object {
        const val KEY = "language"
    }
}
