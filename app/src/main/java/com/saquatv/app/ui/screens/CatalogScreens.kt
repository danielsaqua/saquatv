package com.saquatv.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saquatv.app.AppViewModel
import com.saquatv.app.PlayRequest
import com.saquatv.app.Screen
import com.saquatv.app.data.LibraryBuilder
import com.saquatv.app.data.Movie
import com.saquatv.app.data.Series
import com.saquatv.app.ui.ScreenHeader
import com.saquatv.app.ui.components.AppIcon
import com.saquatv.app.ui.components.Chip
import com.saquatv.app.ui.components.FitText
import com.saquatv.app.ui.components.KeyHint
import com.saquatv.app.ui.components.cleanCategory
import com.saquatv.app.ui.components.Focusable
import com.saquatv.app.ui.components.PosterArt
import com.saquatv.app.ui.components.SaquaButton
import com.saquatv.app.ui.components.SearchField
import com.saquatv.app.ui.components.trapFocus
import com.saquatv.app.ui.theme.C
import com.saquatv.app.ui.theme.Grad
import com.saquatv.app.ui.theme.Ic
import com.saquatv.app.ui.theme.T
import com.saquatv.app.ui.theme.glass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.util.Locale

private const val ALL = "__all__"
private val YEARS = listOf("Todos", "2020+", "2010–2019", "Antes de 2010")
private val SORTS = listOf("Mais recentes", "A–Z", "Ordem da lista")

private fun yearOk(y: Int, f: Int) = when (f) {
    1 -> y >= 2020
    2 -> y in 2010..2019
    3 -> y in 1..2009
    else -> true
}

fun formatTime(ms: Long): String {
    val s = ms / 1000
    val h = s / 3600; val m = (s % 3600) / 60; val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
}

// =================================================================================== FILMES

