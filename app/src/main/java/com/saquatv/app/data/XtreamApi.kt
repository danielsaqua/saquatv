package com.saquatv.app.data

import android.net.Uri
import android.util.JsonReader
import android.util.JsonToken
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

/**
 * Servidores no padrão Xtream (links "get.php?username=…&password=…") têm uma API JSON que é
 * muito mais rápida que gerar o M3U inteiro. Usamos a API quando possível e o M3U como reserva.
 * Os episódios das séries são buscados só quando a série é aberta.
 */
class XtreamApi private constructor(
    private val base: String,
    private val user: String,
    private val pass: String,
    private val liveExt: String,
) {
    companion object {
        /** Reconhece um link Xtream e devolve o cliente; null se não for desse tipo. */
        fun from(url: String): XtreamApi? {
            val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return null
            val scheme = uri.scheme?.lowercase() ?: return null
            if (scheme != "http" && scheme != "https") return null
            val user = uri.getQueryParameter("username") ?: return null
            val pass = uri.getQueryParameter("password") ?: return null
            val path = uri.path.orEmpty()
            if (!path.endsWith("get.php") && !path.endsWith("player_api.php")) return null
            val port = if (uri.port > 0) ":${uri.port}" else ""
            val prefix = path.substringBeforeLast('/')
            val base = "$scheme://${uri.host}$port$prefix"
            val ext = if (uri.getQueryParameter("output")?.lowercase()?.contains("m3u8") == true ||
                uri.getQueryParameter("output")?.lowercase() == "hls") "m3u8" else "ts"
            return XtreamApi(base, user, pass, ext)
        }

        private val client: OkHttpClient by lazy {
            PlaylistRepository.http.newBuilder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(180, TimeUnit.SECONDS)
                .build()
        }
    }

    val epgUrl: String get() = "$base/xmltv.php?username=${enc(user)}&password=${enc(pass)}"

    private fun enc(s: String) = Uri.encode(s)

    private fun api(action: String, extra: String = ""): String =
        "$base/player_api.php?username=${enc(user)}&password=${enc(pass)}&action=$action$extra"

    /** Baixa canais, filmes e a lista de séries (sem episódios). */
    fun loadAll(onProgress: (Int) -> Unit): ParseResult {
        val out = ArrayList<Entry>(32_768)

        val liveCats = categories("get_live_categories")
        readArray(api("get_live_streams")) { o ->
            val id = o["stream_id"] ?: return@readArray
            out += Entry(
                name = o["name"].orEmpty().trim(),
                url = "$base/live/$user/$pass/$id.$liveExt",
                logo = o["stream_icon"].orEmpty(),
                group = liveCats[o["category_id"]] ?: "Sem categoria",
                tvgId = o["epg_channel_id"].orEmpty(),
                chno = o["num"]?.toIntOrNull() ?: 0,
                kind = Kind.LIVE,
            )
            if (out.size % 1000 == 0) onProgress(out.size)
        }

        val vodCats = categories("get_vod_categories")
        readArray(api("get_vod_streams")) { o ->
            val id = o["stream_id"] ?: return@readArray
            val ext = o["container_extension"].orEmpty().ifBlank { "mp4" }
            out += Entry(
                name = o["name"].orEmpty().trim(),
                url = "$base/movie/$user/$pass/$id.$ext",
                logo = o["stream_icon"].orEmpty(),
                group = vodCats[o["category_id"]] ?: "Filmes",
                tvgId = "",
                chno = 0,
                kind = Kind.MOVIE,
            )
            if (out.size % 1000 == 0) onProgress(out.size)
        }

        val seriesCats = categories("get_series_categories")
        readArray(api("get_series")) { o ->
            val id = o["series_id"] ?: return@readArray
            out += Entry(
                name = o["name"].orEmpty().trim(),
                url = "",
                logo = o["cover"].orEmpty(),
                group = seriesCats[o["category_id"]] ?: "Séries",
                tvgId = "",
                chno = 0,
                kind = Kind.SERIES,
                seriesId = id,
            )
            if (out.size % 1000 == 0) onProgress(out.size)
        }
        onProgress(out.size)
        if (out.isEmpty()) throw IOException("O servidor não devolveu nenhum conteúdo. Confira usuário e senha.")
        return ParseResult(out, epgUrl)
    }

    /** Temporadas e episódios de uma série (chamado ao abrir a série). */
    fun seasons(seriesId: String): List<Season> {
        val req = Request.Builder().url(api("get_series_info", "&series_id=${enc(seriesId)}"))
            .header("User-Agent", PlaylistRepository.USER_AGENT).build()
        val bySeason = HashMap<Int, MutableList<Episode>>()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("Erro ${resp.code} ao abrir a série.")
            val body = resp.body ?: throw IOException("Resposta vazia.")
            JsonReader(InputStreamReader(body.byteStream(), Charsets.UTF_8)).use { r ->
                r.isLenient = true
                if (r.peek() != JsonToken.BEGIN_OBJECT) { r.skipValue(); return emptyList() }
                r.beginObject()
                while (r.hasNext()) {
                    if (r.nextName() != "episodes") { r.skipValue(); continue }
                    when (r.peek()) {
                        // Formato comum: { "1": [ {...}, ... ], "2": [ ... ] }
                        JsonToken.BEGIN_OBJECT -> {
                            r.beginObject()
                            while (r.hasNext()) {
                                val seasonKey = r.nextName().toIntOrNull() ?: 1
                                readEpisodes(r, seasonKey, bySeason)
                            }
                            r.endObject()
                        }
                        // Alguns painéis devolvem uma lista de listas.
                        JsonToken.BEGIN_ARRAY -> {
                            r.beginArray()
                            var i = 1
                            while (r.hasNext()) {
                                if (r.peek() == JsonToken.BEGIN_ARRAY) readEpisodes(r, i++, bySeason) else r.skipValue()
                            }
                            r.endArray()
                        }
                        else -> r.skipValue()
                    }
                }
                r.endObject()
            }
        }
        return bySeason.entries.sortedBy { it.key }.map { (n, eps) -> Season(n, eps.sortedBy { it.number }) }
    }

    private fun readEpisodes(r: JsonReader, seasonKey: Int, into: HashMap<Int, MutableList<Episode>>) {
        if (r.peek() != JsonToken.BEGIN_ARRAY) { r.skipValue(); return }
        r.beginArray()
        var auto = 0
        while (r.hasNext()) {
            val o = readFlatObject(r) ?: continue
            val id = o["id"] ?: continue
            val season = o["season"]?.toIntOrNull() ?: seasonKey
            val number = o["episode_num"]?.toIntOrNull() ?: (++auto)
            val ext = o["container_extension"].orEmpty().ifBlank { "mp4" }
            val title = o["title"].orEmpty()
            val entry = Entry(
                name = title, url = "$base/series/$user/$pass/$id.$ext", logo = o["movie_image"].orEmpty(),
                group = "", tvgId = "", chno = 0, kind = Kind.SERIES,
            )
            val clean = Episodes.parse(title)?.title?.takeIf { it.isNotBlank() } ?: title
            into.getOrPut(season) { ArrayList() }.add(Episode(entry, season, number, clean.ifBlank { "Episódio $number" }))
        }
        r.endArray()
    }

    private fun categories(action: String): Map<String, String> {
        val map = HashMap<String, String>()
        try {
            readArray(api(action)) { o ->
                val id = o["category_id"] ?: return@readArray
                map[id] = o["category_name"].orEmpty().trim().ifEmpty { "Sem categoria" }
            }
        } catch (_: Exception) { }
        return map
    }

    /** Lê uma lista JSON grande em fluxo, objeto por objeto, sem montar tudo na memória. */
    private fun readArray(url: String, onItem: (Map<String, String>) -> Unit) {
        val req = Request.Builder().url(url).header("User-Agent", PlaylistRepository.USER_AGENT).build()
        client.newCall(req).execute().use { resp ->
            if (resp.code == 401 || resp.code == 403) throw IOException("Usuário ou senha recusados pelo servidor (${resp.code}).")
            if (!resp.isSuccessful) throw IOException("O servidor respondeu com erro ${resp.code}.")
            val body = resp.body ?: throw IOException("Resposta vazia do servidor.")
            JsonReader(InputStreamReader(body.byteStream(), Charsets.UTF_8)).use { r ->
                r.isLenient = true
                when (r.peek()) {
                    JsonToken.BEGIN_ARRAY -> {
                        r.beginArray()
                        while (r.hasNext()) readFlatObject(r)?.let(onItem)
                        r.endArray()
                    }
                    // Alguns painéis devolvem { "1": {...}, "2": {...} }
                    JsonToken.BEGIN_OBJECT -> {
                        r.beginObject()
                        while (r.hasNext()) { r.nextName(); readFlatObject(r)?.let(onItem) }
                        r.endObject()
                    }
                    else -> r.skipValue()
                }
            }
        }
    }

    /** Lê um objeto guardando só os campos simples (texto, número, booleano). */
    private fun readFlatObject(r: JsonReader): Map<String, String>? {
        if (r.peek() != JsonToken.BEGIN_OBJECT) { r.skipValue(); return null }
        val map = HashMap<String, String>(16)
        r.beginObject()
        while (r.hasNext()) {
            val name = r.nextName()
            when (r.peek()) {
                JsonToken.STRING, JsonToken.NUMBER -> map[name] = r.nextString()
                JsonToken.BOOLEAN -> map[name] = r.nextBoolean().toString()
                JsonToken.NULL -> r.nextNull()
                JsonToken.BEGIN_OBJECT -> {
                    // "info" de episódio traz a capa em movie_image
                    if (name == "info") {
                        readFlatObject(r)?.get("movie_image")?.let { map["movie_image"] = it }
                    } else r.skipValue()
                }
                else -> r.skipValue()
            }
        }
        r.endObject()
        return map
    }
}
