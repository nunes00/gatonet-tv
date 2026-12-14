package app.gatonet.tv.core.epg

import app.gatonet.tv.core.model.EpgProgramme

/**
 * Time math for the main guide (pure, no Android types): every channel row shows a
 * [WINDOW_MS] (2.5 h) timeline, and the focused row has a "cursor" — the moment the user is
 * standing on. `null` cursor means "live": it follows now. ▲/▼ keep the cursor (rows are crossed
 * by time, like the old grid), ◀/▶ move it to the previous/next programme of the focused row.
 */
object GuideTimeline {

    const val SLOT_MS: Long = 30L * 60 * 1000

    /** Visible width of every row: five 30-minute slots. */
    const val WINDOW_MS: Long = 5 * SLOT_MS

    /** How far the cursor may go from now (same limits as the old EPG grid). */
    const val MAX_PAST_MS: Long = 6L * 60 * 60 * 1000
    const val MAX_FUTURE_MS: Long = 7L * 24 * 60 * 60 * 1000

    fun floorSlot(t: Long): Long = t - Math.floorMod(t, SLOT_MS)

    /** First window: starts one slot before the slot containing [now] (20:15 → 19:30). */
    fun defaultStart(now: Long): Long = floorSlot(now) - SLOT_MS

    /**
     * Window start that keeps [anchor] visible, moving as little as possible: unchanged while the
     * anchor is inside the window and not in its last slot (so the following programme's title
     * stays readable); otherwise re-centred so the anchor sits in the second slot.
     */
    fun windowFor(currentStart: Long, anchor: Long): Long {
        val visible = anchor >= currentStart && anchor < currentStart + WINDOW_MS - SLOT_MS
        return if (visible) currentStart else floorSlot(anchor) - SLOT_MS
    }

    /** Moment the guide is standing on. */
    fun cursorTime(cursor: Long?, now: Long): Long = cursor ?: now

    /**
     * Programme of a row at [time]: the one airing then, else the closest one (by distance to its
     * start/end). Null only for an empty row. [programmes] must be sorted by start.
     */
    fun programmeAt(programmes: List<EpgProgramme>, time: Long): EpgProgramme? {
        programmes.firstOrNull { time >= it.startUtc && time < it.stopUtc }?.let { return it }
        return programmes.minByOrNull { p ->
            if (time < p.startUtc) p.startUtc - time else time - (p.stopUtc - 1)
        }
    }

    /**
     * ◀/▶ on the focused row: the cursor for the programme [delta] steps away from the one at the
     * current cursor. Returns `null` (= live) when that programme is on air, its start otherwise,
     * or [NO_MOVE] at the ends of the row or past the allowed time range.
     */
    fun step(programmes: List<EpgProgramme>, cursor: Long?, now: Long, delta: Int): Long? {
        val current = programmeAt(programmes, cursorTime(cursor, now)) ?: return NO_MOVE
        val index = programmes.indexOf(current)
        val target = programmes.getOrNull(index + delta) ?: return NO_MOVE
        if (target.stopUtc <= now - MAX_PAST_MS || target.startUtc > now + MAX_FUTURE_MS) return NO_MOVE
        return if (EpgLayout.isLive(target, now)) null else target.startUtc
    }

    /** Sentinel returned by [step] when the cursor cannot move. */
    const val NO_MOVE: Long = Long.MIN_VALUE

    /**
     * True when the ruler's "now" marker (centred on [now], ~9 min wide) would cover the hour label
     * printed just right of [slotStart] (~7 min wide): then only the marker is shown.
     */
    fun nowCoversLabel(slotStart: Long, now: Long): Boolean =
        now >= slotStart - 4 * 60_000L && now < slotStart + 14 * 60_000L

    /** Fraction of [p] already aired at [now], from 0 to 1. */
    fun progress(p: EpgProgramme, now: Long): Float =
        ((now - p.startUtc).toFloat() / (p.stopUtc - p.startUtc).coerceAtLeast(1)).coerceIn(0f, 1f)

    /** Whole minutes until [p] ends (live) — rounded up, so "restam 1 min" until the very end. */
    fun minutesLeft(p: EpgProgramme, now: Long): Long = ((p.stopUtc - now + 59_999) / 60_000).coerceAtLeast(0)

    /** Whole minutes until [p] starts (future programmes). */
    fun minutesUntil(p: EpgProgramme, now: Long): Long = ((p.startUtc - now + 59_999) / 60_000).coerceAtLeast(0)
}
