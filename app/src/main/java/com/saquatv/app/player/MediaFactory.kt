package com.saquatv.app.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
import com.saquatv.app.Playable
import com.saquatv.app.data.PlaylistRepository

@OptIn(UnstableApi::class)
object MediaFactory {

    /** Player ajustado para começar rápido (buffer inicial curto) e aguentar streams instáveis. */
    fun newPlayer(context: Context, live: Boolean): ExoPlayer {
        val renderers = DefaultRenderersFactory(context)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
            .setEnableDecoderFallback(true)
        val load = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ if (live) 8_000 else 15_000,
                /* maxBufferMs = */ if (live) 30_000 else 60_000,
                /* bufferForPlaybackMs = */ 1_200,
                /* bufferForPlaybackAfterRebufferMs = */ 2_500,
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()
        return ExoPlayer.Builder(context, renderers)
            .setLoadControl(load)
            .setSeekBackIncrementMs(10_000)
            .setSeekForwardIncrementMs(10_000)
            .build()
            .apply { setHandleAudioBecomingNoisy(true) }
    }

    private val extractors: DefaultExtractorsFactory by lazy {
        DefaultExtractorsFactory()
            .setTsExtractorFlags(DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES or DefaultTsPayloadReaderFactory.FLAG_DETECT_ACCESS_UNITS)
            .setConstantBitrateSeekingEnabled(true)
    }

    /** Monta a fonte de mídia com o User-Agent/Referer pedidos pela lista. [forceHls] é usado na 2ª tentativa. */
    fun source(context: Context, p: Playable, forceHls: Boolean = false): MediaSource {
        val ds = OkHttpDataSource.Factory(PlaylistRepository.http)
            .setUserAgent(p.userAgent.ifBlank { PlaylistRepository.USER_AGENT })
        if (p.referrer.isNotBlank()) ds.setDefaultRequestProperties(mapOf("Referer" to p.referrer))

        val lower = p.url.lowercase().substringBefore('?')
        val builder = MediaItem.Builder().setUri(p.url).setMediaId(p.id)
        if (forceHls || lower.endsWith(".m3u8") || lower.endsWith(".m3u")) builder.setMimeType(MimeTypes.APPLICATION_M3U8)
        return DefaultMediaSourceFactory(ds, extractors).createMediaSource(builder.build())
    }
}
