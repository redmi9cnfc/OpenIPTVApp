package com.kraftplay.openiptv.service

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.kraftplay.openiptv.OpenIptvApplication
import com.kraftplay.openiptv.model.IptvChannel

@OptIn(UnstableApi::class)
object SharedPlayerManager {

    @Volatile
    private var player: ExoPlayer? = null
    private var currentBufferingLevel: String = "Standard"
    private var currentDecoderSetting: String = "Auto"
    private var currentUserAgent: String = ""

    @JvmOverloads
    @Synchronized
    fun getOrCreatePlayer(
        context: Context,
        bufferingLevel: String = currentBufferingLevel,
        customUserAgentOverride: String? = null
    ): ExoPlayer {
        val appContext = context.applicationContext
        val container = OpenIptvApplication.container(appContext)
        val settingsRepo = container.settingsRepository
        val decoderSetting = settingsRepo.getString("hardware_decoder", "Auto")

        val useDefaultUa = settingsRepo.getBoolean("use_default_user_agent", true)
        val globalCustomUa = settingsRepo.getString("custom_user_agent", "").takeIf { it.isNotBlank() }
        val userAgentSetting = customUserAgentOverride?.takeIf { it.isNotBlank() }
            ?: if (useDefaultUa || globalCustomUa.isNullOrBlank()) "VLC/3.0.18 LibVLC/3.0.18" else globalCustomUa

        val existing = player
        if (existing != null &&
            currentDecoderSetting == decoderSetting &&
            currentBufferingLevel == bufferingLevel &&
            currentUserAgent == userAgentSetting
        ) {
            return existing
        } else if (existing != null) {
            runCatching { existing.release() }
            player = null
        }

        currentDecoderSetting = decoderSetting
        currentBufferingLevel = bufferingLevel
        currentUserAgent = userAgentSetting

        val renderersFactory = DefaultRenderersFactory(appContext).apply {
            when (decoderSetting) {
                "Hardware" -> {
                    setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF)
                    setEnableDecoderFallback(false)
                }
                "Software" -> {
                    setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
                    setEnableDecoderFallback(true)
                }
                else -> { // "Auto"
                    setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
                    setEnableDecoderFallback(true)
                }
            }
        }

        val (minBuffer, maxBuffer) = when (bufferingLevel) {
            "Low" -> 15_000 to 30_000
            "High" -> 50_000 to 120_000
            else -> 30_000 to 60_000
        }

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(minBuffer, maxBuffer, 1500, 3000)
            .build()

        // Reuse the application-wide OkHttpClient connection pool with shorter live-stream timeouts.
        val httpDataSourceFactory = OkHttpDataSource.Factory(container.streamOkHttpClient)
            .setUserAgent(userAgentSetting)

