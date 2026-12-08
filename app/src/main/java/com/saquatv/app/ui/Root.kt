package com.saquatv.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saquatv.app.AppState
import com.saquatv.app.AppViewModel
import com.saquatv.app.Screen
import com.saquatv.app.player.PlayerScreen
import com.saquatv.app.ui.components.AppIcon
import com.saquatv.app.ui.components.FocusMemory
import com.saquatv.app.ui.components.Focusable
import com.saquatv.app.ui.components.Logo
import com.saquatv.app.ui.components.SaquaButton
import com.saquatv.app.ui.screens.FavoritesScreen
import com.saquatv.app.ui.screens.HomeScreen
import com.saquatv.app.ui.screens.LiveScreen
import com.saquatv.app.ui.screens.LoadingScreen
import com.saquatv.app.ui.screens.MoviesScreen
import com.saquatv.app.ui.screens.SearchScreen
import com.saquatv.app.ui.screens.SeriesDetailScreen
import com.saquatv.app.ui.screens.SeriesScreen
import com.saquatv.app.ui.screens.SettingsScreen
import com.saquatv.app.ui.screens.SetupScreen
import com.saquatv.app.ui.theme.C
import com.saquatv.app.ui.theme.Grad
import com.saquatv.app.ui.theme.Ic
import com.saquatv.app.ui.theme.T
import com.saquatv.app.ui.theme.glass
import com.saquatv.app.ui.theme.meshBackground
import kotlinx.coroutines.delay

@Composable
fun SaquaRoot(vm: AppViewModel) {
    when (val s = vm.state) {
        AppState.Starting -> Splash()
        AppState.Setup -> SetupScreen(vm)
        AppState.Loading -> LoadingScreen(vm)
        is AppState.Failed -> ErrorScreen(vm, s.message)
        AppState.Ready -> MainShell(vm)
    }
}

@Composable
private fun Splash() {
    Box(Modifier.fillMaxSize().meshBackground(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            AppIcon(Ic.Play, listOf(Color(0xFF8B6CFF), C.Accent), size = 56.dp)
            Logo(26)
        }
    }
}

