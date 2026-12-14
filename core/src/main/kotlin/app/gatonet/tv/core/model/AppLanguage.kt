package app.gatonet.tv.core.model

import java.util.Locale

/**
 * UI language chosen inside the app. [SYSTEM] follows the device; the others override it, so a
 * TV whose system is in English can still show the app in Portuguese (Android 11 has no
 * per-app language setting).
 */
enum class AppLanguage(val tag: String?) {
    SYSTEM(null),
    ENGLISH("en"),
    PORTUGUESE("pt-BR");

    /** Locale to force on the UI, or null to keep the device's. */
    val locale: Locale? get() = tag?.let(Locale::forLanguageTag)

    companion object {
        /** Stored tag → language; anything unknown (or nothing stored) means [SYSTEM]. */
        fun fromTag(tag: String?): AppLanguage = entries.firstOrNull { it.tag != null && it.tag == tag } ?: SYSTEM
    }
}
