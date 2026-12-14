package app.gatonet.tv.core.epg

import app.gatonet.tv.core.model.EpgProgramme

/** One horizontal piece of a channel's timeline row; [weight] is its duration in ms inside the window. */
sealed interface EpgSegment {
    val weight: Long

    data class Gap(override val weight: Long) : EpgSegment

    data class Slot(
        val programme: EpgProgramme,
        override val weight: Long,
        val isCurrent: Boolean,
    ) : EpgSegment
}

/** Time math for the guide timelines (pure, no Android types). */
object EpgLayout {

    const val HOUR_MS: Long = 60L * 60 * 1000

    /** How far the user may move the window into the past / future, in hours from "now". */
    const val MIN_OFFSET_HOURS = -6
    const val MAX_OFFSET_HOURS = 7 * 24

    /** Start of the window: [now] floored to the full hour. */
    fun windowStart(now: Long): Long = now - (now % HOUR_MS)

    /** Start of the window after the user scrolled [offsetHours] (clamped) away from now. */
    fun windowStart(now: Long, offsetHours: Int): Long =
        windowStart(now) + clampOffset(offsetHours) * HOUR_MS

    fun clampOffset(offsetHours: Int): Int = offsetHours.coerceIn(MIN_OFFSET_HOURS, MAX_OFFSET_HOURS)

    /** True while [p] is on air: start inclusive, stop exclusive. */
    fun isLive(p: EpgProgramme, now: Long): Boolean = now >= p.startUtc && now < p.stopUtc

    /**
     * Lays out one channel row between [startMs] and [endMs]: programmes are clipped to the
     * window, holes become [EpgSegment.Gap], overlapping programmes never move backwards.
     * The weights always add up to the window length.
     */
    fun layoutRow(
        programmes: List<EpgProgramme>,
        startMs: Long,
        endMs: Long,
        now: Long,
    ): List<EpgSegment> {
        val out = ArrayList<EpgSegment>()
        var cursor = startMs
        programmes
            .filter { it.stopUtc > startMs && it.startUtc < endMs }
            .sortedBy { it.startUtc }
            .forEach { p ->
                val segStart = maxOf(p.startUtc, cursor)
                val segEnd = minOf(p.stopUtc, endMs)
                if (segEnd <= segStart) return@forEach
                if (segStart > cursor) out += EpgSegment.Gap(segStart - cursor)
                out += EpgSegment.Slot(p, segEnd - segStart, isCurrent = now >= p.startUtc && now < p.stopUtc)
                cursor = segEnd
            }
        if (cursor < endMs) out += EpgSegment.Gap(endMs - cursor)
        return out
    }
}
