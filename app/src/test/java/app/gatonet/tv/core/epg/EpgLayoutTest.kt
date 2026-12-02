package app.gatonet.tv.core.epg

import app.gatonet.tv.core.model.EpgProgramme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EpgLayoutTest {

    private val h = EpgLayout.HOUR_MS
    private val start = 10 * h
    private val end = start + 3 * h

    private fun prog(title: String, from: Long, to: Long) = EpgProgramme("c", title, null, from, to, null)

    private fun List<EpgSegment>.describe(): List<String> = map {
        when (it) {
            is EpgSegment.Gap -> "gap:${it.weight / 60_000}"
            is EpgSegment.Slot -> "${it.programme.title}:${it.weight / 60_000}${if (it.isCurrent) "*" else ""}"
        }
    }

    @Test
    fun windowStartFloorsToTheHour() {
        assertEquals(start, EpgLayout.windowStart(start + 59 * 60_000))
        assertEquals(start, EpgLayout.windowStart(start))
    }

    @Test
    fun emptyGuideIsOneGapCoveringTheWindow() {
        assertEquals(listOf("gap:180"), EpgLayout.layoutRow(emptyList(), start, end, start).describe())
    }

    @Test
    fun clipsProgrammesToWindowAndFillsHoles() {
        val row = EpgLayout.layoutRow(
            listOf(
                prog("Antes", start - h, start + 30 * 60_000), // starts before the window
                prog("Meio", start + h, start + 2 * h),
                prog("Depois", start + 150 * 60_000, end + h), // ends after the window
                prog("Fora", end, end + h), // entirely outside
            ),
            start, end, now = start + 75 * 60_000,
        )
        assertEquals(listOf("Antes:30", "gap:30", "Meio:60*", "gap:30", "Depois:30"), row.describe())
        assertEquals(3 * h, row.sumOf { it.weight })
    }

    @Test
    fun overlappingProgrammesNeverGoBackwards() {
        val row = EpgLayout.layoutRow(
            listOf(prog("A", start, start + h), prog("B", start + 30 * 60_000, start + 90 * 60_000)),
            start, end, now = 0,
        )
        assertEquals(listOf("A:60", "B:30", "gap:90"), row.describe())
        assertEquals(3 * h, row.sumOf { it.weight })
    }

    @Test
    fun unsortedInputIsSorted() {
        val row = EpgLayout.layoutRow(
            listOf(prog("B", start + h, start + 2 * h), prog("A", start, start + h)),
            start, end, now = 0,
        )
        assertEquals(listOf("A:60", "B:60", "gap:60"), row.describe())
        assertTrue(row.none { it is EpgSegment.Slot && it.isCurrent })
    }

    @Test
    fun windowOffsetIsClampedToThePermittedRange() {
        val now = start + 20 * 60_000
        assertEquals(start + 2 * h, EpgLayout.windowStart(now, 2))
        assertEquals(start - 3 * h, EpgLayout.windowStart(now, -3))
        assertEquals(start + EpgLayout.MIN_OFFSET_HOURS * h, EpgLayout.windowStart(now, -1_000))
        assertEquals(start + EpgLayout.MAX_OFFSET_HOURS * h, EpgLayout.windowStart(now, 1_000))
    }

    @Test
    fun liveIsStartInclusiveStopExclusive() {
        val p = prog("Jornal", start, start + h)
        assertTrue(EpgLayout.isLive(p, start))
        assertTrue(EpgLayout.isLive(p, start + h - 1))
        assertEquals(false, EpgLayout.isLive(p, start + h))
        assertEquals(false, EpgLayout.isLive(p, start - 1))
    }
}