@Composable
fun MoviesScreen(vm: AppViewModel) {
    val lib = vm.library
    var category by rememberSaveable { mutableStateOf(ALL) }
    var query by rememberSaveable { mutableStateOf("") }
    var year by rememberSaveable { mutableIntStateOf(0) }
    var sort by rememberSaveable { mutableIntStateOf(0) }
    var onlyFavs by rememberSaveable { mutableStateOf(false) }
    var resumeFor by remember { mutableStateOf<Pair<Movie, Long>?>(null) }
    val favs = vm.favorites
    val nf = remember { NumberFormat.getIntegerInstance(Locale("pt", "BR")) }

    val movies by produceState(emptyList<Movie>(), lib, category, query, year, sort, onlyFavs, favs) {
        if (query.isNotEmpty()) delay(200)
        value = withContext(Dispatchers.Default) {
            var list = if (category == ALL) lib.movies else lib.movieCategories.firstOrNull { it.name == category }?.items.orEmpty()
            val q = LibraryBuilder.normalize(query)
            if (q.isNotEmpty()) list = list.filter { vm.normalized(it.id, it.title).contains(q) }
            if (year != 0) list = list.filter { yearOk(it.year, year) }
            if (onlyFavs) list = list.filter { it.id in favs }
            when (sort) {
                0 -> list.withIndex().sortedWith(compareByDescending<IndexedValue<Movie>> { it.value.year }.thenByDescending { it.index }).map { it.value }
                1 -> list.sortedBy { vm.normalized(it.id, it.title) }
                else -> list
            }
        }
    }

    fun open(m: Movie) {
        val pos = vm.resumePositionFor(m.entry.url)
        if (pos > 0) resumeFor = m to pos
        else vm.play(PlayRequest(listOf(vm.moviePlayable(m)), 0, live = false))
    }

    var focusedMovie by remember { mutableStateOf<Movie?>(null) }
    val hero = remember(movies) { movies.firstOrNull { it.entry.logo.isNotBlank() } ?: movies.firstOrNull() }
    val showHero = query.isEmpty() && hero != null
    val gridState = rememberLazyGridState()
    LaunchedEffect(category, query, year, sort, onlyFavs) { gridState.scrollToItem(0) }
    val firstItem = remember { FocusRequester() }
    var didFocus by remember { mutableStateOf(false) }
    LaunchedEffect(movies.isNotEmpty()) {
        if (movies.isNotEmpty() && !didFocus) { delay(60); runCatching { firstItem.requestFocus() }; didFocus = true }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(top = 18.dp, end = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ScreenHeader("Filmes", nf.format(movies.size)) {
                SearchField(query, { query = it }, "Buscar filmes pelo título…", Modifier.width(300.dp))
            }
            FilterBar(
                year = year, onYear = { year = (year + 1) % YEARS.size },
                sort = sort, onSort = { sort = (sort + 1) % SORTS.size },
                onlyFavs = onlyFavs, onFavs = { onlyFavs = !onlyFavs },
                categories = lib.movieCategories.map { it.name }, category = category, onCategory = { category = it },
            )
            FocusInfoBar(
                focusedMovie?.let { m ->
                    Triple(m.title, listOfNotNull(m.year.takeIf { it > 0 }?.toString(), cleanCategory(m.entry.group)).joinToString(" · "),
                        if (vm.resumePositionFor(m.entry.url) > 0) "OK continua de onde parou" else "OK assiste")
                },
                favorite = focusedMovie?.let { it.id in favs } == true,
            )
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(6),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 24.dp),
                modifier = Modifier.weight(1f),
            ) {
                if (showHero && hero != null) {
                    item(key = "hero", span = { GridItemSpan(maxLineSpan) }) {
                        Hero(
                            title = hero.title, image = hero.entry.logo,
                            meta = listOfNotNull(hero.year.takeIf { it > 0 }?.toString(), hero.entry.group).joinToString(" · "),
                            tag = "DESTAQUE", tagColor = C.Accent,
                            primaryLabel = "Assistir", onPrimary = { open(hero) },
                            favorite = hero.id in favs, onFavorite = { vm.toggleFavorite(hero.id) },
                            focusRequester = firstItem,
                        )
                    }
                }
                itemsIndexed(movies, key = { _, it -> it.id }, contentType = { _, _ -> "movie" }) { i, m ->
                    PosterCard(
                        focusRequester = if (i == 0 && !showHero) firstItem else null,
                        title = m.title, image = m.entry.logo,
                        caption = listOfNotNull(m.year.takeIf { it > 0 }?.toString()).joinToString().ifEmpty { m.entry.group },
                        badge = null, favorite = m.id in favs,
                        onClick = { open(m) }, onLong = { vm.toggleFavorite(m.id) },
                        onFocus = { focusedMovie = m },
                        progress = vm.resumeProgress(m.entry.url),
                    )
                }
            }
        }

        resumeFor?.let { (m, pos) ->
            ResumeDialog(
                title = m.title, position = pos,
                onResume = { resumeFor = null; vm.play(PlayRequest(listOf(vm.moviePlayable(m)), 0, live = false, startPosition = pos)) },
                onRestart = { resumeFor = null; vm.play(PlayRequest(listOf(vm.moviePlayable(m)), 0, live = false, startPosition = 0)) },
                onDismiss = { resumeFor = null },
            )
        }
    }
}

// =================================================================================== SÉRIES

