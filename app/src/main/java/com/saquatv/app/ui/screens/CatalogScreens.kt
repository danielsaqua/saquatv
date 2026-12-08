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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed as rowItemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saquatv.app.AppViewModel
import com.saquatv.app.PlayRequest
import com.saquatv.app.Screen
import com.saquatv.app.data.Kind
import com.saquatv.app.data.LibraryBuilder
import com.saquatv.app.data.Movie
import com.saquatv.app.data.Series
import com.saquatv.app.ui.components.AppIcon
import com.saquatv.app.ui.components.FiltersButton
import com.saquatv.app.ui.components.FitText
import com.saquatv.app.ui.components.Focusable
import com.saquatv.app.ui.components.KeyHint
import com.saquatv.app.ui.components.OptionGroup
import com.saquatv.app.ui.components.OptionsDialog
import com.saquatv.app.ui.components.PosterArt
import com.saquatv.app.ui.components.SaquaButton
import com.saquatv.app.ui.components.SearchField
import com.saquatv.app.ui.components.cleanCategory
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

private val YEARS = listOf("Todos os anos", "2020 em diante", "2010 a 2019", "Antes de 2010")
private val SORTS = listOf("Mais recentes", "Nome (A–Z)", "Ordem da lista")
private val SCOPES = listOf("Tudo", "Só meus favoritos")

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

@Immutable
private data class Filters(val category: Int = 0, val year: Int = 0, val sort: Int = 0, val scope: Int = 0) {
    val active: Int get() = listOf(category != 0, year != 0, sort != 0, scope != 0).count { it }
}

@Immutable
private data class Shelf<T>(val title: String, val items: List<T>)

/** Uma "prateleira": título da categoria + fileira de capas. */
@Composable
private fun <T> ShelfRow(
    title: String, count: Int, items: List<T>, key: (T) -> String,
    firstRequester: FocusRequester?, card: @Composable (T, FocusRequester?) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(start = 4.dp)) {
            Text(title, style = T.H2, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(count.toString(), style = T.Small.copy(fontWeight = FontWeight.SemiBold))
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)) {
            rowItemsIndexed(items, key = { i, it -> "$i:" + key(it) }) { i, item ->
                Box(Modifier.width(122.dp)) { card(item, if (i == 0) firstRequester else null) }
            }
        }
    }
}

// =================================================================================== FILMES

