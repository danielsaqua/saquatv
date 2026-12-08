package com.saquatv.app.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saquatv.app.AppViewModel
import com.saquatv.app.Screen
import com.saquatv.app.data.HistoryItem
import com.saquatv.app.ui.components.AppIcon
import com.saquatv.app.ui.components.EmptyState
import com.saquatv.app.ui.components.Focusable
import com.saquatv.app.ui.components.PosterArt
import com.saquatv.app.ui.components.ProgressLine
import com.saquatv.app.ui.components.SaquaButton
import com.saquatv.app.ui.components.UpdateBanner
import com.saquatv.app.ui.theme.C
import com.saquatv.app.ui.theme.Grad
import com.saquatv.app.ui.theme.Ic
import com.saquatv.app.ui.theme.T
import com.saquatv.app.ui.theme.glass
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val PT = Locale("pt", "BR")

@Composable
fun ClockText(modifier: Modifier = Modifier) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(15_000) } }
    val fmt = remember { SimpleDateFormat("HH:mm", PT) }
    Box(modifier.height(40.dp).glass(RoundedCornerShape(13.dp)).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
        Text(fmt.format(Date(now)), style = T.H2.copy(fontSize = 16.sp))
    }
}

fun updatedLabel(ts: Long): String {
    if (ts <= 0) return "salva no aparelho"
    val then = Calendar.getInstance().apply { timeInMillis = ts }
    val today = Calendar.getInstance()
    val time = SimpleDateFormat("HH:mm", PT).format(Date(ts))
    val sameDay = then.get(Calendar.YEAR) == today.get(Calendar.YEAR) && then.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR)
    return if (sameDay) "atualizada hoje, $time" else "atualizada em " + SimpleDateFormat("dd/MM", PT).format(Date(ts))
}

@Composable
fun HomeScreen(vm: AppViewModel) {
    val lib = vm.library
    val nf = remember { NumberFormat.getIntegerInstance(PT) }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
    LaunchedEffect(vm.justLoaded) { if (vm.justLoaded) { delay(10_000); vm.justLoaded = false } }

    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> "Bom dia"
            in 12..17 -> "Boa tarde"
            else -> "Boa noite"
        }
    }

    Column(Modifier.fillMaxSize().padding(top = 26.dp, end = 26.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(greeting, style = T.Display)
                Row(
                    Modifier.glass(RoundedCornerShape(11.dp)).padding(horizontal = 11.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(C.Success))
                    Text(
                        buildAnnotatedString {
                            withStyle(SpanStyle(color = C.Ink, fontWeight = FontWeight.Bold)) { append(vm.prefs.playlistName.ifEmpty { "Minha lista" }) }
                            append(" · salva no aparelho · ")
                            append(updatedLabel(vm.prefs.lastUpdated))
                            append(" · v${com.saquatv.app.BuildConfig.VERSION_NAME}")
                        },
                        style = T.Small,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                SaquaButton("Atualizar / trocar lista", { vm.navigate(Screen.Settings) }, icon = Ic.Refresh)
                ClockText()
            }
        }

        UpdateBanner(vm)

        if (vm.justLoaded) {
            Row(
                Modifier.fillMaxWidth().glass(RoundedCornerShape(14.dp), fill = Color(0xB3E1F8EC)).padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AppIcon(Ic.Check, Grad.Success, size = 22.dp)
                Text(
                    buildAnnotatedString {
                        append("Lista carregada: ")
                        withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold)) { append("${nf.format(lib.live.size)} canais") }
                        append(", ")
                        withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold)) { append("${nf.format(lib.movies.size)} filmes") }
                        append(" e ")
                        withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold)) { append("${nf.format(lib.series.size)} séries") }
                        append(". Da próxima vez o app abre direto aqui.")
                    },
                    style = T.Body.copy(color = C.Ink),
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            HomeTile(
                "Ao Vivo", "${nf.format(vm.visibleChannels.size)} canais · ${vm.visibleLive.size} categorias", Ic.Live, Grad.Live,
                listOf(Color(0xFFFFB199), Color(0xFFFF5E7E), Color(0xFFC2185B)), Modifier.weight(1f), first,
            ) { vm.navigate(Screen.Live) }
            HomeTile(
                "Filmes", "${nf.format(lib.movies.size)} filmes · ${lib.movieCategories.size} categorias", Ic.Movies, Grad.Movies,
                listOf(Color(0xFFC9B8FF), Color(0xFF7A5CFF), Color(0xFF2B1F7A)), Modifier.weight(1f),
            ) { vm.navigate(Screen.Movies) }
            HomeTile(
                "Séries",
                if (lib.episodeCount > 0) "${nf.format(lib.series.size)} séries · ${nf.format(lib.episodeCount)} episódios"
                else "${nf.format(lib.series.size)} séries · ${lib.seriesCategories.size} categorias",
                Ic.Series, Grad.Series,
                listOf(Color(0xFFB8F2E6), Color(0xFF3CC6C0), Color(0xFF0E5E8C)), Modifier.weight(1f),
            ) { vm.navigate(Screen.Series) }
        }

        Text("Continuar assistindo", style = T.H2)
        if (vm.history.isEmpty()) {
            EmptyState("O que você assistir vai aparecer aqui para retomar de onde parou.")
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(vertical = 6.dp, horizontal = 4.dp)) {
                items(vm.history.size, key = { "$it:" + vm.history[it].id }) { i -> val h = vm.history[i]; HistoryCard(h, onClick = { vm.resumeHistory(h) }) }
            }
        }
    }
}

