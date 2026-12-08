package com.saquatv.app.player

import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.saquatv.app.AppViewModel
import com.saquatv.app.PlayRequest
import com.saquatv.app.Playable
import com.saquatv.app.ui.components.AppIcon
import com.saquatv.app.ui.components.ChannelLogo
import com.saquatv.app.ui.components.FitText
import com.saquatv.app.ui.components.Focusable
import com.saquatv.app.ui.components.KeyHint
import com.saquatv.app.ui.components.LiveBadge
import com.saquatv.app.ui.components.trapFocus
import com.saquatv.app.ui.screens.ClockText
import com.saquatv.app.ui.screens.formatTime
import com.saquatv.app.ui.screens.hhmm
import com.saquatv.app.ui.theme.Grad
import com.saquatv.app.ui.theme.Ic
import com.saquatv.app.ui.theme.T
import com.saquatv.app.ui.theme.glass
import kotlinx.coroutines.delay
import com.saquatv.app.ui.theme.C as Col

private val DIGITS = mapOf(
    Key.Zero to 0, Key.One to 1, Key.Two to 2, Key.Three to 3, Key.Four to 4,
    Key.Five to 5, Key.Six to 6, Key.Seven to 7, Key.Eight to 8, Key.Nine to 9,
    Key.NumPad0 to 0, Key.NumPad1 to 1, Key.NumPad2 to 2, Key.NumPad3 to 3, Key.NumPad4 to 4,
    Key.NumPad5 to 5, Key.NumPad6 to 6, Key.NumPad7 to 7, Key.NumPad8 to 8, Key.NumPad9 to 9,
)

private val RESIZE_MODES = listOf(
    AspectRatioFrameLayout.RESIZE_MODE_FIT to "Ajustar",
    AspectRatioFrameLayout.RESIZE_MODE_ZOOM to "Preencher",
    AspectRatioFrameLayout.RESIZE_MODE_FILL to "Esticar",
)

private class TrackOption(val label: String, val type: Int, val action: (Player) -> Unit, val selected: Boolean)

/**
 * Player em tela cheia.
 * Ao vivo: ▲▼ (ou CH+/CH−) troca de canal, OK abre a lista, números vão direto ao canal.
 * Filmes/séries: OK pausa, ◀▶ volta/avança 10 s (segurando acelera), próximo episódio automático.
 * Menu (ou Info) abre áudio, legendas e formato da tela.
 */
