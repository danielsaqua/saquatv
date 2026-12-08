package com.saquatv.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saquatv.app.AppViewModel
import com.saquatv.app.PlayRequest
import com.saquatv.app.Screen
import com.saquatv.app.SearchResults
import com.saquatv.app.data.Channel
import com.saquatv.app.data.Movie
import com.saquatv.app.data.Series
import com.saquatv.app.ui.ScreenHeader
import com.saquatv.app.ui.components.AppIcon
import com.saquatv.app.ui.components.ChannelLogo
import com.saquatv.app.ui.components.EmptyState
import com.saquatv.app.ui.components.Focusable
import com.saquatv.app.ui.components.PinDialog
import com.saquatv.app.ui.components.SaquaButton
import com.saquatv.app.ui.components.SearchField
import com.saquatv.app.ui.components.Toggle
import com.saquatv.app.ui.components.UpdateSection
import com.saquatv.app.ui.theme.C
import com.saquatv.app.ui.theme.Grad
import com.saquatv.app.ui.theme.Ic
import com.saquatv.app.ui.theme.T
import com.saquatv.app.ui.theme.glass
import kotlinx.coroutines.delay

// =================================================================================== linhas reutilizáveis

@Composable
private fun SectionTitle(text: String, count: Int) {
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text, style = T.H2)
        Text(count.toString(), style = T.Small.copy(fontWeight = FontWeight.SemiBold))
    }
}

