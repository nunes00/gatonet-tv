package app.gatonet.tv.ui

import androidx.annotation.StringRes
import androidx.test.platform.app.InstrumentationRegistry

/** Resolves app strings so tests do not hard-code UI copy. */
fun str(@StringRes id: Int, vararg args: Any): String =
    InstrumentationRegistry.getInstrumentation().targetContext.getString(id, *args)
