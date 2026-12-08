package app.gatonet.tv.core.epg

import app.gatonet.tv.core.model.EpgIndex
import app.gatonet.tv.core.model.ParsedChannel

/** Where the guide (EPG) refresh stands. */
sealed interface EpgStatus {
    data object Idle : EpgStatus
    data object Loading : EpgStatus
    /** Download or parse failed; [detail] is the technical reason (e.g. "HTTP 404"), if any. */
    data class Failed(val detail: String?) : EpgStatus
    /** The source answered, but with no programmes. */
    data object Empty : EpgStatus
}

/** Notice shown above the guide list when no channel can show a schedule. */
sealed interface GuideNotice {
    data object Loading : GuideNotice
    data class Failed(val detail: String?) : GuideNotice
    data object EmptyGuide : GuideNotice
    /** The guide loaded, but none of its channels match the playlist's tvg-ids. */
    data object NoMatch : GuideNotice

    companion object {
        /**
         * The notice for the current state, or null when there's nothing to say. As long as at least one
         * channel has programmes (even from an older cached guide), refresh problems stay silent:
         * validate-then-swap kept a usable guide. Otherwise every row would just read "Schedule not available",
         * hiding that the whole guide is missing.
         */
        fun of(status: EpgStatus, guide: EpgIndex, channels: List<ParsedChannel>): GuideNotice? {
            if (channels.isEmpty()) return null
            if (channels.any { guide.hasEpg(it.tvgId) }) return null
            return when (status) {
                EpgStatus.Loading -> Loading
                is EpgStatus.Failed -> Failed(status.detail)
                EpgStatus.Empty -> EmptyGuide
                EpgStatus.Idle -> if (guide.isEmpty) null else NoMatch
            }
        }
    }
}
