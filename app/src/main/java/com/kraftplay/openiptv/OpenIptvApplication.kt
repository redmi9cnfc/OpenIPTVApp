package com.kraftplay.openiptv

import android.app.Application
import android.content.Context
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.kraftplay.openiptv.di.AppContainer
import com.kraftplay.openiptv.util.AppLogger

class OpenIptvApplication : Application(), ImageLoaderFactory {

    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        AppLogger.init(this)
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .okHttpClient { container.streamOkHttpClient }
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.15)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(50L * 1024L * 1024L)
                    .build()
            }
            .allowRgb565(true)
            .crossfade(false)
            .build()
    }

    companion object {
        @Volatile
        private var fallbackContainer: AppContainer? = null

        fun container(context: Context): AppContainer {
            val app = context.applicationContext
            if (app is OpenIptvApplication) {
                return app.container
            }
            return fallbackContainer ?: synchronized(this) {
                fallbackContainer ?: AppContainer(app).also { fallbackContainer = it }
            }
        }
    }
}
