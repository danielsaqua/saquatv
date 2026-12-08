package com.saquatv.app.data

import java.io.BufferedReader

class ParseResult(val entries: List<Entry>, val epgUrl: String)

/**
 * Parser em fluxo (linha a linha): não guarda o arquivo inteiro na memória e não usa regex
 * no laço principal, então listas com 100 mil+ itens são lidas em poucos segundos mesmo em TV box.
 */
object M3uParser {

    fun parse(reader: BufferedReader, onProgress: (Int) -> Unit = {}): ParseResult {
        val out = ArrayList<Entry>(32_768)
        var epgUrl = ""

        var pendingName: String? = null
        var pendingAttrs: Map<String, String> = emptyMap()
        var pendingGroup = ""
        var pendingUa = ""
        var pendingRef = ""

        while (true) {
            val raw = reader.readLine() ?: break
            val line = raw.trim()
            if (line.isEmpty()) continue

            if (line.startsWith("#EXTM3U")) {
                val a = parseAttributes(line, 7, line.length)
                epgUrl = a["url-tvg"] ?: a["x-tvg-url"] ?: epgUrl
                epgUrl = epgUrl.substringBefore(',').trim()
                continue
            }
            if (line.startsWith("#EXTINF")) {
                val comma = titleComma(line)
                val attrEnd = if (comma >= 0) comma else line.length
                pendingAttrs = parseAttributes(line, 8.coerceAtMost(line.length), attrEnd)
                pendingName = if (comma >= 0) line.substring(comma + 1).trim() else ""
                pendingGroup = ""
                continue
            }
            if (line.startsWith("#EXTGRP:")) {
                pendingGroup = line.substring(8).trim()
                continue
            }
            if (line.startsWith("#EXTVLCOPT:")) {
                val opt = line.substring(11)
                when {
                    opt.startsWith("http-user-agent=") -> pendingUa = opt.substringAfter('=').trim()
                    opt.startsWith("http-referrer=") -> pendingRef = opt.substringAfter('=').trim()
                    opt.startsWith("http-referer=") -> pendingRef = opt.substringAfter('=').trim()
                }
                continue
            }
            if (line[0] == '#') continue

            // Linha de URL.
            val url = line
            val attrs = pendingAttrs
            var name = pendingName ?: ""
            if (name.isEmpty()) name = attrs["tvg-name"] ?: url.substringAfterLast('/').substringBefore('?')
            val group = (attrs["group-title"] ?: pendingGroup).ifBlank { "Sem categoria" }.trim()
            val kind = Classifier.classify(url, group, name, attrs["tvg-type"] ?: attrs["type"] ?: "")
            out += Entry(
                name = name,
                url = url,
                logo = attrs["tvg-logo"] ?: attrs["logo"] ?: "",
                group = group,
                tvgId = attrs["tvg-id"] ?: "",
                chno = attrs["tvg-chno"]?.toIntOrNull() ?: attrs["channel-number"]?.toIntOrNull() ?: 0,
                kind = kind,
                userAgent = attrs["user-agent"] ?: pendingUa,
                referrer = pendingRef,
            )
            pendingName = null
            pendingAttrs = emptyMap()
            pendingGroup = ""
            pendingUa = ""
            pendingRef = ""
            if (out.size % 2000 == 0) onProgress(out.size)
        }
        onProgress(out.size)
        return ParseResult(out, epgUrl)
    }

    /** Posição da vírgula que separa atributos do título, ignorando vírgulas dentro de aspas. */
    private fun titleComma(line: String): Int {
        var inQuotes = false
        for (i in 7 until line.length) {
            val c = line[i]
            if (c == '"') inQuotes = !inQuotes
            else if (c == ',' && !inQuotes) return i
        }
        return -1
    }

    /** Lê pares chave="valor" (ou chave=valor) entre [from] e [to]. */
    private fun parseAttributes(line: String, from: Int, to: Int): Map<String, String> {
        val map = HashMap<String, String>(8)
        var i = from
        while (i < to) {
            while (i < to && line[i] == ' ') i++
            val keyStart = i
            while (i < to && line[i] != '=' && line[i] != ' ') i++
            if (i >= to || line[i] != '=') { i++; continue }
            val key = line.substring(keyStart, i).lowercase()
            i++ // '='
            val value: String
            if (i < to && line[i] == '"') {
                val end = line.indexOf('"', i + 1).let { if (it < 0 || it > to) to else it }
                value = line.substring(i + 1, end)
                i = end + 1
            } else {
                val start = i
                while (i < to && line[i] != ' ') i++
                value = line.substring(start, i)
            }
            if (key.isNotEmpty()) map[key] = value.trim()
        }
        return map
    }
}

