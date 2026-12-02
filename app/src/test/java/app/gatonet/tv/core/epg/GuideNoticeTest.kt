package app.gatonet.tv.core.epg

import app.gatonet.tv.core.model.EpgIndex
import app.gatonet.tv.core.model.EpgProgramme
import app.gatonet.tv.core.model.ParsedChannel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GuideNoticeTest {

    private val globo = ParsedChannel("Globo", "http://s/1", tvgId = "Globo.br@SD")
    private val band = ParsedChannel("Band", "http://s/2", tvgId = "Band.br")
    private val channels = listOf(globo, band)

    private fun guideFor(vararg ids: String) =
        EpgIndex(ids.associateWith { listOf(EpgProgramme(it, "Jornal", null, 0, 1000, null)) })

    private val matching = guideFor("Globo.br")
    private val foreign = guideFor("CNN.us")

    @Test
    fun aUsableGuideSilencesEveryRefreshProblem() {
        listOf(EpgStatus.Idle, EpgStatus.Loading, EpgStatus.Failed("HTTP 404"), EpgStatus.Empty).forEach {
            assertNull(it.toString(), GuideNotice.of(it, matching, channels))
        }
    }

    @Test
    fun withoutAGuideTheStatusIsExplained() {
        assertEquals(GuideNotice.Loading, GuideNotice.of(EpgStatus.Loading, EpgIndex.EMPTY, channels))
        assertEquals(GuideNotice.Failed("HTTP 404"), GuideNotice.of(EpgStatus.Failed("HTTP 404"), EpgIndex.EMPTY, channels))
        assertEquals(GuideNotice.EmptyGuide, GuideNotice.of(EpgStatus.Empty, EpgIndex.EMPTY, channels))
    }

    @Test
    fun aGuideForOtherChannelsIsReportedOnceLoaded() {
        assertEquals(GuideNotice.NoMatch, GuideNotice.of(EpgStatus.Idle, foreign, channels))
        assertEquals(GuideNotice.Loading, GuideNotice.of(EpgStatus.Loading, foreign, channels)) // may still fix itself
    }

    @Test
    fun nothingToSayBeforeTheFirstRefreshOrWithoutChannels() {
        assertNull(GuideNotice.of(EpgStatus.Idle, EpgIndex.EMPTY, channels))
        assertNull(GuideNotice.of(EpgStatus.Failed(null), EpgIndex.EMPTY, emptyList()))
    }
}
