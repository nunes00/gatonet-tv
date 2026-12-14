package app.gatonet.tv.core.epg

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.kxml2.io.KXmlParser
import org.xmlpull.v1.XmlPullParserException
import java.util.Calendar
import java.util.TimeZone

class XmltvParserTest {

    private fun parse(xml: String) = XmltvParser.parse(xml) { KXmlParser() }

    private fun utc(y: Int, mo: Int, d: Int, h: Int, mi: Int = 0): Long =
        Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(y, mo - 1, d, h, mi, 0)
        }.timeInMillis

    @Test
    fun parsesProgrammesGroupedAndSortedByStart() {
        val xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <tv>
              <channel id="ESPN.br"><display-name>ESPN</display-name></channel>
              <programme start="20261119140000 +0000" stop="20261119150000 +0000" channel="ESPN.br">
                <title lang="pt">SportsCenter</title>
                <desc>Notícias do esporte</desc>
                <category>Esportes</category>
              </programme>
              <programme start="20261119120000 +0000" stop="20261119140000 +0000" channel="ESPN.br">
                <title>Futebol</title>
              </programme>
              <programme start="20261119120000 +0000" stop="20261119130000 +0000" channel="Globo.br">
                <title>Jornal</title>
              </programme>
            </tv>
        """.trimIndent()

        val result = parse(xml)

        assertEquals(setOf("ESPN.br", "Globo.br"), result.keys)
        val espn = result.getValue("ESPN.br")
        assertEquals(listOf("Futebol", "SportsCenter"), espn.map { it.title })
        val sc = espn[1]
        assertEquals("Notícias do esporte", sc.desc)
        assertEquals("Esportes", sc.category)
        assertEquals(utc(2026, 11, 19, 14), sc.startUtc)
        assertEquals(utc(2026, 11, 19, 15), sc.stopUtc)
        assertNull(espn[0].desc)
        assertNull(espn[0].category)
    }

    @Test
    fun appliesTimezoneOffsets() {
        val xml = """
            <tv><programme start="20261119090000 -0300" stop="20261119103000 -0300" channel="c"><title>T</title></programme></tv>
        """.trimIndent()
        val p = parse(xml).getValue("c").single()
        assertEquals(utc(2026, 11, 19, 12), p.startUtc)
        assertEquals(utc(2026, 11, 19, 13, 30), p.stopUtc)
    }

    @Test
    fun missingTimezoneIsTreatedAsUtc() {
        val xml = """<tv><programme start="20261119120000" stop="20261119130000" channel="c"><title>T</title></programme></tv>"""
        assertEquals(utc(2026, 11, 19, 12), parse(xml).getValue("c").single().startUtc)
    }

    @Test
    fun keepsFirstTitleWhenSeveralLanguagesExist() {
        val xml = """
            <tv><programme start="20261119120000 +0000" stop="20261119130000 +0000" channel="c">
              <title lang="pt">Jornal</title><title lang="en">News</title>
            </programme></tv>
        """.trimIndent()
        assertEquals("Jornal", parse(xml).getValue("c").single().title)
    }

    @Test
    fun dropsInvalidProgrammes() {
        val xml = """
            <tv>
              <programme start="20261119120000 +0000" stop="20261119130000 +0000" channel="c"><title>  </title></programme>
              <programme start="20261119130000 +0000" stop="20261119120000 +0000" channel="c"><title>Ao contrário</title></programme>
              <programme start="lixo" stop="20261119130000 +0000" channel="c"><title>Hora inválida</title></programme>
              <programme start="20261119120000 +0000" stop="20261119130000 +0000"><title>Sem canal</title></programme>
              <programme start="20261119140000 +0000" stop="20261119150000 +0000" channel="c"><title>Válido</title></programme>
            </tv>
        """.trimIndent()
        // Blank title, unparseable time, missing channel or stop <= start: all dropped.
        assertEquals(listOf("Válido"), parse(xml).getValue("c").map { it.title })
    }

    @Test
    fun emptyGuideYieldsEmptyMap() {
        assertTrue(parse("<tv></tv>").isEmpty())
        assertTrue(parse("""<tv><channel id="c"/></tv>""").isEmpty())
    }

    @Test(expected = XmlPullParserException::class)
    fun malformedXmlThrows() {
        parse("<tv><programme channel=\"c\"><title>x</tv>")
    }

    @Test
    fun timeParserHandlesBadInput() {
        val t = XmltvTime()
        assertEquals(0L, t.parse(null))
        assertEquals(0L, t.parse(""))
        assertEquals(0L, t.parse("abc"))
        assertEquals(utc(2026, 1, 1, 0), t.parse(" 20260101000000 +0000 "))
    }
}
