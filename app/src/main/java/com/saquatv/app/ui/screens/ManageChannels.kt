package com.saquatv.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saquatv.app.AppViewModel
import com.saquatv.app.data.LibraryBuilder
import com.saquatv.app.ui.components.AppIcon
import com.saquatv.app.ui.components.ChannelLogo
import com.saquatv.app.ui.components.CheckMark
import com.saquatv.app.ui.components.Focusable
import com.saquatv.app.ui.components.GlassPanel
import com.saquatv.app.ui.components.PinDialog
import com.saquatv.app.ui.components.SaquaButton
import com.saquatv.app.ui.components.SearchField
import com.saquatv.app.ui.components.Toggle
import com.saquatv.app.ui.components.trapFocus
import com.saquatv.app.ui.theme.C
import com.saquatv.app.ui.theme.Grad
import com.saquatv.app.ui.theme.Ic
import com.saquatv.app.ui.theme.T
import com.saquatv.app.ui.theme.glass
import java.text.NumberFormat
import java.util.Locale

/** Janela "Escolha o que aparece em Ao Vivo": esconder categorias inteiras ou canais avulsos. */
@Composable
fun ManageChannelsDialog(vm: AppViewModel, onClose: () -> Unit) {
    val all = vm.library.liveCategories
    var hiddenCats by remember { mutableStateOf(vm.hiddenCategories) }
    var hiddenCh by remember { mutableStateOf(vm.hiddenChannels) }
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableIntStateOf(0) }
    var creatingPin by remember { mutableStateOf(false) }
    val nf = remember { NumberFormat.getIntegerInstance(Locale("pt", "BR")) }
    val first = remember { FocusRequester() }
    LaunchedEffect(creatingPin) { if (!creatingPin) runCatching { first.requestFocus() } }
    BackHandler(enabled = !creatingPin) { onClose() }

    val q = remember(query) { LibraryBuilder.normalize(query) }
    val cats by remember(q, all) {
        derivedStateOf {
            if (q.isEmpty()) all.indices.toList()
            else all.indices.filter { i ->
                val c = all[i]
                LibraryBuilder.normalize(c.name).contains(q) || c.items.any { vm.normalized(it.id, it.name).contains(q) }
            }
        }
    }
    val current = all.getOrNull(cats.getOrNull(selected) ?: -1)
    val channels = remember(current, q) {
        val items = current?.items.orEmpty()
        if (q.isEmpty() || current == null || LibraryBuilder.normalize(current.name).contains(q)) items
        else items.filter { vm.normalized(it.id, it.name).contains(q) }
    }
    val total = remember(all) { all.sumOf { it.items.size } }
    val visible = remember(hiddenCats, hiddenCh, all) {
        all.sumOf { c -> if (c.name in hiddenCats) 0 else c.items.count { it.id !in hiddenCh } }
    }

    Box(Modifier.fillMaxSize().background(Color(0x40141826)).trapFocus(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.width(760.dp).height(486.dp)
                .glass(RoundedCornerShape(30.dp), fill = Color(0xE0FFFFFF), elevation = 40.dp)
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AppIcon(Ic.Eye, Grad.Live, size = 38.dp)
                Column(Modifier.weight(1f)) {
                    Text("Escolha o que aparece em Ao Vivo", style = T.H1.copy(fontSize = 21.sp))
                    Text("Desligue categorias inteiras ou só os canais que não quer ver. Itens ocultos somem da lista e da busca.", style = T.Small, maxLines = 2)
                }
                Column(
                    Modifier.glass(RoundedCornerShape(14.dp), fill = Color(0xBFFFFFFF)).padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.End,
                ) {
                    Text(nf.format(visible), style = T.H1.copy(fontSize = 19.sp, color = C.Accent))
                    Text("de ${nf.format(total)} canais visíveis", style = T.Small.copy(fontSize = 10.sp))
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                SearchField(query, { query = it; selected = 0 }, "Filtrar categorias e canais…", Modifier.weight(1f))
                SaquaButton("Mostrar tudo", { hiddenCats = emptySet(); hiddenCh = emptySet() }, icon = Ic.Eye)
                SaquaButton("Ocultar tudo", { hiddenCats = all.map { it.name }.toSet() }, icon = Ic.EyeOff)
            }

            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GlassPanel(Modifier.width(270.dp).fillMaxHeight(), shape = RoundedCornerShape(20.dp), fill = Color(0x80FFFFFF)) {
                    Column(Modifier.padding(8.dp)) {
                        Text("CATEGORIAS", style = T.Label, modifier = Modifier.padding(start = 8.dp, top = 2.dp, bottom = 6.dp))
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp), contentPadding = PaddingValues(4.dp)) {
                            items(cats.size, key = { all[cats[it]].name }) { pos ->
                                val cat = all[cats[pos]]
                                val on = cat.name !in hiddenCats
                                val shown = if (on) cat.items.count { it.id !in hiddenCh } else 0
                                Focusable(
                                    onClick = {
                                        hiddenCats = if (on) hiddenCats + cat.name else hiddenCats - cat.name
                                        selected = pos
                                    },
                                    onFocus = { selected = pos },
                                    modifier = Modifier.fillMaxWidth().height(42.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    background = if (pos == selected) Color.White else Color.Transparent,
                                    focusedScale = 1.02f,
                                    focusRequester = if (pos == 0) first else null,
                                ) { _ ->
                                    Row(Modifier.fillMaxSize().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(cat.name, style = T.Title.copy(fontSize = 12.5.sp, color = if (on) C.Ink else C.Muted2), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                if (on) "$shown de ${cat.items.size} visíveis" else "oculta · ${cat.items.size} canais",
                                                style = T.Small.copy(fontSize = 10.sp),
                                            )
                                        }
                                        Toggle(on)
                                    }
                                }
                            }
                        }
                    }
                }

                GlassPanel(Modifier.weight(1f).fillMaxHeight(), shape = RoundedCornerShape(20.dp), fill = Color(0x80FFFFFF)) {
                    Column(Modifier.padding(8.dp)) {
                        val catOn = current != null && current.name !in hiddenCats
                        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 4.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            val shown = if (catOn) channels.count { it.id !in hiddenCh } else 0
                            Text(
                                "CANAIS EM ${current?.name?.uppercase() ?: "—"} · $shown DE ${channels.size}",
                                style = T.Label, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                            )
                            if (current != null) {
                                val allOn = catOn && channels.none { it.id in hiddenCh }
                                Focusable(
                                    onClick = {
                                        val ids = channels.map { it.id }.toSet()
                                        if (allOn) hiddenCh = hiddenCh + ids
                                        else { hiddenCh = hiddenCh - ids; hiddenCats = hiddenCats - current.name }
                                    },
                                    shape = RoundedCornerShape(9.dp), focusedScale = 1.04f,
                                ) { _ ->
                                    Text(
                                        if (allOn) "Desmarcar todos" else "Selecionar todos",
                                        style = T.Small.copy(color = C.Accent, fontWeight = FontWeight.Bold),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            contentPadding = PaddingValues(4.dp),
                            modifier = Modifier.alpha(if (catOn) 1f else 0.55f),
                        ) {
                            items(channels, key = { it.id }) { ch ->
                                val on = ch.id !in hiddenCh
                                Focusable(
                                    onClick = {
                                        hiddenCh = if (on) hiddenCh + ch.id else hiddenCh - ch.id
                                        if (!on && current != null) hiddenCats = hiddenCats - current.name
                                    },
                                    modifier = Modifier.fillMaxWidth().height(42.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    background = Color(0x99FFFFFF), focusedBackground = Color.White,
                                    focusedScale = 1.03f,
                                ) { _ ->
                                    Row(
                                        Modifier.fillMaxSize().padding(horizontal = 9.dp).alpha(if (on) 1f else 0.6f),
                                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp),
                                    ) {
                                        CheckMark(on && catOn)
                                        ChannelLogo(ch.entry.logo, ch.name, 30.dp, 24.dp)
                                        Text(ch.name, style = T.Title.copy(fontSize = 12.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Focusable(
                    onClick = { if (vm.pinEnabled) vm.setPinProtection(false) else creatingPin = true },
                    shape = RoundedCornerShape(12.dp), focusedScale = 1.03f, background = Color(0x99FFFFFF),
                    modifier = Modifier.weight(1f).height(40.dp),
                ) { _ ->
                    Row(Modifier.fillMaxSize().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Toggle(vm.pinEnabled)
                        Text("Proteger com PIN esta janela (para reexibir categorias ocultas, ex.: adultos)", style = T.Small.copy(color = C.Ink2), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                SaquaButton("Cancelar", onClose)
                SaquaButton("Salvar escolhas", { vm.saveHidden(hiddenCats, hiddenCh); onClose() }, primary = true)
            }
        }

        if (creatingPin) {
            PinDialog(
                title = "Crie um PIN",
                subtitle = "Escolha 4 números. Ele será pedido para abrir esta janela.",
                onSubmit = { pin -> vm.setPinProtection(true, pin); creatingPin = false; true },
                onDismiss = { creatingPin = false },
            )
        }
    }
}

