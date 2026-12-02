package app.gatonet.tv.core.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Fetches a text document (playlist or guide). Abstracted so repositories can be tested with fakes. */
fun interface TextFetcher {
    suspend fun fetch(url: String): String
}

/** Downloads a playlist as text. Network runs off the main thread. */
class PlaylistDownloader(baseClient: OkHttpClient) : TextFetcher {

    private val client = baseClient.newBuilder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(60, TimeUnit.SECONDS)
        .build()

    override suspend fun fetch(url: String): String = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(url).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            response.body?.string() ?: throw IOException("Resposta vazia")
        }
    }
}
