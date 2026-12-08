package com.saquatv.app.data

import java.text.Normalizer

/** Agrupa os itens crus em canais, filmes e séries (com temporadas e episódios). */
object LibraryBuilder {

    private val YEAR_PAREN = Regex("""[\(\[]\s*((?:19|20)\d{2})\s*[\)\]]""")
    private val YEAR_TAIL = Regex("""[\s\-–|]+((?:19|20)\d{2})\s*$""")
    private val QUALITY_TAGS = Regex("""(?i)\s*[\[\(]?\b(4k|uhd|fhd|full ?hd|hd|sd|1080p|720p|dublado|legendado|dual(?: audio)?|leg|dub)\b[\]\)]?""")

    fun build(entries: List<Entry>): Library {
        val live = ArrayList<Channel>()
        val liveGroups = LinkedHashMap<String, MutableList<Channel>>()
        val movies = ArrayList<Movie>()
        val movieGroups = LinkedHashMap<String, MutableList<Movie>>()

        class SeriesAcc(val name: String, val group: String) {
            var cover = ""
            var year = 0
            var xtreamId = ""
            val seasons = HashMap<Int, MutableList<Episode>>()
            var autoNumber = 0
        }
        val seriesAcc = LinkedHashMap<String, SeriesAcc>()
        var episodeCount = 0

        var liveIndex = 0
        for (e in entries) {
            when (e.kind) {
                Kind.LIVE -> {
                    liveIndex++
                    val ch = Channel(e, if (e.chno > 0) e.chno else liveIndex)
                    live += ch
                    liveGroups.getOrPut(e.group) { ArrayList() }.add(ch)
                }
                Kind.MOVIE -> {
                    val (title, year) = cleanTitle(e.name)
                    val m = Movie(e, title, year)
                    movies += m
                    movieGroups.getOrPut(e.group) { ArrayList() }.add(m)
                }
                Kind.SERIES -> if (e.seriesId.isNotEmpty()) {
                    // Série vinda da API Xtream: só o cabeçalho; episódios vêm depois.
                    val (seriesName, year) = cleanTitle(e.name)
                    val key = e.group + "|" + normalize(seriesName) + "#" + e.seriesId
                    val acc = seriesAcc.getOrPut(key) { SeriesAcc(seriesName, e.group) }
                    acc.cover = e.logo
                    acc.year = year
                    acc.xtreamId = e.seriesId
                } else {
                    val parsed = Episodes.parse(e.name)
                    val rawSeriesName = parsed?.series ?: e.name
                    val (seriesName, year) = cleanTitle(rawSeriesName)
                    val key = e.group + "|" + normalize(seriesName)
                    val acc = seriesAcc.getOrPut(key) { SeriesAcc(seriesName, e.group) }
                    if (acc.cover.isEmpty() && e.logo.isNotEmpty()) acc.cover = e.logo
                    if (acc.year == 0) acc.year = year
                    val season = parsed?.season ?: 1
                    val number = parsed?.episode ?: (++acc.autoNumber)
                    val title = parsed?.title?.let { cleanEpisodeTitle(it) }?.takeIf { it.isNotBlank() } ?: "Episódio $number"
                    acc.seasons.getOrPut(season) { ArrayList() }.add(Episode(e, season, number, title))
                    episodeCount++
                }
            }
        }

        val seriesList = ArrayList<Series>(seriesAcc.size)
        val seriesGroups = LinkedHashMap<String, MutableList<Series>>()
        for ((key, acc) in seriesAcc) {
            val seasons = acc.seasons.entries
                .sortedBy { it.key }
                .map { (n, eps) -> Season(n, eps.sortedBy { it.number }.distinctBy { it.number to it.entry.url }) }
            val s = Series(key, acc.name, acc.cover, acc.group, acc.year, seasons, acc.xtreamId)
            seriesList += s
            seriesGroups.getOrPut(acc.group) { ArrayList() }.add(s)
        }

        return Library(
            live = live,
            liveCategories = liveGroups.map { Category(it.key, it.value as List<Channel>) },
            movies = movies,
            movieCategories = movieGroups.map { Category(it.key, it.value as List<Movie>) },
            series = seriesList,
            seriesCategories = seriesGroups.map { Category(it.key, it.value as List<Series>) },
            episodeCount = episodeCount,
        )
    }

    /** Remove ano e marcas de qualidade do título e devolve o ano encontrado (0 se não houver). */
    fun cleanTitle(name: String): Pair<String, Int> {
        var year = 0
        var t = name
        YEAR_PAREN.find(t)?.let { year = it.groupValues[1].toInt(); t = t.removeRange(it.range) }
        if (year == 0) YEAR_TAIL.find(t)?.let { year = it.groupValues[1].toInt(); t = t.removeRange(it.range) }
        t = QUALITY_TAGS.replace(t, "")
        t = t.replace(Regex("""\s{2,}"""), " ").trim().trim('-', '|', ':', '–').trim()
        return (t.ifEmpty { name.trim() }) to year
    }

    private fun cleanEpisodeTitle(t: String): String {
        var x = YEAR_PAREN.replace(t, "")
        if (' ' !in x.trim() && '.' in x) x = x.replace('.', ' ')
        return x.trim().trim('-', '|', ':', '–').trim()
    }

    /** Minúsculas e sem acentos: usado em chaves e na busca. */
    fun normalize(s: String): String {
        val n = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
        val sb = StringBuilder(n.length)
        for (c in n) if (Character.getType(c) != Character.NON_SPACING_MARK.toInt()) sb.append(c)
        return sb.toString().trim()
    }
}
