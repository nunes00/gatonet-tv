package app.gatonet.tv.desktop.player

import java.net.URI
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Skips broken HLS variants, as ExoPlayer does on the TV. libVLC 3 starts on one variant of a
 * master playlist and gives up when its segments can't be read, whatever `:adaptive-logic` says
 * (it still reads the others while starting). Seen on the M1 (2026-12-14): a channel whose first
 * variant answered 404 for every segment played only about half the time.
 *
 * After an unreadable stream ([unreadable]) this reads the master playlist, tries one segment of
 * each variant (highest bandwidth first) and remembers the first that answers with media; the next
 * load of that stream hands libVLC that variant's playlist directly ([substituteFor], [pendingFor]).
 * Network work runs on its own thread; nothing here logs a URL.
 */
class HlsFallback(client: OkHttpClient) {
    private val http = client.newBuilder()
        .callTimeout(6, TimeUnit.SECONDS)
        .build()
    private val working = ConcurrentHashMap<String, String>()
    private val pending = ConcurrentHashMap<String, CompletableFuture<String?>>()
    private val executor = Executors.newSingleThreadExecutor { Thread(it, "hls-fallback").apply { isDaemon = true } }

    /** The variant playlist to play instead of [url], once one was found. */
    fun substituteFor(url: String): String? = working[url]

    /** The search started by [unreadable] for [url], while it runs; it completes with the variant or null. */
    fun pendingFor(url: String): CompletableFuture<String?>? = pending[url]

    /** [url] could not be read (also when played through its substitute): look for a variant that works. */
    fun unreadable(url: String, headers: Map<String, String>) {
        working.remove(url)
        pending.computeIfAbsent(url) {
            CompletableFuture.supplyAsync({ runCatching { findWorking(url, headers) }.getOrNull() }, executor)
                .whenComplete { variant, _ ->
                    variant?.let { working[url] = it }
                    pending.remove(url)
                }
        }
    }

    fun release() = executor.shutdownNow()

    private fun findWorking(url: String, headers: Map<String, String>): String? {
        val master = get(url, headers) ?: return null
        return HlsPlaylist.variants(master, url).firstOrNull { variant ->
            val media = get(variant, headers) ?: return@firstOrNull false
            val segment = HlsPlaylist.lastSegment(media, variant) ?: return@firstOrNull false
            isMedia(segment, headers)
        }
    }

    private fun request(url: String, headers: Map<String, String>) = Request.Builder().url(url).apply {
        headers.forEach { (name, value) -> header(name, value) }
    }

    private fun get(url: String, headers: Map<String, String>): String? =
        http.newCall(request(url, headers).build()).execute().use { response ->
            if (response.isSuccessful) response.body?.string() else null
        }

    /** A segment that answers 2xx with something other than an HTML page (the broken variant's 404 body). */
    private fun isMedia(url: String, headers: Map<String, String>): Boolean =
        http.newCall(request(url, headers).header("Range", "bytes=0-1023").build()).execute().use { response ->
            if (!response.isSuccessful) return false
            if (response.header("Content-Type").orEmpty().contains("html", ignoreCase = true)) return false
            val first = response.body?.byteStream()?.read() ?: -1
            first != -1 && first != '<'.code
        }
}

/** The bits of HLS playlists [HlsFallback] needs. Pure. */
object HlsPlaylist {
    private val bandwidth = Regex("""[:,]BANDWIDTH=(\d+)""")

    /** A master playlist's variant URIs, highest bandwidth first, resolved against [base]. Empty if not a master. */
    fun variants(text: String, base: String): List<String> {
        val lines = text.lineSequence().map { it.trim() }.toList()
        return lines.mapIndexedNotNull { i, line ->
            if (!line.startsWith("#EXT-X-STREAM-INF")) return@mapIndexedNotNull null
            val uri = lines.drop(i + 1).firstOrNull { it.isNotEmpty() && !it.startsWith("#") } ?: return@mapIndexedNotNull null
            (bandwidth.find(line)?.groupValues?.get(1)?.toLongOrNull() ?: 0L) to resolve(base, uri)
        }.sortedByDescending { it.first }.map { it.second }.distinct()
    }

    /** A media playlist's newest segment, resolved against [base]; null if it lists none. */
    fun lastSegment(text: String, base: String): String? =
        text.lineSequence().map { it.trim() }.lastOrNull { it.isNotEmpty() && !it.startsWith("#") }?.let { resolve(base, it) }

    private fun resolve(base: String, uri: String): String = runCatching { URI(base).resolve(uri).toString() }.getOrDefault(uri)
}
