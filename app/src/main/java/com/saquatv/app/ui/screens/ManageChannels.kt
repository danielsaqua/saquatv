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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.clip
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
import com.saquatv.app.ui.components.FitText
import com.saquatv.app.ui.components.Focusable
import com.saquatv.app.ui.components.GlassPanel
import com.saquatv.app.ui.components.KeyHint
import com.saquatv.app.ui.components.PinDialog
import com.saquatv.app.ui.components.SaquaButton
import com.saquatv.app.ui.components.SearchField
import com.saquatv.app.ui.components.Toggle
import com.saquatv.app.ui.components.cleanCategory
import com.saquatv.app.ui.components.trapFocus
import com.saquatv.app.ui.theme.C
import com.saquatv.app.ui.theme.Grad
import com.saquatv.app.ui.theme.Ic
import com.saquatv.app.ui.theme.T
import com.saquatv.app.ui.theme.glass
import java.text.NumberFormat
import java.util.Locale

private val ORANGE = Color(0xFFD9730D)

/**
 * Janela "Escolha o que aparece em Ao Vivo".
 * Esquerda: categorias (OK liga/desliga a categoria inteira). Direita: canais da categoria em foco,
 * um por linha com o nome inteiro (OK marca/desmarca). Nada muda até apertar "Salvar escolhas".
 */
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
    val changed = hiddenCats != vm.hiddenCategories || hiddenCh != vm.hiddenChannels

    Box(Modifier.fillMaxSize().background(Color(0x59141826)).trapFocus(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 36.dp, vertical = 22.dp)
                .glass(RoundedCornerShape(30.dp), fill = Color(0xF2FFFFFF), elevation = 40.dp)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // ---------------------------------------------------------------- cabeçalho
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                AppIcon(Ic.Eye, Grad.Live, size = 42.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Escolha o que aparece em Ao Vivo", style = T.H1.copy(fontSize = 23.sp))
                    Text("Desligue uma categoria inteira ou desmarque só alguns canais.", style = T.Body)
                }
                Column(
                    Modifier.glass(RoundedCornerShape(16.dp), fill = Color(0xFFF4F2FF)).padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.End,
                ) {
                    Text("${nf.format(visible)} de ${nf.format(total)}", style = T.H1.copy(fontSize = 21.sp, color = C.Accent))
                    Text("canais vão aparecer", style = T.Small)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                SearchField(query, { query = it; selected = 0 }, "Procurar categoria ou canal… (OK para digitar)", Modifier.weight(1f))
                SaquaButton("Mostrar todos", { hiddenCats = emptySet(); hiddenCh = emptySet() }, icon = Ic.Eye)
                SaquaButton("Esconder todos", { hiddenCats = all.map { it.name }.toSet() }, icon = Ic.EyeOff)
            }

            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                // ------------------------------------------------------------ categorias
                GlassPanel(Modifier.width(340.dp).fillMaxHeight(), shape = RoundedCornerShape(22.dp), fill = Color(0xFFF6F7FB)) {
                    Column(Modifier.padding(10.dp)) {
                        Text("1. CATEGORIAS", style = T.Label, modifier = Modifier.padding(start = 8.dp, top = 2.dp))
                        Text("OK liga ou desliga a categoria", style = T.Small, modifier = Modifier.padding(start = 8.dp, bottom = 8.dp))
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp), contentPadding = PaddingValues(4.dp)) {
                            items(cats.size, key = { all[cats[it]].name }) { pos ->
                                val cat = all[cats[pos]]
                                val on = cat.name !in hiddenCats
                                val shown = if (on) cat.items.count { it.id !in hiddenCh } else 0
                                val isSel = pos == selected
                                Focusable(
                                    onClick = {
                                        hiddenCats = if (on) hiddenCats + cat.name else hiddenCats - cat.name
                                        selected = pos
                                    },
                                    onFocus = { selected = pos },
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    background = if (isSel) Color.White else Color.Transparent,
                                    focusedScale = 1.02f,
                                    focusRequester = if (pos == 0) first else null,
                                ) { focused ->
                                    Row(
                                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            FitText(
                                                cleanCategory(cat.name), focused,
                                                T.Title.copy(fontSize = 15.sp, color = if (on) C.Ink else C.Muted2),
                                                maxLines = 2,
                                            )
                                            val (status, color) = when {
                                                !on -> "Escondida · ${cat.items.size} canais" to C.Muted2
                                                shown == 0 -> "Ligada, mas nenhum canal marcado" to ORANGE
                                                shown == cat.items.size -> "Aparece · todos os ${cat.items.size} canais" to C.Success
                                                else -> "Aparece · $shown de ${cat.items.size} canais" to C.Success
                                            }
                                            Text(status, style = T.Small.copy(color = color, fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Toggle(on)
                                            Text(if (on) "SIM" else "NÃO", style = T.Label.copy(fontSize = 9.5.sp, color = if (on) C.Success else C.Muted2))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // ------------------------------------------------------------ canais
                GlassPanel(Modifier.weight(1f).fillMaxHeight(), shape = RoundedCornerShape(22.dp), fill = Color(0xFFF6F7FB)) {
                    Column(Modifier.padding(10.dp)) {
                        val catOn = current != null && current.name !in hiddenCats
                        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 4.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("2. CANAIS DE", style = T.Label)
                                Text(
                                    current?.let { cleanCategory(it.name) } ?: "—",
                                    style = T.H2.copy(fontSize = 18.sp), maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    if (current == null) "" else if (!catOn) "Categoria escondida: ligue-a para escolher canais" else "OK marca ou desmarca o canal",
                                    style = T.Small.copy(color = if (catOn) C.Muted else ORANGE, fontWeight = FontWeight.SemiBold),
                                )
                            }
                            if (current != null) {
                                val allOn = catOn && channels.none { it.id in hiddenCh }
                                SaquaButton(
                                    if (allOn) "Desmarcar todos" else "Marcar todos",
                                    {
                                        val ids = channels.map { it.id }.toSet()
                                        if (allOn) hiddenCh = hiddenCh + ids
                                        else { hiddenCh = hiddenCh - ids; hiddenCats = hiddenCats - current.name }
                                    },
                                    icon = if (allOn) Ic.EyeOff else Ic.Check,
                                )
                            }
                        }
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            contentPadding = PaddingValues(4.dp),
                            modifier = Modifier.alpha(if (catOn) 1f else 0.5f),
                        ) {
                            items(channels, key = { it.id }) { ch ->
                                val on = ch.id !in hiddenCh
                                Focusable(
                                    onClick = {
                                        hiddenCh = if (on) hiddenCh + ch.id else hiddenCh - ch.id
                                        if (!on && current != null) hiddenCats = hiddenCats - current.name
                                    },
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    background = Color.White, focusedBackground = Color.White,
                                    focusedScale = 1.015f,
                                ) { focused ->
                                    Row(
                                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        CheckMark(on && catOn)
                                        ChannelLogo(ch.entry.logo, ch.name, 44.dp, 34.dp)
                                        FitText(
                                            ch.name, focused,
                                            T.Title.copy(fontSize = 15.sp, color = if (on) C.Ink else C.Muted2),
                                            modifier = Modifier.weight(1f), maxLines = 2,
                                        )
                                        StatusPill(on && catOn)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ---------------------------------------------------------------- rodapé
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Focusable(
                    onClick = { if (vm.pinEnabled) vm.setPinProtection(false) else creatingPin = true },
                    shape = RoundedCornerShape(13.dp), focusedScale = 1.03f, background = Color(0xFFF6F7FB),
                    modifier = Modifier.heightIn(min = 40.dp),
                ) { _ ->
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Toggle(vm.pinEnabled)
                        Text(if (vm.pinEnabled) "PIN ligado" else "Pedir PIN para abrir esta janela", style = T.Body.copy(color = C.Ink, fontWeight = FontWeight.SemiBold))
                    }
                }
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    KeyHint("◀ ▶", "categorias / canais")
                    KeyHint("Voltar", "sair sem salvar")
                }
                SaquaButton("Cancelar", onClose)
                SaquaButton(if (changed) "Salvar escolhas" else "Salvar", { vm.saveHidden(hiddenCats, hiddenCh); onClose() }, primary = true, icon = Ic.Check)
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

@Composable
private fun StatusPill(on: Boolean) {
    Row(
        Modifier.clip(RoundedCornerShape(9.dp)).background(if (on) Color(0x1F22B573) else Color(0x14141826)).padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(if (on) C.Success else C.Muted2))
        Text(if (on) "Aparece" else "Escondido", style = T.Small.copy(color = if (on) Color(0xFF167A4D) else C.Muted, fontWeight = FontWeight.Bold))
    }
}
