package app.gatonet.tv.core.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayInputStream
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream

/** Downloads an XMLTV document, transparently gunzipping `.gz` payloads (by magic bytes). */
class EpgDownloader(baseClient: OkHttpClient) : TextFetcher {

    private val client = baseClient.newBuilder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .callTimeout(90, TimeUnit.SECONDS)
        .build()

    override suspend fun fetch(url: String): String = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(url).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            decodeBody(response.body?.bytes() ?: throw IOException("Resposta vazia"))
        }
    }

    internal companion object {
        /** UTF-8 text of [bytes], gunzipped first when they start with the gzip magic number. */
        fun decodeBody(bytes: ByteArray): String {
            val raw = if (isGzip(bytes)) GZIPInputStream(ByteArrayInputStream(bytes)).readBytes() else bytes
            return String(raw, Charsets.UTF_8)
        }

        private fun isGzip(b: ByteArray): Boolean =
            b.size >= 2 && b[0] == 0x1f.toByte() && b[1] == 0x8b.toByte()
    }
}
