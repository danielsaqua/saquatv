package com.saquatv.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.saquatv.app.data.PlaylistRepository

class SaquaApp : Application(), ImageLoaderFactory {

    /** Cache de imagens agressivo: capas e logos aparecem na hora ao rolar as listas. */
    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .okHttpClient {
                PlaylistRepository.http.newBuilder()
                    .addInterceptor { chain ->
                        chain.proceed(chain.request().newBuilder().header("User-Agent", PlaylistRepository.USER_AGENT).build())
                    }
                    .build()
            }
            .memoryCache { MemoryCache.Builder(this).maxSizePercent(0.20).build() }
            .diskCache { DiskCache.Builder().directory(cacheDir.resolve("images")).maxSizeBytes(300L * 1024 * 1024).build() }
            .respectCacheHeaders(false)
            .allowRgb565(true)
            .crossfade(150)
            .build()
}
