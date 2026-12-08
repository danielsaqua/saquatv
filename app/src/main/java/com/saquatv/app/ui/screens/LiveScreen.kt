package com.saquatv.app.ui.screens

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import com.saquatv.app.data.Channel
import com.saquatv.app.data.LibraryBuilder
import com.saquatv.app.player.PreviewVideo
import com.saquatv.app.ui.components.ChannelLogo
import com.saquatv.app.ui.components.FiltersButton
import com.saquatv.app.ui.components.OptionGroup
import com.saquatv.app.ui.components.OptionsDialog
import com.saquatv.app.ui.components.FitText
import com.saquatv.app.ui.components.cleanCategory
import com.saquatv.app.ui.components.Chip
import com.saquatv.app.ui.components.Focusable
import com.saquatv.app.ui.components.GlassPanel
import com.saquatv.app.ui.components.KeyHint
import com.saquatv.app.ui.components.LiveBadge
import com.saquatv.app.ui.components.PinDialog
import com.saquatv.app.ui.components.SaquaButton
import com.saquatv.app.ui.components.SearchField
import com.saquatv.app.ui.theme.C
import com.saquatv.app.ui.theme.Ic
import com.saquatv.app.ui.theme.T
import com.saquatv.app.ui.theme.glass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val ALL = "__all__"
private const val FAVS = "__favs__"
private val QUALITY = Regex("""(?i)\b(4K|UHD|FHD|FULL ?HD|HD|SD|H265|HEVC)\b""")

@Immutable
private data class LiveFilters(val hd: Boolean = false, val guide: Boolean = false, val favs: Boolean = false, val az: Boolean = false)

fun qualityOf(name: String): String? = QUALITY.find(name)?.value?.uppercase()?.let {
    when { it.startsWith("FULL") -> "FHD"; it == "UHD" -> "4K"; it == "H265" || it == "HEVC" -> "HEVC"; else -> it }
}