@Composable
fun MoviesScreen(vm: AppViewModel) {
    val lib = vm.library
    var query by rememberSaveable { mutableStateOf("") }
    var filters by remember { mutableStateOf(Filters()) }
    var showFilters by remember { mutableStateOf(false) }
    var resumeFor by remember { mutableStateOf<Pair<Movie, Long>?>(null) }
    var focusedMovie by remember { mutableStateOf<Movie?>(null) }
    val favs = vm.favorites
    val nf = remember { NumberFormat.getIntegerInstance(Locale("pt", "BR")) }
    val categories = lib.movieCategories
    val browsing = query.isEmpty() && filters.active == 0

    // Resultado em grade (quando há busca ou filtro).
    val results by produceState(emptyList<Movie>(), lib, query, filters, favs) {
        if (browsing) { value = emptyList(); return@produceState }
        if (query.isNotEmpty()) delay(200)
        value = withContext(Dispatchers.Default) {
            var list = if (filters.category == 0) lib.movies else categories.getOrNull(filters.category - 1)?.items.orEmpty()
            val q = LibraryBuilder.normalize(query)
            if (q.isNotEmpty()) list = list.filter { vm.normalized(it.id, it.title).contains(q) }
            if (filters.year != 0) list = list.filter { yearOk(it.year, filters.year) }
            if (filters.scope == 1) list = list.filter { it.id in favs }
            when (filters.sort) {
                0 -> list.withIndex().sortedWith(compareByDescending<IndexedValue<Movie>> { it.value.year }.thenByDescending { it.index }).map { it.value }
                1 -> list.sortedBy { vm.normalized(it.id, it.title) }
                else -> list
            }
        }
    }

    // Prateleiras (navegação normal).
    val shelves = remember(lib, favs, vm.history) {
        buildList {
            val cont = vm.history.filter { it.kind == Kind.MOVIE }.mapNotNull { h -> lib.movies.firstOrNull { it.entry.url == h.url } }
            if (cont.isNotEmpty()) add(Shelf("Continuar assistindo", cont))
            val fav = lib.movies.filter { it.id in favs }
            if (fav.isNotEmpty()) add(Shelf("Minha lista", fav))
            categories.forEach { add(Shelf(cleanCategory(it.name), it.items)) }
        }
    }

    fun open(m: Movie) {
        val pos = vm.resumePositionFor(m.entry.url)
        if (pos > 0) resumeFor = m to pos
        else vm.play(PlayRequest(listOf(vm.moviePlayable(m)), 0, live = false))
    }

    val firstItem = remember { FocusRequester() }
    var didFocus by remember { mutableStateOf(false) }
    LaunchedEffect(shelves.isNotEmpty()) {
        if (shelves.isNotEmpty() && !didFocus) { delay(80); runCatching { firstItem.requestFocus() }; didFocus = true }
    }

    @Composable
    fun card(m: Movie, fr: FocusRequester?) = PosterCard(
        title = m.title, image = m.entry.logo,
        caption = m.year.takeIf { it > 0 }?.toString() ?: cleanCategory(m.entry.group),
        badge = null, favorite = m.id in favs,
        onClick = { open(m) }, onLong = { vm.toggleFavorite(m.id) },
        onFocus = { focusedMovie = m }, progress = vm.resumeProgress(m.entry.url), focusRequester = fr,
    )

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(top = 16.dp, end = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            TopBar("Filmes", nf.format(lib.movies.size), query, { query = it }, "Buscar filme pelo nome…", filters.active) { showFilters = true }
            FocusInfoBar(
                focusedMovie?.let { m ->
                    Triple(
                        m.title,
                        listOfNotNull(m.year.takeIf { it > 0 }?.toString(), cleanCategory(m.entry.group)).joinToString(" · "),
                        if (vm.resumePositionFor(m.entry.url) > 0) "continuar de onde parou" else "assistir",
                    )
                },
                favorite = focusedMovie?.let { it.id in favs } == true,
            )
            if (browsing) {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 30.dp), modifier = Modifier.weight(1f)) {
                    items(shelves.size, key = { "s$it:" + shelves[it].title }) { i ->
                        val s = shelves[i]
                        ShelfRow(s.title, s.items.size, s.items, { it.id }, if (i == 0) firstItem else null) { m, fr -> card(m, fr) }
                    }
                }
            } else {
                ResultsHeader(results.size, filters, categories.map { cleanCategory(it.name) }, query)
                ResultsGrid(results, { it.id }, Modifier.weight(1f)) { m, fr -> card(m, fr) }
            }
        }

        if (showFilters) {
            OptionsDialog(
                "Filtrar filmes",
                listOf(
                    OptionGroup("Categoria", listOf("Todas") + categories.map { cleanCategory(it.name) }, filters.category) { filters = filters.copy(category = it) },
                    OptionGroup("Ano", YEARS, filters.year) { filters = filters.copy(year = it) },
                    OptionGroup("Ordenar por", SORTS, filters.sort) { filters = filters.copy(sort = it) },
                    OptionGroup("Mostrar", SCOPES, filters.scope) { filters = filters.copy(scope = it) },
                ),
                onReset = { filters = Filters() },
                onClose = { showFilters = false },
            )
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
    var query by rememberSaveable { mutableStateOf("") }
    var filters by remember { mutableStateOf(Filters()) }
    var showFilters by remember { mutableStateOf(false) }
    var focusedSeries by remember { mutableStateOf<Series?>(null) }
    val favs = vm.favorites
    val nf = remember { NumberFormat.getIntegerInstance(Locale("pt", "BR")) }
    val categories = lib.seriesCategories
    val browsing = query.isEmpty() && filters.active == 0

    val results by produceState(emptyList<Series>(), lib, query, filters, favs) {
        if (browsing) { value = emptyList(); return@produceState }
        if (query.isNotEmpty()) delay(200)
        value = withContext(Dispatchers.Default) {
            var list = if (filters.category == 0) lib.series else categories.getOrNull(filters.category - 1)?.items.orEmpty()
            val q = LibraryBuilder.normalize(query)
            if (q.isNotEmpty()) list = list.filter { vm.normalized(it.id, it.name).contains(q) }
            if (filters.year != 0) list = list.filter { yearOk(it.year, filters.year) }
            if (filters.scope == 1) list = list.filter { it.id in favs }
            when (filters.sort) {
                0 -> list.withIndex().sortedWith(compareByDescending<IndexedValue<Series>> { it.value.year }.thenByDescending { it.index }).map { it.value }
                1 -> list.sortedBy { vm.normalized(it.id, it.name) }
                else -> list
            }
        }
    }

    val shelves = remember(lib, favs, vm.history) {
        buildList {
            val cont = vm.history.filter { it.kind == Kind.SERIES }.mapNotNull { h -> lib.seriesByKey[h.seriesKey] }
            if (cont.isNotEmpty()) add(Shelf("Continuar assistindo", cont))
            val fav = lib.series.filter { it.id in favs }
            if (fav.isNotEmpty()) add(Shelf("Minha lista", fav))
            categories.forEach { add(Shelf(cleanCategory(it.name), it.items)) }
        }
    }

    val firstItem = remember { FocusRequester() }
    var didFocus by remember { mutableStateOf(false) }
    LaunchedEffect(shelves.isNotEmpty()) {
        if (shelves.isNotEmpty() && !didFocus) { delay(80); runCatching { firstItem.requestFocus() }; didFocus = true }
    }

    @Composable
    fun card(s: Series, fr: FocusRequester?) = PosterCard(
        title = s.name, image = s.cover,
        caption = listOfNotNull(s.year.takeIf { it > 0 }?.toString(), if (s.episodeCount > 0) "${s.episodeCount} ep." else null)
            .joinToString(" · ").ifEmpty { cleanCategory(s.group) },
        badge = when (s.seasons.size) { 0 -> null; 1 -> "1 temporada"; else -> "${s.seasons.size} temporadas" },
        favorite = s.id in favs,
        onClick = { vm.navigate(Screen.SeriesDetail(s.key)) }, onLong = { vm.toggleFavorite(s.id) },
        onFocus = { focusedSeries = s }, focusRequester = fr,
    )

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(top = 16.dp, end = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            TopBar("Séries", nf.format(lib.series.size), query, { query = it }, "Buscar série pelo nome…", filters.active) { showFilters = true }
            FocusInfoBar(
                focusedSeries?.let { s ->
                    Triple(s.name, listOfNotNull(s.year.takeIf { it > 0 }?.toString(), cleanCategory(s.group)).joinToString(" · "), "ver temporadas e episódios")
                },
                favorite = focusedSeries?.let { it.id in favs } == true,
            )
            if (browsing) {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 30.dp), modifier = Modifier.weight(1f)) {
                    items(shelves.size, key = { "s$it:" + shelves[it].title }) { i ->
                        val s = shelves[i]
                        ShelfRow(s.title, s.items.size, s.items, { it.id }, if (i == 0) firstItem else null) { item, fr -> card(item, fr) }
                    }
                }
            } else {
                ResultsHeader(results.size, filters, categories.map { cleanCategory(it.name) }, query)
                ResultsGrid(results, { it.id }, Modifier.weight(1f)) { item, fr -> card(item, fr) }
            }
        }
        if (showFilters) {
            OptionsDialog(
                "Filtrar séries",
                listOf(
                    OptionGroup("Categoria", listOf("Todas") + categories.map { cleanCategory(it.name) }, filters.category) { filters = filters.copy(category = it) },
                    OptionGroup("Ano", YEARS, filters.year) { filters = filters.copy(year = it) },
                    OptionGroup("Ordenar por", SORTS, filters.sort) { filters = filters.copy(sort = it) },
                    OptionGroup("Mostrar", SCOPES, filters.scope) { filters = filters.copy(scope = it) },
                ),
                onReset = { filters = Filters() },
                onClose = { showFilters = false },
            )
        }
    }
}

