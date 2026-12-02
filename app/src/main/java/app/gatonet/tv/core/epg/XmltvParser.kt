package app.gatonet.tv.core.epg

import android.util.Xml
import app.gatonet.tv.core.model.EpgProgramme
import org.xmlpull.v1.XmlPullParser
import java.io.Reader
import java.io.StringReader
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Streaming XMLTV parser. Returns programmes grouped by channel id, each list sorted by start.
 *
 * The pull parser is injectable so the parser runs on the JVM in unit tests (kxml2);
 * on the device it defaults to the platform parser.
 */
object XmltvParser {

    fun parse(
        xml: String,
        newParser: () -> XmlPullParser = ::platformParser,
    ): Map<String, List<EpgProgramme>> = parse(StringReader(xml), newParser)

    fun parse(
        reader: Reader,
        newParser: () -> XmlPullParser = ::platformParser,
    ): Map<String, List<EpgProgramme>> {
        val parser = newParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(reader)
        val clock = XmltvTime()

        val result = HashMap<String, MutableList<EpgProgramme>>()
        var channel: String? = null
        var start = 0L
        var stop = 0L
        var title: String? = null
        var desc: String? = null
        var category: String? = null
        val text = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "programme" -> {
                        channel = parser.getAttributeValue(null, "channel")
                        start = clock.parse(parser.getAttributeValue(null, "start"))
                        stop = clock.parse(parser.getAttributeValue(null, "stop"))
                        title = null; desc = null; category = null
                    }
                    "title", "desc", "category" -> text.setLength(0)
                }
                XmlPullParser.TEXT -> text.append(parser.text)
                XmlPullParser.END_TAG -> when (parser.name) {
                    "title" -> if (title == null) title = text.toString().trim()
                    "desc" -> if (desc == null) desc = text.toString().trim()
                    "category" -> if (category == null) category = text.toString().trim()
                    "programme" -> {
                        val ch = channel
                        val t = title
                        // start == 0 means an unparseable timestamp: such a programme would look "on air" forever.
                        if (!ch.isNullOrBlank() && !t.isNullOrBlank() && start > 0 && stop > start) {
                            result.getOrPut(ch) { ArrayList() }
                                .add(EpgProgramme(ch, t, desc?.ifBlank { null }, start, stop, category?.ifBlank { null }))
                        }
                        channel = null
                    }
                }
            }
            event = parser.next()
        }
        return result.mapValues { (_, list) -> list.sortedBy { it.startUtc } }
    }

    private fun platformParser(): XmlPullParser = Xml.newPullParser()
}

/**
 * XMLTV timestamps: `YYYYMMDDHHMMSS +ZZZZ` (offset optional, UTC when absent).
 * SimpleDateFormat is not thread-safe, so each parse run owns its own instance.
 */
internal class XmltvTime {
    private val withTz = SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US)
    private val noTz = SimpleDateFormat("yyyyMMddHHmmss", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }

    /** Epoch millis, or 0 when the value is missing or malformed. */
    fun parse(raw: String?): Long {
        val s = raw?.trim().orEmpty()
        if (s.isEmpty()) return 0L
        return try {
            if (s.contains(' ')) withTz.parse(s)?.time ?: 0L else noTz.parse(s)?.time ?: 0L
        } catch (e: java.text.ParseException) {
            0L
        }
    }
}