@Composable
fun SeriesScreen(vm: AppViewModel) {
    val lib = vm.library
    var category by rememberSaveable { mutableStateOf(ALL) }
    var query by rememberSaveable { mutableStateOf("") }
    var year by rememberSaveable { mutableIntStateOf(0) }
    var sort by rememberSaveable { mutableIntStateOf(0) }
    var onlyFavs by rememberSaveable { mutableStateOf(false) }
    val favs = vm.favorites
    val nf = remember { NumberFormat.getIntegerInstance(Locale("pt", "BR")) }

    var focusedSeries by remember { mutableStateOf<Series?>(null) }
    val shows by produceState(emptyList<Series>(), lib, category, query, year, sort, onlyFavs, favs) {
        if (query.isNotEmpty()) delay(200)
        value = withContext(Dispatchers.Default) {
            var list = if (category == ALL) lib.series else lib.seriesCategories.firstOrNull { it.name == category }?.items.orEmpty()
            val q = LibraryBuilder.normalize(query)
            if (q.isNotEmpty()) list = list.filter { vm.normalized(it.id, it.name).contains(q) }
            if (year != 0) list = list.filter { yearOk(it.year, year) }
            if (onlyFavs) list = list.filter { it.id in favs }
            when (sort) {
                0 -> list.withIndex().sortedWith(compareByDescending<IndexedValue<Series>> { it.value.year }.thenByDescending { it.index }).map { it.value }
                1 -> list.sortedBy { vm.normalized(it.id, it.name) }
                else -> list
            }
        }
    }
    val gridState = rememberLazyGridState()
    LaunchedEffect(category, query, year, sort, onlyFavs) { gridState.scrollToItem(0) }
    val firstItem = remember { FocusRequester() }
    var didFocus by remember { mutableStateOf(false) }
    LaunchedEffect(shows.isNotEmpty()) {
        if (shows.isNotEmpty() && !didFocus) { delay(60); runCatching { firstItem.requestFocus() }; didFocus = true }
    }

    Column(Modifier.fillMaxSize().padding(top = 18.dp, end = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ScreenHeader("Séries", nf.format(shows.size)) {
            SearchField(query, { query = it }, "Buscar séries pelo título…", Modifier.width(300.dp))
        }
        FilterBar(
            year = year, onYear = { year = (year + 1) % YEARS.size },
            sort = sort, onSort = { sort = (sort + 1) % SORTS.size },
            onlyFavs = onlyFavs, onFavs = { onlyFavs = !onlyFavs },
            categories = lib.seriesCategories.map { it.name }, category = category, onCategory = { category = it },
        )
        FocusInfoBar(
            focusedSeries?.let { s ->
                Triple(s.name, listOfNotNull(s.year.takeIf { it > 0 }?.toString(), cleanCategory(s.group)).joinToString(" · "), "OK abre temporadas e episódios")
            },
            favorite = focusedSeries?.let { it.id in favs } == true,
        )
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(6),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 24.dp),
            modifier = Modifier.weight(1f),
        ) {
            itemsIndexed(shows, key = { _, it -> it.id }, contentType = { _, _ -> "series" }) { i, s ->
                PosterCard(
                    focusRequester = if (i == 0) firstItem else null,
                    title = s.name, image = s.cover,
                    caption = listOfNotNull(s.year.takeIf { it > 0 }?.toString(), if (s.episodeCount > 0) "${s.episodeCount} ep." else null)
                        .joinToString(" · ").ifEmpty { s.group },
                    badge = when (s.seasons.size) { 0 -> null; 1 -> "1 temporada"; else -> "${s.seasons.size} temporadas" },
                    favorite = s.id in favs,
                    onClick = { vm.navigate(Screen.SeriesDetail(s.key)) }, onLong = { vm.toggleFavorite(s.id) },
                    onFocus = { focusedSeries = s },
                )
            }
        }
    }
}

// =================================================================================== peças comuns

@Composable
private fun FilterBar(
    year: Int, onYear: () -> Unit,
    sort: Int, onSort: () -> Unit,
    onlyFavs: Boolean, onFavs: () -> Unit,
    categories: List<String>, category: String, onCategory: (String) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Chip(YEARS[year], year != 0, onYear, label = "Ano", dropdown = true)
        Chip(SORTS[sort], sort != 0, onSort, label = "Ordenar", dropdown = true)
        Chip("Favoritos", onlyFavs, onFavs)
        Box(Modifier.width(1.dp).height(22.dp).background(C.Hairline))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)) {
            item(key = ALL) { Chip("Todos", category == ALL, { onCategory(ALL) }) }
            items(categories, key = { it }) { c -> Chip(cleanCategory(c), category == c, { onCategory(c) }) }
        }
    }
}

