package com.saquatv.app.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saquatv.app.ui.theme.C
import com.saquatv.app.ui.theme.Grad
import com.saquatv.app.ui.theme.Ic
import com.saquatv.app.ui.theme.T
import com.saquatv.app.ui.theme.glass

private val digitKeys = mapOf(
    Key.Zero to '0', Key.One to '1', Key.Two to '2', Key.Three to '3', Key.Four to '4',
    Key.Five to '5', Key.Six to '6', Key.Seven to '7', Key.Eight to '8', Key.Nine to '9',
    Key.NumPad0 to '0', Key.NumPad1 to '1', Key.NumPad2 to '2', Key.NumPad3 to '3', Key.NumPad4 to '4',
    Key.NumPad5 to '5', Key.NumPad6 to '6', Key.NumPad7 to '7', Key.NumPad8 to '8', Key.NumPad9 to '9',
)

/** Impede que o foco saia do grupo (diálogos sobre a tela). */
@OptIn(ExperimentalComposeUiApi::class)
fun Modifier.trapFocus(): Modifier = this.focusProperties { exit = { FocusRequester.Cancel } }.focusGroup()

/** PIN de 4 dígitos: teclado na tela ou números do controle. [onSubmit] devolve false se o PIN estiver errado. */
@Composable
fun PinDialog(title: String, subtitle: String, onSubmit: (String) -> Boolean, onDismiss: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
    BackHandler { onDismiss() }

    fun press(c: Char) {
        if (pin.length >= 4) return
        pin += c
        error = false
        if (pin.length == 4) {
            if (!onSubmit(pin)) { error = true; pin = "" }
        }
    }

    Box(
        Modifier.fillMaxSize().background(Color(0x59141826))
            .onPreviewKeyEvent { ev ->
                val d = digitKeys[ev.key]
                if (d != null && ev.type == KeyEventType.KeyDown) { press(d); true } else false
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.width(320.dp).glass(RoundedCornerShape(28.dp), fill = Color(0xEBFFFFFF), elevation = 30.dp).padding(24.dp).trapFocus(),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AppIcon(Ic.Lock, Grad.Movies, size = 40.dp)
            Text(title, style = T.H1.copy(fontSize = 20.sp), textAlign = TextAlign.Center)
            Text(if (error) "PIN incorreto. Tente de novo." else subtitle, style = T.Body.copy(color = if (error) C.Live else C.Ink2), textAlign = TextAlign.Center)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                repeat(4) { i ->
                    Box(Modifier.size(14.dp).clip(CircleShape).background(if (i < pin.length) C.Accent else Color(0x33141826)))
                }
            }
            val rows = listOf("123", "456", "789", "<0")
            rows.forEachIndexed { r, row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (row.length == 2) {
                        PinKey("Apagar") { pin = pin.dropLast(1) }
                        PinKey("0") { press('0') }
                        PinKey("Fechar") { onDismiss() }
                    } else row.forEachIndexed { i, c ->
                        PinKey(c.toString(), if (r == 0 && i == 0) first else null) { press(c) }
                    }
                }
            }
        }
    }
}

@Composable
private fun PinKey(label: String, focusRequester: FocusRequester? = null, onClick: () -> Unit) {
    Focusable(
        onClick = onClick, modifier = Modifier.size(78.dp, 42.dp), shape = RoundedCornerShape(13.dp),
        background = Color(0xCCFFFFFF), focusRequester = focusRequester, focusedScale = 1.06f,
    ) { _ ->
        Text(
            label, modifier = Modifier.align(Alignment.Center),
            style = if (label.length == 1) T.H1.copy(fontSize = 19.sp) else T.Small.copy(color = C.Ink, fontWeight = FontWeight.Bold),
        )
    }
}