@Composable
fun LiveScreen(vm: AppViewModel) {
    var selected by rememberSaveable { mutableStateOf(ALL) }
    var query by rememberSaveable { mutableStateOf("") }
    var filters by remember { mutableStateOf(LiveFilters()) }
    var showFilters by remember { mutableStateOf(false) }
    val filtersActive = listOf(filters.hd, filters.guide, filters.az).count { it }
    var focusedChannel by remember { mutableStateOf<Channel?>(null) }
    var previewChannel by remember { mutableStateOf<Channel?>(null) }
    var showManage by remember { mutableStateOf(false) }
    var askPin by remember { mutableStateOf(false) }
    val firstCategory = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { firstCategory.requestFocus() } }

    // A prévia só troca de canal depois que o foco "assenta" (evita abrir stream a cada passo).
    LaunchedEffect(focusedChannel) {
        delay(800)
        previewChannel = focusedChannel
    }

    val cats = vm.visibleLive
    val favs = vm.favorites
    val guide = vm.guide
    val channels by produceState(emptyList<Channel>(), selected, query, filters, cats, favs, guide) {
        if (query.isNotEmpty()) delay(200)
        value = withContext(Dispatchers.Default) {
            var list: List<Channel> = when (selected) {
                ALL -> vm.visibleChannels
                FAVS -> vm.visibleChannels.filter { it.id in favs }
                else -> cats.firstOrNull { it.name == selected }?.items ?: emptyList()
            }
            val q = LibraryBuilder.normalize(query)
            if (q.isNotEmpty()) {
                list = list.filter { ch ->
                    vm.normalized(ch.id, ch.name).contains(q) ||
                        guide.nowAndNext(ch).first?.title?.let { LibraryBuilder.normalize(it).contains(q) } == true
                }
            }
            if (filters.hd) list = list.filter { qualityOf(it.name).let { q2 -> q2 == "HD" || q2 == "FHD" || q2 == "4K" } }
            if (filters.guide) list = list.filter { guide.programsFor(it).isNotEmpty() }
            if (filters.favs) list = list.filter { it.id in favs }
            if (filters.az) list = list.sortedBy { vm.normalized(it.id, it.name) }
            list
        }
    }

    val title = when (selected) { ALL -> "Todos os canais"; FAVS -> "Favoritos"; else -> cleanCategory(selected) }
    val playerOpen = vm.player != null

    Box(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxSize().padding(top = 16.dp, end = 16.dp, bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            // ------------------------------------------------ categorias
            GlassPanel(Modifier.width(205.dp).fillMaxHeight(), shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.padding(horizontal = 8.dp, vertical = 14.dp)) {
                    Text("CATEGORIAS", style = T.Label, modifier = Modifier.padding(start = 8.dp, bottom = 8.dp))
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp), contentPadding = PaddingValues(vertical = 4.dp, horizontal = 2.dp)) {
                        item(key = ALL) {
                            CategoryRow("Todos", vm.visibleChannels.size, selected == ALL, firstCategory) { selected = ALL }
                        }
                        item(key = FAVS) {
                            CategoryRow("Favoritos", vm.visibleChannels.count { it.id in favs }, selected == FAVS) { selected = FAVS }
                        }
                        itemsIndexed(cats, key = { _, c -> "c:" + c.name }) { _, c ->
                            CategoryRow(cleanCategory(c.name), c.items.size, selected == c.name) { selected = c.name }
                        }
                        item(key = "__manage__") {
                            Focusable(
                                onClick = { if (vm.pinEnabled && vm.hasPin) askPin = true else showManage = true },
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 44.dp),
                                shape = RoundedCornerShape(12.dp), background = Color(0x14141826), focusedBackground = Color.White,
                                focusedScale = 1.03f,
                            ) { _ ->
                                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Ic.EyeOff, null, tint = C.Ink2, modifier = Modifier.size(16.dp))
                                    Text("Esconder ou mostrar canais", style = T.Title.copy(fontSize = 13.5.sp, color = C.Ink2))
                                }
                            }
                        }
                    }
                }
            }

            // ------------------------------------------------ canais
            Column(Modifier.width(345.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.padding(start = 4.dp)) {
                    Text(title, style = T.H1, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${channels.size} canais" + if (filtersActive > 0) " · com filtro" else "",
                        style = T.Small.copy(color = if (filtersActive > 0) C.Accent else C.Muted, fontWeight = FontWeight.SemiBold),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    SearchField(query, { query = it }, "Buscar canal…", Modifier.weight(1f))
                    FiltersButton(filtersActive) { showFilters = true }
                }
                val listState = rememberLazyListState()
                LaunchedEffect(selected, query, filters) { listState.scrollToItem(0) }
                LazyColumn(
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(vertical = 6.dp, horizontal = 4.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    itemsIndexed(channels, key = { i, c -> "$i:" + c.id }, contentType = { _, _ -> "ch" }) { index, ch ->
                        ChannelRow(
                            ch = ch,
                            now = guide.nowAndNext(ch).first?.title,
                            favorite = ch.id in favs,
                            onFocus = { focusedChannel = ch },
                            onClick = {
                                vm.play(PlayRequest(channels.map { vm.channelPlayable(it) }, index, live = true))
                            },
                            onLong = { vm.toggleFavorite(ch.id) },
                        )
                    }
                }
            }

            // ------------------------------------------------ prévia + guia
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(20.dp)).background(Color(0xFF1A2233)),
                ) {
                    val pc = previewChannel
                    // A prévia sai da tela enquanto o player cheio está aberto (duas superfícies de vídeo
                    // ao mesmo tempo podem se sobrepor e muitas TV boxes só têm um decodificador livre).
                    if (pc != null && !playerOpen) {
                        PreviewVideo(vm.channelPlayable(pc), active = !showManage, modifier = Modifier.fillMaxSize())
                        LiveBadge(Modifier.align(Alignment.TopStart).padding(10.dp))
                    } else {
                        Icon(Ic.Live, null, tint = Color(0xFF3A4560), modifier = Modifier.align(Alignment.Center).size(40.dp))
                    }
                }
                val info = focusedChannel ?: previewChannel
                Column(
                    Modifier.fillMaxWidth().glass(RoundedCornerShape(20.dp)).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (info == null) {
                        Text("Escolha um canal", style = T.H2)
                        Text("A prévia aparece aqui. Aperte OK para assistir em tela cheia.", style = T.Body)
                    } else {
                        val (now, next) = guide.nowAndNext(info)
                        Text("${info.number} · ${info.name}", style = T.Title.copy(color = C.Accent), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(now?.title ?: cleanCategory(info.entry.group), style = T.H2, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (now != null) Text("${hhmm(now.start)} – ${hhmm(now.stop)}", style = T.Small)
                        else Text("Sem guia de programação para este canal", style = T.Small)
                        if (next.isNotEmpty()) {
                            Box(Modifier.fillMaxWidth().padding(vertical = 6.dp).height(1.dp).background(C.Hairline))
                            Text("A SEGUIR", style = T.Label)
                            next.take(2).forEach { p ->
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 3.dp)) {
                                    Text(hhmm(p.start), style = T.Small.copy(fontWeight = FontWeight.Bold), modifier = Modifier.width(38.dp))
                                    Text(p.title, style = T.Body.copy(color = C.Ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    KeyHint("OK", "assistir em tela cheia")
                    KeyHint("Segurar OK", "favoritar o canal")
                }
            }
        }

        if (askPin) {
            PinDialog(
                title = "Digite o PIN",
                subtitle = "Para gerenciar canais e categorias ocultas.",
                onSubmit = { pin -> if (vm.checkPin(pin)) { askPin = false; showManage = true; true } else false },
                onDismiss = { askPin = false },
            )
        }
        if (showManage) ManageChannelsDialog(vm) { showManage = false }
        if (showFilters) {
            OptionsDialog(
                "Filtrar canais",
                listOf(
                    OptionGroup("Qualidade", listOf("Todos os canais", "Só HD e 4K"), if (filters.hd) 1 else 0) { filters = filters.copy(hd = it == 1) },
                    OptionGroup("Guia de programação", listOf("Todos os canais", "Só com programação"), if (filters.guide) 1 else 0) { filters = filters.copy(guide = it == 1) },
                    OptionGroup("Ordenar", listOf("Ordem da lista", "Nome (A–Z)"), if (filters.az) 1 else 0) { filters = filters.copy(az = it == 1) },
                ),
                onReset = { filters = LiveFilters() },
                onClose = { showFilters = false },
            )
        }
    }
}

private val HHMM = SimpleDateFormat("HH:mm", Locale("pt", "BR"))
fun hhmm(t: Long): String = HHMM.format(Date(t))

@Composable
private fun CategoryRow(name: String, count: Int, selected: Boolean, focusRequester: FocusRequester? = null, onSelect: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    // Ao parar o foco numa categoria por um instante, ela é aberta (sem precisar apertar OK).
    LaunchedEffect(focused) { if (focused && !selected) { delay(350); onSelect() } }
    Focusable(
        onClick = onSelect,
        onFocusChange = { focused = it },
        modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
        shape = RoundedCornerShape(12.dp),
        background = if (selected) C.Ink else Color.Transparent,
        focusedBackground = if (selected) C.Ink else Color.White,
        focusedScale = 1.03f,
        focusRequester = focusRequester,
    ) { isFocused ->
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            FitText(
                name, isFocused, modifier = Modifier.weight(1f), maxLines = 2,
                style = T.Title.copy(fontSize = 14.5.sp, color = if (selected) Color.White else C.Ink, fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold),
            )
            Text(
                count.toString(),
                style = T.Small.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = if (selected) Color.White else C.Muted),
                modifier = Modifier.clip(RoundedCornerShape(7.dp)).background(if (selected) Color(0x2EFFFFFF) else Color(0x0F141826)).padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun ChannelRow(ch: Channel, now: String?, favorite: Boolean, onFocus: () -> Unit, onClick: () -> Unit, onLong: () -> Unit) {
    val quality = remember(ch.name) { qualityOf(ch.name) }
    Focusable(
        onClick = onClick, onLongClick = onLong, onFocus = onFocus,
        modifier = Modifier.fillMaxWidth().height(58.dp),
        shape = RoundedCornerShape(14.dp),
        background = Color(0x99FFFFFF), focusedBackground = Color.White,
        focusedScale = 1.03f,
    ) { isFocused ->
        Row(Modifier.fillMaxSize().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(ch.number.toString(), style = T.Small.copy(fontWeight = FontWeight.Bold), modifier = Modifier.width(34.dp), maxLines = 1)
            ChannelLogo(ch.entry.logo, ch.name, 44.dp, 34.dp)
            Column(Modifier.weight(1f)) {
                FitText(ch.name, isFocused, T.Title.copy(fontSize = 15.sp))
                FitText(now ?: cleanCategory(ch.entry.group), isFocused, T.Small)
            }
            if (favorite) Icon(Ic.StarFilled, null, tint = Color(0xFFFFB020), modifier = Modifier.size(13.dp))
            if (quality != null) Text(
                quality, style = T.Label.copy(color = Color.White, fontSize = 8.5.sp, letterSpacing = 0.5.sp),
                modifier = Modifier.clip(RoundedCornerShape(5.dp)).background(C.Ink).padding(horizontal = 5.dp, vertical = 2.dp),
            )
        }
    }
}
