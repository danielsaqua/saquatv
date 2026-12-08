package com.saquatv.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.saquatv.app.data.Category
import com.saquatv.app.data.Channel
import com.saquatv.app.ui.components.AppIcon
import com.saquatv.app.ui.components.ChannelLogo
import com.saquatv.app.ui.components.CheckMark
import com.saquatv.app.ui.components.FitText
import com.saquatv.app.ui.components.Focusable
import com.saquatv.app.ui.components.KeyHint
import com.saquatv.app.ui.components.PinDialog
import com.saquatv.app.ui.components.SaquaButton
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

private val ORANGE = Color(0xFFC2610A)

/**
 * "Esconder ou mostrar canais" em dois passos, um de cada vez na tela:
 *  1) lista de categorias — OK liga/desliga a categoria; ▶ "Escolher canais" abre o passo 2;
 *  2) canais da categoria — OK marca/desmarca cada canal; Voltar retorna às categorias.
 * Nada muda até apertar "Salvar".
 */
@Composable
fun ManageChannelsDialog(vm: AppViewModel, onClose: () -> Unit) {
    val all = vm.library.liveCategories
    var hiddenCats by remember { mutableStateOf(vm.hiddenCategories) }
    var hiddenCh by remember { mutableStateOf(vm.hiddenChannels) }
    var openCat by remember { mutableStateOf<Category<Channel>?>(null) }
    var lastCatIndex by remember { mutableIntStateOf(0) }
    var creatingPin by remember { mutableStateOf(false) }
    val nf = remember { NumberFormat.getIntegerInstance(Locale("pt", "BR")) }
    val total = remember(all) { all.sumOf { it.items.size } }
    val visible = remember(hiddenCats, hiddenCh, all) {
        all.sumOf { c -> if (c.name in hiddenCats) 0 else c.items.count { it.id !in hiddenCh } }
    }
    val changed = hiddenCats != vm.hiddenCategories || hiddenCh != vm.hiddenChannels

    BackHandler(enabled = !creatingPin) { if (openCat != null) openCat = null else onClose() }

    Box(Modifier.fillMaxSize().background(Color(0x66141826)).trapFocus()) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 40.dp, vertical = 22.dp)
                .glass(RoundedCornerShape(28.dp), fill = Color(0xFAFFFFFF), elevation = 30.dp)
                .padding(horizontal = 22.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // ---------------------------------------------------------------- cabeçalho
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                AppIcon(Ic.Eye, Grad.Live, size = 40.dp)
                Column(Modifier.weight(1f)) {
                    val cat = openCat
                    if (cat == null) {
                        Text("Esconder ou mostrar canais", style = T.H1.copy(fontSize = 23.sp))
                        Text("Passo 1 de 2 · escolha as categorias que aparecem em Ao Vivo", style = T.Body)
                    } else {
                        Text(cleanCategory(cat.name), style = T.H1.copy(fontSize = 23.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("Passo 2 de 2 · marque os canais desta categoria que devem aparecer", style = T.Body)
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("${nf.format(visible)} de ${nf.format(total)}", style = T.H1.copy(fontSize = 20.sp, color = C.Accent))
                    Text("canais vão aparecer", style = T.Small)
                }
            }

            // ---------------------------------------------------------------- lista (ocupa o espaço que sobra)
            Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(0xFFF3F4F8))) {
                val cat = openCat
                if (cat == null) {
                    CategoryList(
                        all = all, hiddenCats = hiddenCats, hiddenCh = hiddenCh, focusIndex = lastCatIndex, active = !creatingPin,
                        onToggle = { c -> hiddenCats = if (c.name in hiddenCats) hiddenCats - c.name else hiddenCats + c.name },
                        onOpen = { i, c -> lastCatIndex = i; openCat = c },
                    )
                } else {
                    ChannelList(
                        cat = cat, catOn = cat.name !in hiddenCats, hiddenCh = hiddenCh,
                        onToggle = { ch ->
                            hiddenCh = if (ch.id in hiddenCh) hiddenCh - ch.id else hiddenCh + ch.id
                            hiddenCats = hiddenCats - cat.name
                        },
                        onAll = { show ->
                            val ids = cat.items.map { it.id }.toSet()
                            hiddenCh = if (show) hiddenCh - ids else hiddenCh + ids
                            if (show) hiddenCats = hiddenCats - cat.name
                        },
                        onBack = { openCat = null },
                    )
                }
            }

            // ---------------------------------------------------------------- rodapé
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (openCat == null) {
                    KeyHint("OK", "liga / desliga")
                    KeyHint("▶", "escolher canais")
                } else {
                    KeyHint("OK", "marca / desmarca")
                    KeyHint("Voltar", "categorias")
                }
                Box(Modifier.weight(1f))
                if (openCat == null) {
                    Focusable(
                        onClick = { if (vm.pinEnabled) vm.setPinProtection(false) else creatingPin = true },
                        shape = RoundedCornerShape(13.dp), focusedScale = 1.03f, background = Color(0xFFF3F4F8),
                        modifier = Modifier.height(40.dp),
                    ) { _ ->
                        Row(Modifier.align(Alignment.Center).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Toggle(vm.pinEnabled)
                            Text("Pedir PIN", style = T.Button)
                        }
                    }
                    SaquaButton("Mostrar todos", { hiddenCats = emptySet(); hiddenCh = emptySet() })
                }
                SaquaButton("Cancelar", onClose)
                SaquaButton(if (changed) "Salvar" else "Fechar", { vm.saveHidden(hiddenCats, hiddenCh); onClose() }, primary = true, icon = Ic.Check)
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
private fun CategoryList(
    all: List<Category<Channel>>, hiddenCats: Set<String>, hiddenCh: Set<String>, focusIndex: Int, active: Boolean,
    onToggle: (Category<Channel>) -> Unit, onOpen: (Int, Category<Channel>) -> Unit,
) {
    val state = rememberLazyListState(initialFirstVisibleItemIndex = (focusIndex - 2).coerceAtLeast(0))
    val target = remember { FocusRequester() }
    LaunchedEffect(active) { if (active) runCatching { target.requestFocus() } }
    LazyColumn(
        state = state, modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(10.dp),
    ) {
        itemsIndexed(all, key = { _, c -> c.name }) { i, cat ->
            val on = cat.name !in hiddenCats
            val shown = if (on) cat.items.count { it.id !in hiddenCh } else 0
            val (status, color) = when {
                !on -> "Escondida · nenhum canal aparece" to C.Muted2
                shown == 0 -> "Ligada, mas nenhum canal marcado" to ORANGE
                shown == cat.items.size -> "Aparece · todos os ${cat.items.size} canais" to Color(0xFF167A4D)
                else -> "Aparece · $shown de ${cat.items.size} canais" to Color(0xFF167A4D)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Focusable(
                    onClick = { onToggle(cat) },
                    modifier = Modifier.weight(1f).height(58.dp),
                    shape = RoundedCornerShape(14.dp), background = Color.White, focusedScale = 1.015f,
                    focusRequester = if (i == focusIndex) target else null,
                ) { focused ->
                    Row(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Toggle(on)
                        Column(Modifier.weight(1f)) {
                            FitText(cleanCategory(cat.name), focused, T.Title.copy(fontSize = 16.sp, color = if (on) C.Ink else C.Muted2))
                            Text(status, style = T.Small.copy(color = color, fontWeight = FontWeight.SemiBold), maxLines = 1)
                        }
                    }
                }
                Focusable(
                    onClick = { onOpen(i, cat) },
                    modifier = Modifier.width(190.dp).height(58.dp),
                    shape = RoundedCornerShape(14.dp), background = Color.White, focusedScale = 1.03f,
                ) { _ ->
                    Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Escolher canais", style = T.Button)
                        Text("›", style = T.H2)
                    }
                }
            }
        }
    }
}

