package com.sakib.mymoviehouse

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.sakib.mymoviehouse.data.local.PrefsStore

/**
 * Application entry point initializing SharedPreferences store and Coil image memory+disk cache.
 */
class MyMovieHouseApplication : Application(), ImageLoaderFactory {

    override fun onCreate() {
        super.onCreate()
        PrefsStore.init(this)
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("coil_poster_cache"))
                    .maxSizeBytes(120L * 1024L * 1024L)
                    .build()
            }
            .crossfade(true)
            .build()
    }
}
