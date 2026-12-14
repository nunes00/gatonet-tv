package app.gatonet.tv.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppLanguageTest {

    @Test
    fun everyLanguageRoundTripsThroughItsTag() {
        AppLanguage.entries.forEach { assertEquals(it, AppLanguage.fromTag(it.tag)) }
    }

    @Test
    fun missingOrUnknownTagFollowsTheSystem() {
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTag(null))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTag("fr"))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTag(""))
    }

    @Test
    fun systemForcesNoLocaleAndPortugueseIsBrazilian() {
        assertNull(AppLanguage.SYSTEM.locale)
        assertEquals("en", AppLanguage.ENGLISH.locale?.language)
        assertEquals("pt", AppLanguage.PORTUGUESE.locale?.language)
        assertEquals("BR", AppLanguage.PORTUGUESE.locale?.country)
    }
}
