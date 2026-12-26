package com.kraftplay.openiptv.di

import android.content.Context
import android.content.SharedPreferences
import com.kraftplay.openiptv.data.ChannelRepository
import com.kraftplay.openiptv.data.EpgDatabase
import com.kraftplay.openiptv.data.EpgRepository
import com.kraftplay.openiptv.data.PlaylistRepository
import com.kraftplay.openiptv.data.SettingsRepository
import com.kraftplay.openiptv.domain.usecase.FilterChannelsUseCase
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * Manual dependency injection container shared across the Application, ViewModels, and Services.
 * Reuses a single [OkHttpClient], [EpgDatabase], and [SharedPreferences] instance everywhere.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Separate OkHttpClient sharing the same connection pool and dispatcher as [okHttpClient],
     * tuned with shorter timeouts for live stream playback and faster fallback on dead channels.
     */
    val streamOkHttpClient: OkHttpClient by lazy {
        okHttpClient.newBuilder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    val sharedPreferences: SharedPreferences by lazy {
        appContext.getSharedPreferences("iptv_prefs", Context.MODE_PRIVATE)
    }

    val epgDatabase: EpgDatabase by lazy {
        EpgDatabase.getDatabase(appContext)
    }

    val settingsRepository: SettingsRepository by lazy {
        SettingsRepository(sharedPreferences)
    }

    val epgRepository: EpgRepository by lazy {
        EpgRepository(
            context = appContext,
            epgDao = epgDatabase.epgDao(),
            client = okHttpClient,
            database = epgDatabase
        )
    }

    val playlistRepository: PlaylistRepository by lazy {
        PlaylistRepository(
            context = appContext,
            settingsRepository = settingsRepository,
            client = okHttpClient
        )
    }

    val channelRepository: ChannelRepository by lazy {
        ChannelRepository(
            context = appContext,
            channelDao = epgDatabase.channelDao(),
            settingsRepository = settingsRepository
        )
    }

    val filterChannelsUseCase: FilterChannelsUseCase by lazy {
        FilterChannelsUseCase()
    }
}