// =================================================================================== peças comuns

@Composable
private fun TopBar(
    title: String, count: String, query: String, onQuery: (String) -> Unit, placeholder: String,
    activeFilters: Int, onFilters: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, style = T.Display.copy(fontSize = 28.sp))
        Text(count, style = T.Body.copy(color = C.Muted2, fontWeight = FontWeight.SemiBold), modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.weight(1f))
        SearchField(query, onQuery, placeholder, Modifier.width(320.dp))
        FiltersButton(activeFilters, onFilters)
    }
}

@Composable
private fun ResultsHeader(count: Int, f: Filters, categoryNames: List<String>, query: String) {
    val parts = buildList {
        if (query.isNotEmpty()) add("“$query”")
        if (f.category != 0) categoryNames.getOrNull(f.category - 1)?.let { add(it) }
        if (f.year != 0) add(YEARS[f.year])
        if (f.scope != 0) add("favoritos")
    }
    Text(
        (if (count == 0) "Nada encontrado" else "$count resultados") + if (parts.isNotEmpty()) " · " + parts.joinToString(" · ") else "",
        style = T.Body.copy(color = C.Ink, fontWeight = FontWeight.SemiBold), modifier = Modifier.padding(start = 4.dp),
    )
}

@Composable
private fun <T> ResultsGrid(items: List<T>, key: (T) -> String, modifier: Modifier, card: @Composable (T, FocusRequester?) -> Unit) {
    val state = rememberLazyGridState()
    LaunchedEffect(items) { state.scrollToItem(0) }
    LazyVerticalGrid(
        state = state,
        columns = GridCells.Fixed(6),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 30.dp),
        modifier = modifier,
    ) {
        itemsIndexed(items, key = { i, it -> "$i:" + key(it) }) { _, item -> card(item, null) }
    }
}