@Composable
private fun HomeTile(
    title: String, info: String, icon: ImageVector, iconColors: List<Color>, art: List<Color>,
    modifier: Modifier, focusRequester: FocusRequester? = null, onClick: () -> Unit,
) {
    Focusable(onClick = onClick, modifier = modifier.height(200.dp), shape = RoundedCornerShape(24.dp), focusRequester = focusRequester, focusedScale = 1.04f) { focused ->
        Box(
            Modifier.fillMaxSize()
                .background(Brush.linearGradient(art, start = Offset.Zero, end = Offset.Infinite))
                .drawBehind {
                    val c = Offset(size.width * 0.88f, size.height * 0.05f)
                    drawCircle(Brush.radialGradient(listOf(Color(0xEEFFFFFF), Color(0x55FFFFFF), Color.Transparent), center = c, radius = size.height * 0.75f), radius = size.height * 0.75f, center = c)
                }
        )
        Row(
            Modifier.align(Alignment.BottomCenter).padding(12.dp).fillMaxWidth()
                .glass(RoundedCornerShape(18.dp), fill = if (focused) Color(0xD9FFFFFF) else Color(0x8CFFFFFF))
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AppIcon(icon, iconColors, size = 40.dp)
            Column {
                Text(title, style = T.H1.copy(fontSize = 21.sp))
                Text(info, style = T.Small.copy(color = C.Ink2), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun HistoryCard(h: HistoryItem, onClick: () -> Unit) {
    Column(Modifier.width(190.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Focusable(onClick = onClick, modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f), shape = RoundedCornerShape(14.dp)) { _ ->
            PosterArt(h.image, h.title, Modifier.fillMaxSize())
            Box(Modifier.align(Alignment.Center).size(32.dp).clip(CircleShape).background(Color(0x66FFFFFF)), contentAlignment = Alignment.Center) {
                androidx.compose.material3.Icon(Ic.Play, null, tint = Color.White, modifier = Modifier.size(14.dp))
            }
            ProgressLine(h.progress, Modifier.align(Alignment.BottomStart).fillMaxWidth(), color = Color.White, track = Color(0x55000000))
        }
        Text(h.title, style = T.Title.copy(fontSize = 12.5.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (h.subtitle.isNotEmpty()) Text(h.subtitle, style = T.Small, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(2.dp))
    }
}