/** Faixa que mostra o nome completo do item em foco e o que o OK vai fazer. */
@Composable
private fun FocusInfoBar(info: Triple<String, String, String>?, favorite: Boolean) {
    Row(
        Modifier.fillMaxWidth().height(46.dp).glass(RoundedCornerShape(14.dp), fill = Color(0xB3FFFFFF)).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (info == null) {
            Text("Use as setas para escolher. O nome completo aparece aqui.", style = T.Body)
        } else {
            Text(info.first, style = T.H2.copy(fontSize = 17.sp), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            if (info.second.isNotEmpty()) Text(info.second, style = T.Body, maxLines = 1)
            if (favorite) Icon(Ic.StarFilled, null, tint = Color(0xFFFFB020), modifier = Modifier.size(16.dp))
            Spacer(Modifier.weight(1f))
            KeyHint("OK", info.third.removePrefix("OK ").trim())
            KeyHint("Segurar OK", if (favorite) "tirar dos favoritos" else "favoritar")
        }
    }
}

@Composable
fun PosterCard(
    title: String, image: String, caption: String, badge: String?, favorite: Boolean,
    onClick: () -> Unit, onLong: () -> Unit, progress: Float = 0f, focusRequester: FocusRequester? = null,
    onFocus: (() -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Focusable(
            onClick = onClick, onLongClick = onLong, focusRequester = focusRequester,
            onFocusChange = { focused = it; if (it) onFocus?.invoke() },
            modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f),
            shape = RoundedCornerShape(14.dp), focusedScale = 1.07f,
        ) { _ ->
            PosterArt(image, title, Modifier.fillMaxSize())
            if (badge != null) Text(
                badge, style = T.Small.copy(fontSize = 9.sp, color = C.Ink, fontWeight = FontWeight.ExtraBold),
                modifier = Modifier.align(Alignment.TopStart).padding(6.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xE0FFFFFF)).padding(horizontal = 5.dp, vertical = 2.dp),
            )
            if (favorite) Icon(Ic.StarFilled, null, tint = Color(0xFFFFB020), modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(14.dp))
            if (progress > 0f) Box(Modifier.align(Alignment.BottomStart).fillMaxWidth(progress).height(3.dp).background(Color.White))
        }
        FitText(title, focused, T.Title.copy(fontSize = 14.sp, color = if (focused) C.Accent else C.Ink), maxLines = 2)
        Text(caption, style = T.Small, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Hero(
    title: String, image: String, meta: String, tag: String, tagColor: Color,
    primaryLabel: String, onPrimary: () -> Unit, favorite: Boolean, onFavorite: () -> Unit,
    focusRequester: FocusRequester? = null,
) {
    Box(
        Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF1B1446), Color(0xFF3A2A8C), Color(0xFFFF7A59)))),
    ) {
        PosterArt(image, title, Modifier.align(Alignment.CenterEnd).fillMaxHeight().aspectRatio(2f / 3f))
        Box(Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(220.dp).background(Brush.horizontalGradient(listOf(Color(0xFF2B2170), Color.Transparent))))
        Column(
            Modifier.align(Alignment.CenterStart).padding(16.dp).width(420.dp)
                .glass(RoundedCornerShape(20.dp), fill = Color(0xA6FFFFFF)).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                tag, style = T.Label.copy(color = Color.White, fontSize = 9.sp),
                modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(tagColor).padding(horizontal = 7.dp, vertical = 3.dp),
            )
            Text(title, style = T.Display.copy(fontSize = 26.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (meta.isNotEmpty()) Text(meta, style = T.Small)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                SaquaButton(primaryLabel, onPrimary, icon = Ic.Play, primary = true, focusRequester = focusRequester)
                SaquaButton(
                    if (favorite) "Na minha lista" else "Minha lista", onFavorite,
                    icon = if (favorite) Ic.StarFilled else Ic.Plus, iconTint = if (favorite) Color(0xFFFFB020) else null,
                )
            }
        }
    }
}

@Composable
fun ResumeDialog(title: String, position: Long, onResume: () -> Unit, onRestart: () -> Unit, onDismiss: () -> Unit) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
    BackHandler { onDismiss() }
    Box(Modifier.fillMaxSize().background(Color(0x40141826)).trapFocus(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.width(380.dp).glass(RoundedCornerShape(26.dp), fill = Color(0xEBFFFFFF), elevation = 30.dp).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AppIcon(Ic.Clock, Grad.Movies, size = 40.dp)
            Text(title, style = T.H1.copy(fontSize = 19.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("Você parou em ${formatTime(position)}.", style = T.Body)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SaquaButton("Continuar", onResume, icon = Ic.Play, primary = true, focusRequester = first)
                SaquaButton("Do início", onRestart, icon = Ic.Refresh)
            }
        }
    }
}