/** Faixa que mostra o nome completo do item em foco e o que o OK faz. */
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
            KeyHint("OK", info.third)
            KeyHint("Segurar OK", if (favorite) "tirar da Minha lista" else "pôr na Minha lista")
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
                badge, style = T.Small.copy(fontSize = 10.sp, color = C.Ink, fontWeight = FontWeight.ExtraBold),
                modifier = Modifier.align(Alignment.TopStart).padding(6.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xE0FFFFFF)).padding(horizontal = 5.dp, vertical = 2.dp),
            )
            if (favorite) Icon(Ic.StarFilled, null, tint = Color(0xFFFFB020), modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(16.dp))
            if (progress > 0f) Box(Modifier.align(Alignment.BottomStart).fillMaxWidth(progress).height(4.dp).background(Color.White))
        }
        FitText(title, focused, T.Title.copy(fontSize = 14.sp, color = if (focused) C.Accent else C.Ink), maxLines = 2)
        Text(caption, style = T.Small, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun ResumeDialog(title: String, position: Long, onResume: () -> Unit, onRestart: () -> Unit, onDismiss: () -> Unit) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
    BackHandler { onDismiss() }
    Box(Modifier.fillMaxSize().background(Color(0x40141826)).trapFocus(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.width(400.dp).glass(RoundedCornerShape(26.dp), fill = Color(0xEBFFFFFF), elevation = 30.dp).padding(24.dp),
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