/** Decide se um item é canal ao vivo, filme ou episódio de série. */
object Classifier {
    private val VOD_EXT = hashSetOf("mp4", "mkv", "avi", "mov", "wmv", "flv", "m4v", "webm", "mpg", "mpeg", "divx", "3gp")
    private val SERIES_WORDS = arrayOf("série", "serie", "series", "novela", "temporada", "season", "tv show", "anime", "dorama", "minissérie")
    private val MOVIE_WORDS = arrayOf("filme", "movie", "vod", "cinema", "lançamento", "lancamento")
    private val LIVE_HINTS = arrayOf("24h", "24 h", "24/7", "canais", "canal", "ao vivo", "live", "tv ")

    fun classify(url: String, group: String, name: String, tvgType: String): Kind {
        when (tvgType.lowercase()) {
            "movie", "movies", "vod", "film" -> return Kind.MOVIE
            "series", "serie", "show", "episode" -> return Kind.SERIES
            "live", "channel", "tv" -> return Kind.LIVE
        }
        val u = url.lowercase()
        val hasEpisode = Episodes.looksLikeEpisode(name)
        if ("/series/" in u) return Kind.SERIES
        if ("/movie/" in u || "/movies/" in u || "/vod/" in u) return if (hasEpisode) Kind.SERIES else Kind.MOVIE
        if ("/live/" in u) return Kind.LIVE

        val g = group.lowercase()
        val ext = u.substringBefore('?').substringAfterLast('/').substringAfterLast('.', "")
        val seriesGroup = SERIES_WORDS.any { it in g }
        val movieGroup = MOVIE_WORDS.any { it in g }

        if (ext in VOD_EXT) {
            return if (hasEpisode || seriesGroup) Kind.SERIES else Kind.MOVIE
        }
        if (hasEpisode) return Kind.SERIES
        val liveHint = LIVE_HINTS.any { it in g }
        if (!liveHint) {
            if (seriesGroup) return Kind.SERIES
            if (movieGroup) return Kind.MOVIE
        }
        return Kind.LIVE
    }
}

/** Extrai série, temporada e episódio de nomes como "Nome S01E02", "Nome 1x02" ou "Nome T1 E2". */
object Episodes {
    private val patterns = listOf(
        Regex("""^(.*?)[\s._\-:|]*\b[Ss](\d{1,2})\s*[._\- ]?\s*[Ee][Pp]?(\d{1,4})\b(.*)$"""),
        Regex("""^(.*?)[\s._\-:|]*\b[Tt](\d{1,2})\s*[._\- ]?\s*[Ee][Pp]?(\d{1,4})\b(.*)$"""),
        Regex("""^(.*?)[\s._\-]+(\d{1,2})[xX](\d{2,4})\b(.*)$"""),
        Regex("""^(.*?)[\s._\-:|]*[Tt]emporada\s*(\d{1,2})\s*[\-–:|,]?\s*[Ee]pis[óo]dio\s*(\d{1,4})(.*)$"""),
    )
    private val quick = Regex("""[SsTt]\d{1,2}\s*[._\- ]?\s*[Ee]\d|\b\d{1,2}[xX]\d{2,3}\b|[Tt]emporada""")

    fun looksLikeEpisode(name: String): Boolean = quick.containsMatchIn(name)

    data class Parsed(val series: String, val season: Int, val episode: Int, val title: String)

    fun parse(name: String): Parsed? {
        for (p in patterns) {
            val m = p.find(name) ?: continue
            val series = m.groupValues[1].trim().trimEnd('-', ':', '|', '.', '_').trim()
            if (series.isEmpty()) continue
            val rest = m.groupValues[4].trim().trimStart('-', ':', '|', '.', '_').trim()
            return Parsed(series, m.groupValues[2].toInt(), m.groupValues[3].toInt(), rest)
        }
        return null
    }
}