@Composable
private fun ChannelsRow(vm: AppViewModel, channels: List<Channel>, first: FocusRequester? = null) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(6.dp)) {
        items(channels.size, key = { "$it:" + channels[it].id }) { i ->
            val ch = channels[i]
            Focusable(
                onClick = { vm.play(PlayRequest(channels.map { vm.channelPlayable(it) }, i, live = true)) },
                onLongClick = { vm.toggleFavorite(ch.id) },
                modifier = Modifier.width(150.dp).height(84.dp), shape = RoundedCornerShape(16.dp),
                background = C.Glass, focusedBackground = Color.White, focusRequester = if (i == 0) first else null,
            ) { _ ->
                Column(Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ChannelLogo(ch.entry.logo, ch.name, 44.dp, 32.dp)
                    Text(ch.name, style = T.Title.copy(fontSize = 12.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun MoviesRow(vm: AppViewModel, movies: List<Movie>, first: FocusRequester? = null) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(6.dp)) {
        items(movies.size, key = { "$it:" + movies[it].id }) { i ->
            val m = movies[i]
            Box(Modifier.width(104.dp)) {
                PosterCard(
                    m.title, m.entry.logo, m.year.takeIf { it > 0 }?.toString() ?: m.entry.group, null, m.id in vm.favorites,
                    onClick = { vm.play(PlayRequest(listOf(vm.moviePlayable(m)), 0, live = false, startPosition = vm.resumePositionFor(m.entry.url))) },
                    onLong = { vm.toggleFavorite(m.id) },
                    progress = vm.resumeProgress(m.entry.url),
                    focusRequester = if (i == 0) first else null,
                )
            }
        }
    }
}

@Composable
private fun SeriesRow(vm: AppViewModel, series: List<Series>, first: FocusRequester? = null) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(6.dp)) {
        items(series.size, key = { "$it:" + series[it].id }) { i ->
            val s = series[i]
            Box(Modifier.width(104.dp)) {
                PosterCard(
                    s.name, s.cover, if (s.episodeCount > 0) "${s.seasons.size} temp. · ${s.episodeCount} ep." else s.group, null, s.id in vm.favorites,
                    onClick = { vm.navigate(Screen.SeriesDetail(s.key)) }, onLong = { vm.toggleFavorite(s.id) },
                    focusRequester = if (i == 0) first else null,
                )
            }
        }
    }
}

// =================================================================================== favoritos

@Composable
fun FavoritesScreen(vm: AppViewModel) {
    val favs = vm.favorites
    val channels = remember(favs, vm.visibleChannels) { vm.visibleChannels.filter { it.id in favs } }
    val movies = remember(favs, vm.library) { vm.library.movies.filter { it.id in favs } }
    val series = remember(favs, vm.library) { vm.library.series.filter { it.id in favs } }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(60); runCatching { first.requestFocus() } }

    LazyColumn(
        Modifier.fillMaxSize().padding(end = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(top = 18.dp, bottom = 30.dp),
    ) {
        item { ScreenHeader("Favoritos", null) }
        if (channels.isEmpty() && movies.isEmpty() && series.isEmpty()) {
            item { EmptyState("Segure OK em qualquer canal, filme ou série para favoritar.") }
        }
        if (channels.isNotEmpty()) {
            item { SectionTitle("Canais", channels.size) }
            item { ChannelsRow(vm, channels, first) }
        }
        if (movies.isNotEmpty()) {
            item { SectionTitle("Filmes", movies.size) }
            item { MoviesRow(vm, movies, if (channels.isEmpty()) first else null) }
        }
        if (series.isNotEmpty()) {
            item { SectionTitle("Séries", series.size) }
            item { SeriesRow(vm, series, if (channels.isEmpty() && movies.isEmpty()) first else null) }
        }
    }
}

// =================================================================================== busca geral

@Composable
fun SearchScreen(vm: AppViewModel) {
    var query by rememberSaveable { mutableStateOf("") }
    val results by produceState(SearchResults.EMPTY, query, vm.library, vm.visibleChannels) {
        delay(250)
        value = vm.search(query)
    }
    Column(Modifier.fillMaxSize().padding(top = 18.dp, end = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ScreenHeader("Buscar", null)
        SearchField(query, { query = it }, "Canais, filmes e séries… (aperte OK para digitar)", Modifier.fillMaxWidth())
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 30.dp)) {
            if (query.length < 2) {
                item { EmptyState("Digite pelo menos 2 letras. A busca ignora acentos e maiúsculas.") }
            } else if (results.channels.isEmpty() && results.movies.isEmpty() && results.series.isEmpty()) {
                item { EmptyState("Nada encontrado para “$query”.") }
            }
            if (results.channels.isNotEmpty()) {
                item { SectionTitle("Canais ao vivo", results.channels.size) }
                item { ChannelsRow(vm, results.channels) }
            }
            if (results.movies.isNotEmpty()) {
                item { SectionTitle("Filmes", results.movies.size) }
                item { MoviesRow(vm, results.movies) }
            }
            if (results.series.isNotEmpty()) {
                item { SectionTitle("Séries", results.series.size) }
                item { SeriesRow(vm, results.series) }
            }
        }
    }
}

// =================================================================================== ajustes

@Composable
fun SettingsScreen(vm: AppViewModel) {
    var showManage by remember { mutableStateOf(false) }
    var pinMode by remember { mutableStateOf<String?>(null) } // "manage", "create", "disable"
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(60); runCatching { first.requestFocus() } }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize().padding(end = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 18.dp, bottom = 30.dp),
        ) {
            item { ScreenHeader("Ajustes", null) }
            item {
                SettingsCard(Ic.ListIc, Grad.Home, "Sua lista", vm.prefs.playlistName.ifEmpty { "Minha lista" }) {
                    Text(vm.prefs.playlistUrl, style = T.Small, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("Salva no aparelho · ${updatedLabel(vm.prefs.lastUpdated)}", style = T.Small)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                        SaquaButton("Atualizar agora", { vm.reload() }, icon = Ic.Refresh, primary = true, focusRequester = first)
                        SaquaButton("Trocar lista", { vm.openSetup() }, icon = Ic.Link)
                    }
                }
            }
            item {
                SettingsCard(Ic.Live, Grad.Live, "Canais ao vivo", "${vm.visibleChannels.size} de ${vm.library.live.size} canais visíveis") {
                    Text("Escolha quais categorias e canais aparecem em Ao Vivo.", style = T.Small)
                    Row(Modifier.padding(top = 6.dp)) {
                        SaquaButton("Gerenciar canais", {
                            if (vm.pinEnabled && vm.hasPin) pinMode = "manage" else showManage = true
                        }, icon = Ic.EyeOff)
                    }
                }
            }
            item {
                SettingsCard(Ic.Lock, Grad.Movies, "PIN", if (vm.pinEnabled) "Ativado" else "Desativado") {
                    Text("Quando ativado, o PIN é pedido para abrir \"Gerenciar canais\" (onde ficam as categorias ocultas).", style = T.Small)
                    Focusable(
                        onClick = { pinMode = if (vm.pinEnabled) "disable" else "create" },
                        modifier = Modifier.padding(top = 6.dp).height(40.dp), shape = RoundedCornerShape(13.dp), background = C.GlassStrong,
                    ) { _ ->
                        Row(Modifier.padding(horizontal = 14.dp).align(Alignment.Center), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Toggle(vm.pinEnabled)
                            Text(if (vm.pinEnabled) "Desativar PIN" else "Ativar PIN", style = T.Button)
                        }
                    }
                }
            }
            item {
                SettingsCard(Ic.Clock, Grad.Series, "Guia de programação", vm.prefs.epgUrl.ifBlank { "Automático (da lista), se disponível" }) {
                    Row(Modifier.padding(top = 6.dp)) { SaquaButton("Atualizar guia", { vm.loadEpg(force = true) }, icon = Ic.Refresh) }
                }
            }
            item {
                SettingsCard(Ic.Trash, Grad.Settings, "Continuar assistindo", "${vm.history.size} itens") {
                    Row(Modifier.padding(top = 6.dp)) { SaquaButton("Limpar histórico", { vm.clearHistory() }, icon = Ic.Trash) }
                }
            }
            item {
                SettingsCard(Ic.Refresh, Grad.Home, "Atualizar o app", "Versões novas chegam direto do GitHub") {
                    UpdateSection(vm)
                }
            }
        }

        when (pinMode) {
            "manage" -> PinDialog("Digite o PIN", "Para gerenciar canais e categorias ocultas.", { p ->
                if (vm.checkPin(p)) { pinMode = null; showManage = true; true } else false
            }, { pinMode = null })
            "create" -> PinDialog("Crie um PIN", "Escolha 4 números.", { p -> vm.setPinProtection(true, p); pinMode = null; true }, { pinMode = null })
            "disable" -> PinDialog("Digite o PIN atual", "Para desativar a proteção.", { p ->
                if (vm.checkPin(p)) { vm.setPinProtection(false); pinMode = null; true } else false
            }, { pinMode = null })
        }
        if (showManage) ManageChannelsDialog(vm) { showManage = false }
    }
}

@Composable
private fun SettingsCard(icon: ImageVector, colors: List<Color>, title: String, subtitle: String, content: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().glass(RoundedCornerShape(22.dp)).padding(18.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        AppIcon(icon, colors, size = 44.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = T.H2)
            Text(subtitle, style = T.Body.copy(color = C.Ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
            content()
        }
    }
}
