package com.saquatv.app.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saquatv.app.ui.theme.C
import com.saquatv.app.ui.theme.Ic
import com.saquatv.app.ui.theme.T
import com.saquatv.app.ui.theme.glass

class OptionGroup(val label: String, val options: List<String>, val selected: Int, val onSelect: (Int) -> Unit)

/** Painel lateral de filtros: cada grupo é uma lista de opções grandes; a marcada aparece escura. */
@Composable
fun OptionsDialog(title: String, groups: List<OptionGroup>, onReset: () -> Unit, onClose: () -> Unit) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
    BackHandler { onClose() }
    Box(Modifier.fillMaxSize().background(Color(0x59141826)).trapFocus()) {
        Column(
            Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(horizontal = 36.dp, vertical = 22.dp).width(360.dp)
                .glass(RoundedCornerShape(28.dp), fill = Color(0xF5FFFFFF), elevation = 30.dp).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(title, style = T.H1.copy(fontSize = 22.sp))
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                groups.forEachIndexed { gi, g ->
                    Text(g.label.uppercase(), style = T.Label, modifier = Modifier.padding(start = 4.dp, top = if (gi == 0) 0.dp else 8.dp))
                    g.options.forEachIndexed { i, opt ->
                        val sel = i == g.selected
                        Focusable(
                            onClick = { g.onSelect(i) },
                            modifier = Modifier.fillMaxWidth().height(44.dp),
                            shape = RoundedCornerShape(13.dp),
                            background = if (sel) C.Ink else Color(0xFFF1F2F7),
                            focusedBackground = if (sel) C.Ink else Color.White,
                            focusedScale = 1.02f,
                            focusRequester = if (gi == 0 && i == 0) first else null,
                        ) { _ ->
                            Row(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(opt, style = T.Title.copy(color = if (sel) Color.White else C.Ink), modifier = Modifier.weight(1f))
                                if (sel) Icon(Ic.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SaquaButton("Limpar filtros", onReset, icon = Ic.Refresh)
                SaquaButton("Pronto", onClose, primary = true, icon = Ic.Check)
            }
        }
    }
}

/** Botão "Filtros" que mostra quantos filtros estão ligados. */
@Composable
fun FiltersButton(active: Int, onClick: () -> Unit) {
    SaquaButton(if (active > 0) "Filtros ($active)" else "Filtros", onClick, icon = Ic.Settings, primary = active > 0)
}
