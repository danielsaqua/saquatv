package com.saquatv.app.player

import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.saquatv.app.Playable

/** Prévia pequena do canal em foco (só toca quando [active]; pausa quando o player cheio abre). */
@OptIn(UnstableApi::class)
@Composable
fun PreviewVideo(playable: Playable?, active: Boolean, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val player = remember { MediaFactory.newPlayer(ctx, live = true) }
    DisposableEffect(Unit) { onDispose { player.release() } }

    LaunchedEffect(playable?.url, active) {
        if (!active || playable == null) {
            player.stop()
            player.clearMediaItems()
        } else {
            player.setMediaSource(MediaFactory.source(ctx, playable))
            player.prepare()
            player.playWhenReady = true
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { c ->
            PlayerView(c).apply {
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                useController = false
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                isFocusable = false
                isFocusableInTouchMode = false
                this.player = player
            }
        },
    )
}
