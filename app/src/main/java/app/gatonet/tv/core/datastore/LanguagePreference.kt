package app.gatonet.tv.core.datastore

import android.content.Context
import app.gatonet.tv.core.model.AppLanguage

/**
 * The in-app UI language. Kept in SharedPreferences, not DataStore, because the activity must
 * read it synchronously in `attachBaseContext`, before any coroutine can run.
 */
class LanguagePreference(context: Context) {

    private val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun get(): AppLanguage = AppLanguage.fromTag(prefs.getString(KEY, null))

    /** Written synchronously so the activity recreated right after reads the new value. */
    fun set(language: AppLanguage) {
        prefs.edit().apply {
            if (language.tag == null) remove(KEY) else putString(KEY, language.tag)
        }.commit()
    }

    private companion object {
        const val FILE = "ui_prefs"
        const val KEY = "language"
    }
}