@Composable
private fun ErrorScreen(vm: AppViewModel, message: String) {
    val retry = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { retry.requestFocus() } }
    Box(Modifier.fillMaxSize().meshBackground(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.width(520.dp).glass(RoundedCornerShape(28.dp), fill = Color(0x8CFFFFFF)).padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            AppIcon(Ic.Link, Grad.Live, size = 44.dp)
            Text("Não deu para carregar a lista", style = T.H1, textAlign = TextAlign.Center)
            Text(message, style = T.Body, textAlign = TextAlign.Center)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SaquaButton("Tentar de novo", { vm.reload() }, primary = true, icon = Ic.Refresh, focusRequester = retry)
                SaquaButton("Trocar lista", { vm.openSetup() }, icon = Ic.Link)
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun MainShell(vm: AppViewModel) {
    val contentFocus = remember { FocusRequester() }
    val player = vm.player
    val screen = vm.current

    BackHandler(enabled = player == null && vm.backStack.size > 1) { vm.back() }

    // Ao abrir o player guarda o item que estava em foco; ao fechar, devolve o foco a ele.
    var hadPlayer by remember { mutableStateOf(false) }
    var savedFocus by remember { mutableStateOf<FocusRequester?>(null) }
    LaunchedEffect(player) {
        if (player != null && !hadPlayer) savedFocus = FocusMemory.last
        if (player == null && hadPlayer) {
            delay(60)
            val target = savedFocus
            val ok = target != null && runCatching { target.requestFocus() }.isSuccess
            if (!ok) runCatching { contentFocus.requestFocus() }
        }
        hadPlayer = player != null
    }

    // Margem de segurança: muitas TVs e projetores cortam as bordas da imagem (overscan).
    Box(Modifier.fillMaxSize().meshBackground()) {
    Box(Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 14.dp)) {
        val showRail = screen !is Screen.SeriesDetail
        Box(
            Modifier
                .fillMaxSize()
                .padding(start = if (showRail) 80.dp else 0.dp)
                .focusRequester(contentFocus)
                .focusGroup(),
        ) {
            when (screen) {
                Screen.Home -> HomeScreen(vm)
                Screen.Live -> LiveScreen(vm)
                Screen.Movies -> MoviesScreen(vm)
                Screen.Series -> SeriesScreen(vm)
                Screen.Favorites -> FavoritesScreen(vm)
                Screen.Search -> SearchScreen(vm)
                Screen.Settings -> SettingsScreen(vm)
                is Screen.SeriesDetail -> SeriesDetailScreen(vm, screen.key)
            }
        }
        if (showRail) NavRail(vm, screen, Modifier.align(Alignment.CenterStart).padding(vertical = 8.dp))
    }
        // O player fica fora da margem de segurança: o vídeo ocupa a tela inteira.
        if (player != null) PlayerScreen(vm, player)
    }
}

private class RailItem(val label: String, val icon: ImageVector, val colors: List<Color>, val screen: Screen)

private val railItems = listOf(
    RailItem("Início", Ic.Home, Grad.Home, Screen.Home),
    RailItem("Buscar", Ic.Search, Grad.Search, Screen.Search),
    RailItem("Ao Vivo", Ic.Live, Grad.Live, Screen.Live),
    RailItem("Filmes", Ic.Movies, Grad.Movies, Screen.Movies),
    RailItem("Séries", Ic.Series, Grad.Series, Screen.Series),
    RailItem("Favoritos", Ic.Star, Grad.Fav, Screen.Favorites),
    RailItem("Ajustes", Ic.Settings, Grad.Settings, Screen.Settings),
)

/** Menu lateral: recolhido mostra só os ícones; com foco abre por cima do conteúdo com os nomes. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun NavRail(vm: AppViewModel, screen: Screen, modifier: Modifier) {
    var expanded by remember { mutableStateOf(false) }
    val width by animateDpAsState(if (expanded) 190.dp else 64.dp, tween(180), label = "rail")
    val requesters = remember { railItems.map { FocusRequester() } }
    val activeIndex = railItems.indexOfFirst { it.screen == screen }.coerceAtLeast(0)

    Column(
        modifier
            .width(width)
            .fillMaxHeight()
            .glass(RoundedCornerShape(24.dp), fill = if (expanded) Color(0xEBFFFFFF) else C.Glass, elevation = if (expanded) 24.dp else 0.dp)
            .onFocusChanged { expanded = it.hasFocus }
            .focusProperties { enter = { requesters[activeIndex] } }
            .focusGroup()
            .padding(vertical = 18.dp, horizontal = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.fillMaxWidth().height(40.dp), contentAlignment = if (expanded) Alignment.CenterStart else Alignment.Center) {
            if (expanded) Box(Modifier.padding(start = 10.dp)) { Logo(19) }
            else Row {
                Text("s", style = T.H1.copy(fontSize = 19.sp))
                Text(".", style = T.H1.copy(fontSize = 19.sp, color = C.Accent))
            }
        }
        railItems.forEachIndexed { i, item ->
            if (i == railItems.lastIndex) Spacer(Modifier.weight(1f))
            val active = i == activeIndex
            Focusable(
                onClick = { vm.navigate(item.screen) },
                modifier = Modifier.fillMaxWidth().height(46.dp),
                shape = RoundedCornerShape(14.dp),
                background = if (active) Color(0xE6FFFFFF) else Color.Transparent,
                focusRequester = requesters[i],
                focusedScale = 1.03f,
            ) { _ ->
                Row(
                    Modifier.fillMaxSize().padding(horizontal = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AppIcon(item.icon, item.colors, size = 32.dp)
                    if (expanded) Text(
                        item.label, maxLines = 1,
                        style = T.Title.copy(fontSize = 14.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium),
                    )
                }
            }
        }
    }
}

@Composable
fun CenteredSpinner() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = C.Accent, modifier = Modifier.size(36.dp))
    }
}

@Composable
fun ScreenHeader(title: String, count: String?, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, style = T.Display.copy(fontSize = 28.sp))
        if (count != null) Text(count, style = T.Body.copy(color = C.Muted2, fontWeight = FontWeight.SemiBold), modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.weight(1f))
        trailing()
    }
}

