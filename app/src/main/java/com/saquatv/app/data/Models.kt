package com.saquatv.app.data

import androidx.compose.runtime.Immutable

enum class Kind { LIVE, MOVIE, SERIES }

/** Um item cru da lista M3U. Strings vazias no lugar de null deixam o cache binário simples e rápido. */
@Immutable
data class Entry(
    val name: String,
    val url: String,
    val logo: String,
    val group: String,
    val tvgId: String,
    val chno: Int,
    val kind: Kind,
    val userAgent: String = "",
    val referrer: String = "",
    /** Id da série no servidor Xtream (episódios carregados ao abrir a série). */
    val seriesId: String = "",
)

@Immutable
data class Channel(val entry: Entry, val number: Int) {
    /** Id estável entre atualizações da lista (a URL pode mudar se a senha mudar). */
    val id: String = "live:${entry.group}|${entry.name}"
    val name: String get() = entry.name
}

@Immutable
data class Movie(val entry: Entry, val title: String, val year: Int) {
    val id: String = "movie:${entry.url}"
}

@Immutable
data class Episode(val entry: Entry, val season: Int, val number: Int, val title: String) {
    val id: String = "ep:${entry.url}"
}

@Immutable
data class Season(val number: Int, val episodes: List<Episode>)

@Immutable
data class Series(
    val key: String,
    val name: String,
    val cover: String,
    val group: String,
    val year: Int,
    val seasons: List<Season>,
    val xtreamId: String = "",
) {
    val id: String = "series:$key"
    val episodeCount: Int = seasons.sumOf { it.episodes.size }
    /** Série de servidor Xtream cujos episódios ainda não foram buscados. */
    val needsEpisodes: Boolean get() = seasons.isEmpty() && xtreamId.isNotEmpty()
}

@Immutable
data class Category<T>(val name: String, val items: List<T>)

@Immutable
data class Program(val start: Long, val stop: Long, val title: String, val desc: String)

/** Tudo o que a interface precisa, já agrupado. Montado uma vez em segundo plano. */
@Immutable
class Library(
    val live: List<Channel>,
    val liveCategories: List<Category<Channel>>,
    val movies: List<Movie>,
    val movieCategories: List<Category<Movie>>,
    val series: List<Series>,
    val seriesCategories: List<Category<Series>>,
    val episodeCount: Int,
) {
    val seriesByKey: Map<String, Series> = series.associateBy { it.key }

    companion object {
        val EMPTY = Library(emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), 0)
    }
}

/** Registro de "Continuar assistindo". */
@Immutable
data class HistoryItem(
    val id: String,
    val kind: Kind,
    val title: String,
    val subtitle: String,
    val image: String,
    val url: String,
    val seriesKey: String,
    val position: Long,
    val duration: Long,
    val updatedAt: Long,
) {
    val progress: Float get() = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
}