@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(vm: AppViewModel, request: PlayRequest) {
    val ctx = LocalContext.current
    val items = request.items
    val live = request.live
    val player = remember(request) { MediaFactory.newPlayer(ctx, live) }

    var index by remember(request) { mutableIntStateOf(request.index.coerceIn(0, items.lastIndex)) }
    var firstLoad by remember(request) { mutableStateOf(true) }
    var triedHls by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var buffering by remember { mutableStateOf(true) }
    var playing by remember { mutableStateOf(false) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var overlayToken by remember { mutableIntStateOf(1) }
    var overlay by remember { mutableStateOf(true) }
    var listOpen by remember { mutableStateOf(false) }
    var tracksOpen by remember { mutableStateOf(false) }
    var typed by remember { mutableStateOf("") }
    var resizeIdx by remember { mutableIntStateOf(0) }
    var videoInfo by remember { mutableStateOf("") }
    val rootFocus = remember { FocusRequester() }

    val current: Playable = items[index]
    val currentState = rememberUpdatedState(current)

    fun showOverlay() { overlay = true; overlayToken++ }
    fun saveProgress() {
        if (!live) vm.recordProgress(currentState.value, player.currentPosition, player.duration.takeIf { it > 0 } ?: 0)
        else vm.recordProgress(currentState.value, 0, 0)
    }
    fun close() { saveProgress(); vm.closePlayer() }
    fun goTo(i: Int) {
        if (items.isEmpty()) return
        saveProgress()
        index = ((i % items.size) + items.size) % items.size
        showOverlay()
    }

    // ---------------------------------------------------------------- ciclo de vida do player
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                buffering = state == Player.STATE_BUFFERING || state == Player.STATE_IDLE
                if (state == Player.STATE_READY) error = null
                if (state == Player.STATE_ENDED && !live) {
                    vm.recordProgress(currentState.value, player.duration, player.duration)
                    if (index < items.lastIndex) { index += 1; showOverlay() } else vm.closePlayer()
                }
            }
            override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }
            override fun onPlayerError(e: PlaybackException) {
                if (!triedHls) {
                    triedHls = true
                    player.setMediaSource(MediaFactory.source(ctx, currentState.value, forceHls = true))
                    player.prepare()
                    player.playWhenReady = true
                } else {
                    error = when (e.errorCode) {
                        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> "O servidor recusou este conteúdo (erro HTTP)."
                        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> "Sem conexão com o servidor."
                        PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
                        PlaybackException.ERROR_CODE_DECODER_INIT_FAILED -> "Formato não suportado por esta TV."
                        else -> "Não foi possível reproduzir agora."
                    }
                    showOverlay()
                }
            }
            override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
                videoInfo = if (videoSize.height > 0) "${videoSize.height}p" else ""
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    // Troca de item: na troca rápida de canal espera um instante para não abrir vários streams.
    LaunchedEffect(index) {
        if (!firstLoad && live) delay(300)
        triedHls = false
        error = null
        player.setMediaSource(MediaFactory.source(ctx, items[index]))
        player.prepare()
        if (firstLoad && request.startPosition > 0) player.seekTo(request.startPosition)
        else if (!live && !firstLoad) {
            val resume = vm.resumePositionFor(items[index].url)
            if (resume > 0) player.seekTo(resume)
        }
        player.playWhenReady = true
        firstLoad = false
    }

    LaunchedEffect(player) {
        var tick = 0
        while (true) {
            position = player.currentPosition
            duration = player.duration.takeIf { it > 0 } ?: 0
            if (!live && ++tick % 20 == 0) saveProgress()
            delay(500)
        }
    }
    LaunchedEffect(overlayToken) {
        delay(if (live) 4_500 else 5_000)
        if (playing || live) overlay = false
    }
    LaunchedEffect(typed) {
        if (typed.isEmpty()) return@LaunchedEffect
        delay(1_400)
        val n = typed.toIntOrNull()
        val target = items.indexOfFirst { it.channel?.number == n }
        typed = ""
        if (target >= 0) goTo(target)
    }
    LaunchedEffect(listOpen, tracksOpen) {
        if (!listOpen && !tracksOpen) runCatching { rootFocus.requestFocus() }
    }

    BackHandler {
        when {
            tracksOpen -> tracksOpen = false
            listOpen -> listOpen = false
            else -> close()
        }
    }

    val keyHandler: (androidx.compose.ui.input.key.KeyEvent) -> Boolean = handler@{ ev ->
        if (listOpen || tracksOpen) return@handler false
        if (ev.type != KeyEventType.KeyDown) return@handler false
        val k = ev.key
        DIGITS[k]?.let { d ->
            if (live) { typed = (typed + d).take(4); showOverlay(); return@handler true }
        }
        when (k) {
            Key.Menu, Key.Info, Key.MediaAudioTrack -> { tracksOpen = true; true }
            Key.MediaPlayPause -> { if (player.isPlaying) player.pause() else player.play(); showOverlay(); true }
            Key.MediaPlay -> { player.play(); showOverlay(); true }
            Key.MediaPause -> { player.pause(); showOverlay(); true }
            Key.ChannelUp, Key.MediaNext -> { if (live || index < items.lastIndex) goTo(index + 1); true }
            Key.ChannelDown, Key.MediaPrevious -> { if (live || index > 0) goTo(index - 1); true }
            Key.DirectionUp -> { if (live) goTo(index - 1) else showOverlay(); true }
            Key.DirectionDown -> { if (live) goTo(index + 1) else showOverlay(); true }
            Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                if (live) listOpen = true
                else { if (player.isPlaying) player.pause() else player.play(); showOverlay() }
                true
            }
            Key.DirectionLeft, Key.MediaRewind -> {
                if (!live) {
                    val step = if (ev.nativeKeyEvent.repeatCount > 6) 60_000L else if (ev.nativeKeyEvent.repeatCount > 2) 30_000L else 10_000L
                    player.seekTo((player.currentPosition - step).coerceAtLeast(0))
                }
                showOverlay(); true
            }
            Key.DirectionRight, Key.MediaFastForward -> {
                if (!live) {
                    val step = if (ev.nativeKeyEvent.repeatCount > 6) 60_000L else if (ev.nativeKeyEvent.repeatCount > 2) 30_000L else 10_000L
                    val max = player.duration.takeIf { it > 0 } ?: Long.MAX_VALUE
                    player.seekTo((player.currentPosition + step).coerceAtMost(max - 1_000))
                }
                showOverlay(); true
            }
            else -> false
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocus)
            .onKeyEvent(keyHandler)
            .focusable(),
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { c ->
                PlayerView(c).apply {
                    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    useController = false
                    keepScreenOn = true
                    isFocusable = false
                    isFocusableInTouchMode = false
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    this.player = player
                }
            },
            update = { it.resizeMode = RESIZE_MODES[resizeIdx].first },
        )

        if (buffering && error == null) {
            CircularProgressIndicator(color = Color.White, strokeWidth = 4.dp, modifier = Modifier.align(Alignment.Center).size(44.dp))
        }
        if (!live && !playing && !buffering && error == null) {
            Box(
                Modifier.align(Alignment.Center).size(78.dp).clip(CircleShape).background(Color(0x59FFFFFF)),
                contentAlignment = Alignment.Center,
            ) { Icon(Ic.Pause, null, tint = Color.White, modifier = Modifier.size(32.dp)) }
        }
        error?.let { msg ->
            Column(
                Modifier.align(Alignment.Center).width(420.dp).glass(RoundedCornerShape(24.dp), fill = Color(0xD9FFFFFF)).padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppIcon(Ic.Live, Grad.Live, size = 40.dp)
                Text(msg, style = T.H2, textAlign = TextAlign.Center)
                Text(
                    if (live) "Use ▲▼ para ir a outro canal ou Voltar para sair." else "Aperte Voltar para sair.",
                    style = T.Body, textAlign = TextAlign.Center,
                )
            }
        }

        if (typed.isNotEmpty()) {
            Text(
                typed, style = T.Display.copy(fontSize = 44.sp),
                modifier = Modifier.align(Alignment.TopEnd).padding(28.dp).glass(RoundedCornerShape(20.dp), fill = Color(0xD9FFFFFF)).padding(horizontal = 22.dp, vertical = 8.dp),
            )
        }

        AnimatedVisibility(overlay && !listOpen, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(260.dp).background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x99000000)))))
                Row(Modifier.align(Alignment.TopEnd).padding(horizontal = 40.dp, vertical = 26.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (live) LiveBadge()
                    ClockText()
                }
                if (live) {
                    ZapList(items, index, Modifier.align(Alignment.TopStart).padding(horizontal = 40.dp, vertical = 26.dp))
                    LiveInfo(vm, current, videoInfo, Modifier.align(Alignment.BottomCenter).padding(horizontal = 40.dp, vertical = 26.dp))
                } else {
                    VodInfo(current, position, duration, playing, index < items.lastIndex, Modifier.align(Alignment.BottomCenter).padding(horizontal = 40.dp, vertical = 26.dp))
                }
            }
        }

        if (listOpen) {
            ChannelListPanel(items, index, onPick = { i -> listOpen = false; if (i != index) goTo(i) else showOverlay() })
        }
        if (tracksOpen) {
            TracksPanel(
                player = player,
                resizeLabel = RESIZE_MODES[resizeIdx].second,
                onResize = { resizeIdx = (resizeIdx + 1) % RESIZE_MODES.size },
                onClose = { tracksOpen = false },
            )
        }
    }
}