@Composable
private fun ChannelList(
    cat: Category<Channel>, catOn: Boolean, hiddenCh: Set<String>,
    onToggle: (Channel) -> Unit, onAll: (Boolean) -> Unit, onBack: () -> Unit,
) {
    val first = remember { FocusRequester() }
    LaunchedEffect(cat) { runCatching { first.requestFocus() } }
    val allOn = catOn && cat.items.none { it.id in hiddenCh }
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(10.dp)) {
        item(key = "__top__") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                SaquaButton("‹ Voltar às categorias", onBack, focusRequester = first)
                SaquaButton(if (allOn) "Desmarcar todos" else "Marcar todos", { onAll(!allOn) }, icon = if (allOn) Ic.EyeOff else Ic.Check)
                if (!catOn) Text("Esta categoria está escondida. Marque um canal para ligá-la.", style = T.Small.copy(color = ORANGE, fontWeight = FontWeight.SemiBold))
            }
        }
        itemsIndexed(cat.items, key = { _, ch -> ch.id }) { _, ch ->
            val on = catOn && ch.id !in hiddenCh
            Focusable(
                onClick = { onToggle(ch) },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(14.dp), background = Color.White, focusedScale = 1.01f,
            ) { focused ->
                Row(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    CheckMark(on)
                    ChannelLogo(ch.entry.logo, ch.name, 44.dp, 34.dp)
                    FitText(ch.name, focused, T.Title.copy(fontSize = 16.sp, color = if (on) C.Ink else C.Muted2), modifier = Modifier.weight(1f))
                    Row(
                        Modifier.clip(RoundedCornerShape(9.dp)).background(if (on) Color(0x1F22B573) else Color(0x14141826)).padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(if (on) C.Success else C.Muted2))
                        Text(if (on) "Aparece" else "Escondido", style = T.Small.copy(color = if (on) Color(0xFF167A4D) else C.Muted, fontWeight = FontWeight.Bold))
                    }
                }
            }
        }
    }
}

