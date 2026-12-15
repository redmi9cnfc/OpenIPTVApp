package com.kraftplay.openiptv

import android.app.Application
import android.content.Context
import com.kraftplay.openiptv.di.AppContainer
import com.kraftplay.openiptv.util.AppLogger

class OpenIptvApplication : Application() {

    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        AppLogger.init(this)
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