// ---------------------------------------------------------------- peças do overlay

@Composable
private fun ZapList(items: List<Playable>, index: Int, modifier: Modifier) {
    Column(
        modifier.width(270.dp).glass(RoundedCornerShape(22.dp), fill = Color(0x8CFFFFFF)).padding(7.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        for (off in -2..2) {
            if (items.size < 2 && off != 0) continue
            val i = ((index + off) % items.size + items.size) % items.size
            val p = items[i]
            val ch = p.channel
            Row(
                Modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(14.dp))
                    .background(if (off == 0) Color(0xF2FFFFFF) else Color.Transparent)
                    .padding(horizontal = 9.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text((ch?.number ?: (i + 1)).toString(), style = T.Small.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.width(30.dp))
                ChannelLogo(p.image, p.title, 32.dp, 26.dp)
                Text(
                    p.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = T.Title.copy(fontSize = 12.5.sp, color = if (off == 0) Col.Ink else Col.Ink2),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun LiveInfo(vm: AppViewModel, p: Playable, videoInfo: String, modifier: Modifier) {
    val ch = p.channel
    val (now, next) = if (ch != null) vm.guide.nowAndNext(ch) else (null to emptyList())
    Column(
        modifier.fillMaxWidth().glass(RoundedCornerShape(26.dp), fill = Color(0xA6FFFFFF)).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            ChannelLogo(p.image, p.title, 70.dp, 56.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(p.subtitle.let { "${it.substringBefore(" · ")} · ${p.title}" }, style = T.Small.copy(color = Col.Accent, fontWeight = FontWeight.Bold), maxLines = 1)
                Text(now?.title ?: p.title, style = T.Display.copy(fontSize = 22.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (next.isNotEmpty()) {
                Column(
                    Modifier.glass(RoundedCornerShape(14.dp), fill = Color(0x99FFFFFF)).padding(horizontal = 12.dp, vertical = 7.dp),
                    horizontalAlignment = Alignment.End,
                ) {
                    Text("A seguir · ${hhmm(next[0].start)}", style = T.Small)
                    Text(next[0].title, style = T.Title, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(220.dp), textAlign = TextAlign.End)
                }
            }
        }
        if (now != null) {
            val total = (now.stop - now.start).coerceAtLeast(1)
            val frac = ((System.currentTimeMillis() - now.start).toFloat() / total).coerceIn(0f, 1f)
            ProgressRow(hhmm(now.start), hhmm(now.stop), frac)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            KeyHint("▲▼", "trocar canal")
            KeyHint("OK", "lista")
            KeyHint("0–9", "número do canal")
            KeyHint("Menu", "áudio e legendas")
            KeyHint("Voltar", "sair")
            Spacer(Modifier.weight(1f))
            if (videoInfo.isNotEmpty()) Text(videoInfo, style = T.Small.copy(fontWeight = FontWeight.SemiBold))
        }
    }
}

@Composable
private fun VodInfo(p: Playable, position: Long, duration: Long, playing: Boolean, hasNext: Boolean, modifier: Modifier) {
    Column(
        modifier.fillMaxWidth().glass(RoundedCornerShape(26.dp), fill = Color(0xA6FFFFFF)).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(Col.Accent), contentAlignment = Alignment.Center) {
                Icon(if (playing) Ic.Pause else Ic.Play, null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(p.title, style = T.Display.copy(fontSize = 22.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (p.subtitle.isNotEmpty()) Text(p.subtitle, style = T.Small.copy(color = Col.Ink2), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        ProgressRow(formatTime(position), if (duration > 0) formatTime(duration) else "--:--", if (duration > 0) position.toFloat() / duration else 0f)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            KeyHint("OK", if (playing) "pausar" else "continuar")
            KeyHint("◀▶", "10 s (segure para acelerar)")
            if (hasNext) KeyHint("CH+ / ⏭", "próximo episódio")
            KeyHint("Menu", "áudio e legendas")
            KeyHint("Voltar", "sair")
        }
    }
}

@Composable
private fun ProgressRow(start: String, end: String, fraction: Float) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(start, style = T.Small.copy(fontWeight = FontWeight.SemiBold))
        Box(Modifier.weight(1f).height(6.dp).clip(CircleShape).background(Color(0x1F141826))) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceIn(0f, 1f)).clip(CircleShape).background(Brush.horizontalGradient(listOf(Color(0xFF8B6CFF), Col.Accent))))
        }
        Text(end, style = T.Small.copy(fontWeight = FontWeight.SemiBold))
    }
}

@Composable
private fun ChannelListPanel(items: List<Playable>, index: Int, onPick: (Int) -> Unit) {
    val state = rememberLazyListState(initialFirstVisibleItemIndex = (index - 4).coerceAtLeast(0))
    val currentFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(30); runCatching { currentFocus.requestFocus() } }
    Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Color(0x99000000), Color.Transparent)))) {
        Column(
            Modifier.padding(horizontal = 36.dp, vertical = 22.dp).width(400.dp).fillMaxHeight()
                .glass(RoundedCornerShape(26.dp), fill = Color(0xD9FFFFFF)).padding(10.dp).trapFocus(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("CANAIS", style = T.Label, modifier = Modifier.padding(start = 8.dp, top = 6.dp))
            LazyColumn(state = state, verticalArrangement = Arrangement.spacedBy(4.dp), contentPadding = PaddingValues(4.dp)) {
                items(items.size, key = { "$it:" + items[it].id }) { i ->
                    val p = items[i]
                    Focusable(
                        onClick = { onPick(i) },
                        modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(13.dp),
                        background = if (i == index) Color(0x1F5B4BFF) else Color.Transparent, focusedBackground = Color.White,
                        focusRequester = if (i == index) currentFocus else null, focusedScale = 1.02f,
                    ) { focused ->
                        Row(Modifier.fillMaxSize().padding(horizontal = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text((p.channel?.number ?: (i + 1)).toString(), style = T.Small.copy(fontWeight = FontWeight.Bold), modifier = Modifier.width(34.dp))
                            ChannelLogo(p.image, p.title, 40.dp, 32.dp)
                            FitText(p.title, focused, T.Title.copy(fontSize = 15.sp), modifier = Modifier.weight(1f))
                            if (i == index) Text("AGORA", style = T.Label.copy(color = Col.Accent, fontSize = 9.5.sp))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun TracksPanel(player: Player, resizeLabel: String, onResize: () -> Unit, onClose: () -> Unit) {
    var version by remember { mutableIntStateOf(0) }
    val options = remember(version) { buildTrackOptions(player) }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(30); runCatching { first.requestFocus() } }

    Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Color.Transparent, Color(0x99000000))))) {
        Column(
            Modifier.align(Alignment.CenterEnd).padding(20.dp).width(330.dp)
                .glass(RoundedCornerShape(26.dp), fill = Color(0xE6FFFFFF)).padding(14.dp).trapFocus(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("TELA", style = T.Label, modifier = Modifier.padding(start = 6.dp))
            OptionRow("Formato: $resizeLabel", false, first) { onResize() }
            val audio = options.filter { it.type == C.TRACK_TYPE_AUDIO }
            if (audio.isNotEmpty()) {
                Text("ÁUDIO", style = T.Label, modifier = Modifier.padding(start = 6.dp, top = 8.dp))
                audio.forEach { o -> OptionRow(o.label, o.selected) { o.action(player); version++ } }
            }
            val text = options.filter { it.type == C.TRACK_TYPE_TEXT }
            Text("LEGENDAS", style = T.Label, modifier = Modifier.padding(start = 6.dp, top = 8.dp))
            if (text.isEmpty()) Text("Este conteúdo não tem legendas.", style = T.Small, modifier = Modifier.padding(start = 6.dp))
            text.forEach { o -> OptionRow(o.label, o.selected) { o.action(player); version++ } }
            Spacer(Modifier.height(4.dp))
            OptionRow("Fechar", false) { onClose() }
        }
    }
}

@Composable
private fun OptionRow(label: String, selected: Boolean, focusRequester: FocusRequester? = null, onClick: () -> Unit) {
    Focusable(
        onClick = onClick, modifier = Modifier.fillMaxWidth().height(38.dp), shape = RoundedCornerShape(12.dp),
        background = if (selected) Col.Ink else Color(0x80FFFFFF), focusedBackground = if (selected) Col.Ink else Color.White,
        focusRequester = focusRequester, focusedScale = 1.02f,
    ) { _ ->
        Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = T.Title.copy(fontSize = 12.5.sp, color = if (selected) Color.White else Col.Ink), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (selected) Icon(Ic.Check, null, tint = Color.White, modifier = Modifier.size(14.dp).offset(x = 2.dp))
        }
    }
}

@OptIn(UnstableApi::class)
private fun buildTrackOptions(player: Player): List<TrackOption> {
    val out = ArrayList<TrackOption>()
    val textDisabled = player.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT)
    var anyTextSelected = false
    for (group in player.currentTracks.groups) {
        val type = group.type
        if (type != C.TRACK_TYPE_AUDIO && type != C.TRACK_TYPE_TEXT) continue
        for (i in 0 until group.length) {
            if (!group.isTrackSupported(i)) continue
            val f = group.getTrackFormat(i)
            val lang = f.language?.let { java.util.Locale(it).getDisplayLanguage(java.util.Locale("pt", "BR")).replaceFirstChar { c -> c.uppercase() } }
            val label = listOfNotNull(f.label, lang, f.channelCount.takeIf { it > 0 && type == C.TRACK_TYPE_AUDIO }?.let { if (it >= 6) "5.1" else if (it == 2) "Estéreo" else null })
                .distinct().joinToString(" · ").ifEmpty { if (type == C.TRACK_TYPE_AUDIO) "Faixa ${i + 1}" else "Legenda ${i + 1}" }
            val selected = group.isTrackSelected(i) && !(type == C.TRACK_TYPE_TEXT && textDisabled)
            if (type == C.TRACK_TYPE_TEXT && selected) anyTextSelected = true
            val mediaGroup = group.mediaTrackGroup
            out += TrackOption(label, type, { p ->
                p.trackSelectionParameters = p.trackSelectionParameters.buildUpon()
                    .setTrackTypeDisabled(type, false)
                    .setOverrideForType(TrackSelectionOverride(mediaGroup, i))
                    .build()
            }, selected)
        }
    }
    if (out.any { it.type == C.TRACK_TYPE_TEXT }) {
        out += TrackOption("Desligar legendas", C.TRACK_TYPE_TEXT, { p ->
            p.trackSelectionParameters = p.trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build()
        }, textDisabled || !anyTextSelected)
    }
    return out
}
