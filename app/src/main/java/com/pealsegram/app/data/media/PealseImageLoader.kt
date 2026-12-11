package com.pealsegram.app.data.media

import android.content.Context
import coil.ImageLoader
import coil.decode.VideoFrameDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache

/**
 * Coil image pipeline used by the whole app. Telegram media is stored as local
 * files after TDLib downloads it, so a memory + disk cache avoids re-decoding
 * large photos when the user scrolls the chat back and forth.
 *
 * The disk cache lives in the app cache directory and is therefore excluded
 * from backups and can be wiped together with the rest of the media cache.
 */
object PealseImageLoader {

    @Volatile
    private var cached: ImageLoader? = null

    fun get(context: Context): ImageLoader = cached ?: synchronized(this) {
        cached ?: build(context.applicationContext).also { cached = it }
    }

    fun clear(context: Context) {
        runCatching { get(context).memoryCache?.clear() }
        runCatching { get(context).diskCache?.clear() }
    }

    private fun build(context: Context): ImageLoader = ImageLoader.Builder(context)
        .components { add(VideoFrameDecoder.Factory()) }
        .memoryCache {
            MemoryCache.Builder(context)
                .maxSizePercent(0.15)
                .build()
        }
        .diskCache {
            DiskCache.Builder()
                .directory(context.cacheDir.resolve("pealsegram_images"))
                .maxSizeBytes(256L * 1024 * 1024)
                .build()
        }
        .crossfade(180)
        .respectCacheHeaders(false)
        .build()
}