        val mediaSourceFactory = DefaultMediaSourceFactory(appContext)
            .setDataSourceFactory(httpDataSourceFactory)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        return ExoPlayer.Builder(appContext, renderersFactory)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(mediaSourceFactory)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .build().also { created ->
                player = created
            }
    }

    /** Запускает поток в общем плеере с передачей очереди и метаданных в OpenIPTV Audio */
    fun playStream(
        context: Context,
        streamUrl: String,
        channel: IptvChannel?,
        allChannels: List<IptvChannel>,
        bufferingLevel: String = "Standard",
        customUserAgentOverride: String? = null
    ) {
        val appContext = context.applicationContext
        ensureServiceRunning(appContext)
        val exo = getOrCreatePlayer(appContext, bufferingLevel, customUserAgentOverride)

        // Если этот же канал уже играет (например, вернулись в OpenAUTO из навигатора) — не перезапускаем поток
        if (exo.currentMediaItem?.mediaId == streamUrl && (exo.isPlaying || exo.playbackState == ExoPlayer.STATE_BUFFERING)) {
            return
        }

        if (allChannels.isNotEmpty()) {
            val targetIdx = allChannels.indexOfFirst { it.url == streamUrl }
            if (targetIdx >= 0) {
                val windowStart = (targetIdx - 25).coerceAtLeast(0)
                val windowEnd = (targetIdx + 26).coerceAtMost(allChannels.size)
                val windowedChannels = allChannels.subList(windowStart, windowEnd)
                val queue = windowedChannels.map { buildMediaItem(it.url, it) }
                val startIndex = (targetIdx - windowStart).coerceAtLeast(0)
                exo.setMediaItems(queue, startIndex, C.TIME_UNSET)
            } else {
                exo.setMediaItem(buildMediaItem(streamUrl, channel))
            }
        } else {
            exo.setMediaItem(buildMediaItem(streamUrl, channel))
        }

        exo.prepare()
        exo.playWhenReady = true
    }

    fun buildMediaItem(url: String, channel: IptvChannel?): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(channel?.name ?: "OpenIPTV")
            .setArtist(channel?.category ?: "OpenIPTV Live")
            .setSubtitle(channel?.tvgName ?: channel?.category)
            .setArtworkUri(channel?.logoUrl?.takeIf { it.isNotBlank() }?.let { Uri.parse(it) })
            .setIsBrowsable(false)
            .setIsPlayable(true)
            .setMediaType(MediaMetadata.MEDIA_TYPE_RADIO_STATION)
            .build()

        return MediaItem.Builder()
            .setMediaId(url)
            .setUri(url)
            .setMediaMetadata(metadata)
            .build()
    }

    fun ensureServiceRunning(context: Context) {
        val intent = Intent(context, PlaybackService::class.java)
        runCatching {
            context.startService(intent)
        }
    }

    fun findFallbackStreamUrl(currentUrl: String, channel: IptvChannel?, allChannels: List<IptvChannel>): String? {
        if (allChannels.isEmpty()) return null
        val cleanCurrent = currentUrl.trim().lowercase()
        val targetName = channel?.name?.trim()?.lowercase() ?: ""
        val targetTvg = channel?.tvgName?.trim()?.lowercase() ?: ""
        val targetEpg = channel?.epgId?.trim()?.lowercase() ?: ""

        val matches = allChannels.filter { item ->
            val itemUrl = item.url.trim().lowercase()
            itemUrl != cleanCurrent && (
                (targetName.isNotEmpty() && item.name.trim().lowercase() == targetName) ||
                (targetTvg.isNotEmpty() && !item.tvgName.isNullOrBlank() && item.tvgName.trim().lowercase() == targetTvg) ||
                (targetEpg.isNotEmpty() && !item.epgId.isNullOrBlank() && item.epgId.trim().lowercase() == targetEpg)
            )
        }
        return matches.firstOrNull()?.url
    }

    @Synchronized
    fun stopPlayback() {
        player?.let { exo ->
            runCatching {
                exo.stop()
                exo.clearMediaItems()
            }
        }
    }

    @Synchronized
    fun releasePlayer() {
        runCatching { player?.release() }
        player = null
    }

    /**
     * Lightweight standalone ExoPlayer for the MainScreen preview side panel.
     * Does not take audio focus so muted previews never interrupt AudioMiniPlayer playback.
     */
    fun createPreviewPlayer(
        context: Context,
        bufferingLevel: String = currentBufferingLevel,
        customUserAgentOverride: String? = null
    ): ExoPlayer {
        val appContext = context.applicationContext
        val container = OpenIptvApplication.container(appContext)
        val settingsRepo = container.settingsRepository
        val decoderSetting = settingsRepo.getString("hardware_decoder", "Auto")

        val useDefaultUa = settingsRepo.getBoolean("use_default_user_agent", true)
        val globalCustomUa = settingsRepo.getString("custom_user_agent", "").takeIf { it.isNotBlank() }
        val userAgentSetting = customUserAgentOverride?.takeIf { it.isNotBlank() }
            ?: if (useDefaultUa || globalCustomUa.isNullOrBlank()) "VLC/3.0.18 LibVLC/3.0.18" else globalCustomUa

        val renderersFactory = DefaultRenderersFactory(appContext).apply {
            when (decoderSetting) {
                "Hardware" -> {
                    setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF)
                    setEnableDecoderFallback(false)
                }
                "Software" -> {
                    setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
                    setEnableDecoderFallback(true)
                }
                else -> {
                    setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
                    setEnableDecoderFallback(true)
                }
            }
        }

        val (minBuffer, maxBuffer) = when (bufferingLevel) {
            "Low" -> 8_000 to 20_000
            "High" -> 25_000 to 60_000
            else -> 12_000 to 30_000
        }

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(minBuffer, maxBuffer, 1000, 2000)
            .build()

        val httpDataSourceFactory = OkHttpDataSource.Factory(container.streamOkHttpClient)
            .setUserAgent(userAgentSetting)

        val mediaSourceFactory = DefaultMediaSourceFactory(appContext)
            .setDataSourceFactory(httpDataSourceFactory)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        return ExoPlayer.Builder(appContext, renderersFactory)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(mediaSourceFactory)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ false)
            .build()
    }
}
