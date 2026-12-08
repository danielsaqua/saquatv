package com.saquatv.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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
import com.saquatv.app.data.Episode
import com.saquatv.app.data.Series
import com.saquatv.app.ui.components.Focusable
import com.saquatv.app.ui.components.PosterArt
import com.saquatv.app.ui.components.SaquaButton
import com.saquatv.app.ui.theme.C
import com.saquatv.app.ui.theme.Ic
import com.saquatv.app.ui.theme.T
import com.saquatv.app.ui.theme.glass

@Composable
fun SeriesDetailScreen(vm: AppViewModel, key: String) {
    val initial = vm.seriesFor(key)
    if (initial == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Série não encontrada.", style = T.H2) }
        return
    }
    var series by remember(key) { mutableStateOf(initial) }
    var loadError by remember(key) { mutableStateOf<String?>(null) }
    var attempt by remember(key) { mutableIntStateOf(0) }
    LaunchedEffect(key, attempt) {
        if (series.needsEpisodes) {
            loadError = null
            try {
                vm.ensureEpisodes(key)?.let { series = it }
                if (series.seasons.isEmpty()) loadError = "Esta série ainda não tem episódios no servidor."
            } catch (e: Exception) {
                loadError = "Não foi possível carregar os episódios. Aperte OK em \"Tentar de novo\"."
            }
        }
    }
    val all = remember(series) { series.seasons.flatMap { it.episodes } }
    val last = vm.history.firstOrNull { it.seriesKey == key }
    val continueEp = remember(last, all) { last?.let { h -> all.firstOrNull { it.entry.url == h.url } } }
    var seasonIdx by rememberSaveable(key) {
        mutableIntStateOf(continueEp?.let { e -> series.seasons.indexOfFirst { it.number == e.season } }?.coerceAtLeast(0) ?: 0)
    }
    var resumeFor by remember { mutableStateOf<Pair<Episode, Long>?>(null) }
    val playFocus = remember { FocusRequester() }
    // O botão principal muda (carregando → assistir), então o foco é pedido de novo a cada troca.
    LaunchedEffect(all.isNotEmpty(), loadError) { runCatching { playFocus.requestFocus() } }
    LaunchedEffect(continueEp) {
        continueEp?.let { e -> series.seasons.indexOfFirst { it.number == e.season }.takeIf { it >= 0 }?.let { seasonIdx = it } }
    }

    fun start(ep: Episode, position: Long) {
        val idx = all.indexOf(ep).coerceAtLeast(0)
        vm.play(PlayRequest(all.map { vm.episodePlayable(series, it) }, idx, live = false, startPosition = position))
    }
    fun open(ep: Episode) {
        val pos = vm.resumePositionFor(ep.entry.url)
        if (pos > 0) resumeFor = ep to pos else start(ep, 0)
    }

    val fav = series.id in vm.favorites
    val season = series.seasons.getOrNull(seasonIdx) ?: series.seasons.firstOrNull()

    Box(Modifier.fillMaxSize()) {
        // Fundo: capa grande à direita, dissolvendo no fundo claro.
        Box(Modifier.align(Alignment.TopEnd).fillMaxWidth(0.62f).height(330.dp)) {
            PosterArt(series.cover, series.name, Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Color(0xFFF2F3F9), Color(0x00F2F3F9)), endX = 380f)))
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xFFF2F3F9)), startY = 420f)))
        }

        Column(Modifier.fillMaxSize().padding(start = 32.dp, top = 22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            SaquaButton("Séries", { vm.back() }, icon = Ic.Back)
            Column(
                Modifier.width(430.dp).glass(RoundedCornerShape(24.dp), fill = Color(0x9EFFFFFF)).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("SÉRIE", style = T.Label.copy(color = Color.White, fontSize = 9.sp), modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(Color(0xFF1592D8)).padding(horizontal = 7.dp, vertical = 3.dp))
                    Text(series.group.uppercase(), style = T.Label.copy(fontSize = 9.sp), maxLines = 1, modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(Color(0x12141826)).padding(horizontal = 7.dp, vertical = 3.dp))
                }
                Text(series.name, style = T.Display.copy(fontSize = 30.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(
                        series.year.takeIf { it > 0 }?.toString(),
                        when (series.seasons.size) { 0 -> null; 1 -> "1 temporada"; else -> "${series.seasons.size} temporadas" },
                        series.episodeCount.takeIf { it > 0 }?.let { "$it episódios" },
                    ).joinToString(" · ").ifEmpty { series.group },
                    style = T.Small.copy(color = C.Muted, fontWeight = FontWeight.SemiBold),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                    val target = continueEp ?: all.firstOrNull()
                    when {
                        target != null -> SaquaButton(
                            if (continueEp != null) "Continuar T${target.season}:E${target.number}" else "Assistir T${target.season}:E${target.number}",
                            { open(target) }, icon = Ic.Play, primary = true, focusRequester = playFocus,
                        )
                        loadError != null -> SaquaButton("Tentar de novo", { attempt++ }, icon = Ic.Refresh, primary = true, focusRequester = playFocus)
                        else -> SaquaButton("Carregando episódios…", {}, primary = true, focusRequester = playFocus)
                    }
                    SaquaButton(
                        if (fav) "Favorita" else "Favoritar", { vm.toggleFavorite(series.id) },
                        icon = if (fav) Ic.StarFilled else Ic.Star, iconTint = Color(0xFFFFB020),
                    )
                }
            }

            if (season == null) {
                Row(
                    Modifier.glass(RoundedCornerShape(16.dp)).padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (loadError == null) CircularProgressIndicator(color = C.Accent, strokeWidth = 3.dp, modifier = Modifier.size(18.dp))
                    Text(loadError ?: "Buscando temporadas e episódios no servidor…", style = T.Body.copy(color = C.Ink))
                }
            } else Row(
                Modifier.glass(RoundedCornerShape(16.dp)).padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                // Mostra até 12 temporadas; listas maiores rolam.
                LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(series.seasons.size) { i ->
                        val s = series.seasons[i]
                        val sel = i == seasonIdx
                        Focusable(
                            onClick = { seasonIdx = i }, onFocus = { seasonIdx = i },
                            modifier = Modifier.height(34.dp), shape = RoundedCornerShape(12.dp),
                            background = if (sel) C.Ink else Color.Transparent, focusedScale = 1.04f,
                        ) { _ ->
                            Text(
                                "Temporada ${s.number}", modifier = Modifier.align(Alignment.Center).padding(horizontal = 16.dp),
                                style = T.Title.copy(fontSize = 12.5.sp, color = if (sel) Color.White else C.Ink2),
                            )
                        }
                    }
                }
            }

            val rowState = rememberLazyListState()
            LaunchedEffect(seasonIdx) { rowState.scrollToItem(0) }
            if (season != null) LazyRow(
                state = rowState,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(end = 32.dp, top = 6.dp, bottom = 10.dp, start = 4.dp),
            ) {
                items(season.episodes.size, key = { "$it:" + season.episodes[it].id }) { idx ->
                    val ep = season.episodes[idx]
                    EpisodeCard(series, ep, vm.resumeProgress(ep.entry.url), isNext = ep == continueEp) { open(ep) }
                }
            }
        }

        resumeFor?.let { (ep, pos) ->
            ResumeDialog(
                title = "T${ep.season}:E${ep.number} · ${ep.title}", position = pos,
                onResume = { resumeFor = null; start(ep, pos) },
                onRestart = { resumeFor = null; start(ep, 0) },
                onDismiss = { resumeFor = null },
            )
        }
    }
}

@Composable
private fun EpisodeCard(series: Series, ep: Episode, progress: Float, isNext: Boolean, onClick: () -> Unit) {
    Column(Modifier.width(200.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Focusable(onClick = onClick, modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f), shape = RoundedCornerShape(14.dp), focusedScale = 1.06f) { focused ->
            PosterArt(ep.entry.logo.ifEmpty { series.cover }, "${series.name} ${ep.number}", Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(Color(0x33000000)))
            Box(
                Modifier.align(Alignment.Center).size(34.dp).clip(CircleShape).background(if (focused || isNext) Color(0x80FFFFFF) else Color(0x40FFFFFF)),
                contentAlignment = Alignment.Center,
            ) { Icon(Ic.Play, null, tint = Color.White, modifier = Modifier.size(15.dp)) }
            if (progress > 0f) Box(Modifier.align(Alignment.BottomStart).fillMaxWidth(progress).height(3.dp).background(Color.White))
        }
        Text("EPISÓDIO ${ep.number}", style = T.Label.copy(color = C.Accent, fontSize = 9.5.sp))
        Text(ep.title, style = T.Title.copy(fontSize = 12.5.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

