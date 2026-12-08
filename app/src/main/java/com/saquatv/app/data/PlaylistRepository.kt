package com.saquatv.app.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedReader
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream

data class LoadProgress(
    val stage: Int,          // 0 baixando, 1 separando, 2 agrupando, 3 salvando
    val bytes: Long = 0,
    val totalBytes: Long = -1,
    val items: Int = 0,
    val live: Int = 0,
    val movies: Int = 0,
    val series: Int = 0,
)

class PlaylistRepository(private val context: Context) {

    val cache = PlaylistCache(context.filesDir.resolve("playlist.bin"))

    companion object {
        const val USER_AGENT = "VLC/3.0.20 LibVLC/3.0.20"

        val http: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(180, TimeUnit.SECONDS)
                .followRedirects(true)
                .followSslRedirects(true)
                .retryOnConnectionFailure(true)
                .build()
        }
    }

    suspend fun loadCached(): ParseResult? = withContext(Dispatchers.IO) { cache.read() }

    /**
     * Baixa e lê a lista em fluxo (sem salvar o texto bruto), mostrando o progresso.
     * Aceita http(s), content:// (arquivo escolhido na TV) e file://.
     */
    suspend fun download(source: String, onProgress: (LoadProgress) -> Unit): ParseResult =
        withContext(Dispatchers.IO) {
            onProgress(LoadProgress(stage = 0))
            // Link Xtream: tenta a API (rápida); se falhar, cai para o M3U normal.
            val xtream = XtreamApi.from(source)
            var apiError: Exception? = null
            if (xtream != null) {
                try {
                    var last = 0L
                    val r = xtream.loadAll { n ->
                        val now = System.nanoTime()
                        if (now - last > 120_000_000L) { last = now; onProgress(LoadProgress(stage = 1, items = n)) }
                    }
                    onProgress(LoadProgress(stage = 2, items = r.entries.size))
                    return@withContext r
                } catch (e: Exception) {
                    apiError = e
                }
            }
            try {
                downloadM3u(source, onProgress)
            } catch (e: Exception) {
                throw if (apiError != null) IOException(friendly(apiError)) else IOException(friendly(e))
            }
        }

    fun seriesSeasons(seriesId: String): List<Season> {
        val api = XtreamApi.from(prefsUrl()) ?: return emptyList()
        return api.seasons(seriesId)
    }

    private fun prefsUrl() = context.getSharedPreferences("saquatv", Context.MODE_PRIVATE).getString("pl_url", "") ?: ""

    private fun friendly(e: Exception): String = when (e) {
        is java.net.SocketTimeoutException -> "O servidor demorou demais para responder. Tente de novo em instantes."
        is java.net.UnknownHostException -> "Endereço do servidor não encontrado. Confira o link e a internet da TV."
        is java.net.ConnectException -> "Não foi possível conectar ao servidor. Confira o link e a internet da TV."
        else -> e.message ?: "Não foi possível carregar a lista."
    }

    private fun downloadM3u(source: String, onProgress: (LoadProgress) -> Unit): ParseResult {
        run {
            val (stream, total) = open(source)
            val counting = CountingStream(stream)
            var lastReport = 0L
            val result = counting.use { cs ->
                val input = maybeGunzip(cs)
                val reader = BufferedReader(InputStreamReader(input, Charsets.UTF_8), 1 shl 16)
                M3uParser.parse(reader) { n ->
                    val now = System.nanoTime()
                    if (now - lastReport > 120_000_000L) {
                        lastReport = now
                        onProgress(LoadProgress(stage = 1, bytes = cs.count, totalBytes = total, items = n))
                    }
                }
            }
            if (result.entries.isEmpty()) throw IOException("A lista está vazia ou não é um arquivo M3U válido.")
            onProgress(
                LoadProgress(
                    stage = 2, bytes = counting.count, totalBytes = total, items = result.entries.size,
                    live = result.entries.count { it.kind == Kind.LIVE },
                    movies = result.entries.count { it.kind == Kind.MOVIE },
                )
            )
            return result
        }
    }

    suspend fun save(result: ParseResult) = withContext(Dispatchers.IO) { cache.write(result) }

    private fun open(source: String): Pair<InputStream, Long> {
        val uri = Uri.parse(source)
        return when (uri.scheme?.lowercase()) {
            "content", "file", "android.resource" -> {
                val s = context.contentResolver.openInputStream(uri) ?: throw IOException("Não foi possível abrir o arquivo.")
                s to -1L
            }
            else -> {
                val req = Request.Builder().url(source).header("User-Agent", USER_AGENT).build()
                val resp = http.newCall(req).execute()
                if (!resp.isSuccessful) {
                    resp.close()
                    throw IOException("O servidor respondeu com erro ${resp.code}. Confira o link da lista.")
                }
                val body = resp.body ?: throw IOException("Resposta vazia do servidor.")
                body.byteStream() to body.contentLength()
            }
        }
    }

    private fun maybeGunzip(input: InputStream): InputStream {
        val buffered = input.buffered(1 shl 16)
        buffered.mark(2)
        val b1 = buffered.read()
        val b2 = buffered.read()
        buffered.reset()
        return if (b1 == 0x1f && b2 == 0x8b) GZIPInputStream(buffered, 1 shl 16) else buffered
    }

    private class CountingStream(input: InputStream) : FilterInputStream(input) {
        @Volatile var count = 0L
        override fun read(): Int = super.read().also { if (it >= 0) count++ }
        override fun read(b: ByteArray, off: Int, len: Int): Int =
            super.read(b, off, len).also { if (it > 0) count += it }
    }
}
