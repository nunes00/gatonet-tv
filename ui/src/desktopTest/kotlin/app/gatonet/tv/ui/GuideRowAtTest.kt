package app.gatonet.tv.ui

import app.gatonet.tv.ui.guide.guideRowAt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

// Rows are 44dp, the focused one (the panel) 150dp, anchored on the 3rd slot.
class GuideRowAtTest {
    @Test
    fun rowsAboveThePanel() {
        assertEquals(0, guideRowAt(10f, focusedIndex = 0, count = 50)) // focused first row = panel at the top
        assertEquals(8, guideRowAt(10f, focusedIndex = 10, count = 50)) // first visible = 10 - 2
        assertEquals(9, guideRowAt(50f, focusedIndex = 10, count = 50))
    }

    @Test
    fun thePanelIsTheFocusedRow() {
        assertEquals(10, guideRowAt(88f, focusedIndex = 10, count = 50))
        assertEquals(10, guideRowAt(237f, focusedIndex = 10, count = 50))
    }

    @Test
    fun rowsBelowThePanel() {
        assertEquals(11, guideRowAt(238f, focusedIndex = 10, count = 50))
        assertEquals(12, guideRowAt(238f + 44f, focusedIndex = 10, count = 50))
        assertEquals(1, guideRowAt(150f, focusedIndex = 0, count = 50))
    }

    @Test
    fun nothingPastTheEnd() {
        assertNull(guideRowAt(238f + 44f * 5, focusedIndex = 10, count = 12))
        assertNull(guideRowAt(-1f, focusedIndex = 3, count = 12))
        assertNull(guideRowAt(10f, focusedIndex = 0, count = 0))
    }
}
