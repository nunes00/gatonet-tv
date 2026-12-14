package app.gatonet.tv.ui

import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

/** Resolves the shared UI strings (Compose Resources) so tests do not hard-code UI copy. */
fun str(id: StringResource, vararg args: Any): String = runBlocking { getString(id, *args) }
