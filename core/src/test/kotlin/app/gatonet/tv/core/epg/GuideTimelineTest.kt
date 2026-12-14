package app.gatonet.tv.core.epg

import app.gatonet.tv.core.model.EpgProgramme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GuideTimelineTest {

    private val min = 60_000L
    private fun t(h: Int, m: Int) = (h * 60L + m) * min
    private fun p(title: String, from: Long, to: Long) = EpgProgramme("c", title, null, from, to, null)

    private val now = t(20, 15)
    private val local = p("Jornal Local", t(19, 10), t(20, 0))
    private val jn = p("Jornal Nacional", t(20, 0), t(20, 50))
    private val novela = p("Mania de Você", t(20, 50), t(21, 40))
    private val bbb = p("Big Brother", t(22, 0), t(23, 0)) // 21:40–22:00 is a gap
    private val row = listOf(local, jn, novela, bbb)

    @Test
    fun defaultWindowStartsOneSlotBeforeNow() {
        assertEquals(t(19, 30), GuideTimeline.defaultStart(now))
        assertEquals(t(19, 30), GuideTimeline.defaultStart(t(20, 0))) // exactly on a slot
    }

    @Test
    fun windowStaysWhileAnchorIsVisibleAndRecentresOtherwise() {
        val start = t(19, 30) // window 19:30–22:00, last slot 21:30
        assertEquals(start, GuideTimeline.windowFor(start, t(20, 50)))
        assertEquals(start, GuideTimeline.windowFor(start, t(21, 29)))
        assertEquals(t(21, 0), GuideTimeline.windowFor(start, t(21, 40))) // into the last slot
        assertEquals(t(18, 0), GuideTimeline.windowFor(start, t(18, 45))) // before the window
    }

    @Test
    fun programmeAtPrefersAiringThenClosest() {
        assertEquals(jn, GuideTimeline.programmeAt(row, now))
        assertEquals(novela, GuideTimeline.programmeAt(row, t(21, 45))) // gap: 5 min after novela
        assertEquals(bbb, GuideTimeline.programmeAt(row, t(21, 58)))   // gap: 2 min before bbb
        assertNull(GuideTimeline.programmeAt(emptyList(), now))
    }

    @Test
    fun stepMovesBetweenProgrammesAndReturnsLiveAsNull() {
        assertEquals(novela.startUtc, GuideTimeline.step(row, null, now, +1))
        assertEquals(local.startUtc, GuideTimeline.step(row, null, now, -1))
        assertNull(GuideTimeline.step(row, novela.startUtc, now, -1)) // back to the live one
        assertEquals(bbb.startUtc, GuideTimeline.step(row, novela.startUtc, now, +1)) // skips the gap
    }

    @Test
    fun stepStopsAtRowEndsAndTimeLimits() {
        assertEquals(GuideTimeline.NO_MOVE, GuideTimeline.step(row, bbb.startUtc, now, +1))
        assertEquals(GuideTimeline.NO_MOVE, GuideTimeline.step(row, local.startUtc, now, -1))
        assertEquals(GuideTimeline.NO_MOVE, GuideTimeline.step(emptyList(), null, now, +1))
        val old = p("Madrugada", t(10, 0), t(11, 0)) // ended 9h15 ago: past the 6h limit
        assertEquals(GuideTimeline.NO_MOVE, GuideTimeline.step(listOf(old) + row, local.startUtc, now, -1))
    }

    @Test
    fun nowMarkerHidesOnlyTheHourLabelItWouldCover() {
        val slot = t(4, 0)
        assertEquals(true, GuideTimeline.nowCoversLabel(slot, t(4, 13)))  // seen on the GP520
        assertEquals(true, GuideTimeline.nowCoversLabel(slot, t(3, 57)))  // marker just left of the line
        assertEquals(false, GuideTimeline.nowCoversLabel(slot, t(4, 14)))
        assertEquals(false, GuideTimeline.nowCoversLabel(slot, t(3, 55)))
    }

    @Test
    fun progressAndMinutes() {
        assertEquals(0.3f, GuideTimeline.progress(jn, now), 0.001f)
        assertEquals(35L, GuideTimeline.minutesLeft(jn, now))
        assertEquals(1L, GuideTimeline.minutesLeft(jn, t(20, 49) + 30_000)) // rounds up
        assertEquals(35L, GuideTimeline.minutesUntil(novela, now))
    }
}
