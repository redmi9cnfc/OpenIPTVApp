package com.kraftplay.openiptv.ui

import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.view.WindowManager
import android.widget.Toast
import com.kraftplay.openiptv.service.EpgReminderManager
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.kraftplay.openiptv.PlayerBackAction
import com.kraftplay.openiptv.model.IptvChannel
import com.kraftplay.openiptv.playerBackAction
import com.kraftplay.openiptv.util.CatchupUrlBuilder
import com.kraftplay.openiptv.util.EpgMatcher
import com.kraftplay.openiptv.viewmodel.MainViewModel
import kotlinx.coroutines.delay
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.*

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    viewModel: MainViewModel,
    url: String,
    onTriggerPip: () -> Unit,
    onExitChannel: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val configuration = LocalConfiguration.current
    val isLandscapeLayout = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE ||
            configuration.screenWidthDp > configuration.screenHeightDp

    val allChannels by viewModel.allChannels.collectAsState()
    val clockEnabled by viewModel.showClock.collectAsState()
    val clockTransparentBg by viewModel.clockTransparentBg.collectAsState()
    val clockShowSeconds by viewModel.clockShowSeconds.collectAsState()
    val clockPosition by viewModel.clockPosition.collectAsState()
    val currentPrograms by viewModel.currentPrograms.collectAsState()
    val epgPrograms by viewModel.epgPrograms.collectAsState()
    val catchupMode by viewModel.catchupMode.collectAsState()
    val nextPrograms by viewModel.nextPrograms.collectAsState()
    val recentChannels by viewModel.recentChannels.collectAsState()
    val channelViewingTimes by viewModel.channelViewingTimes.collectAsState()

    val showSourceSetting by viewModel.showSource.collectAsState()
    val showResolutionOpt by viewModel.showResolution.collectAsState()
    val showFpsOpt by viewModel.showFps.collectAsState()
    val showCodecsOpt by viewModel.showCodecs.collectAsState()
    val showBitrateOpt by viewModel.showBitrate.collectAsState()
    val resFormat by viewModel.resolutionFormat.collectAsState()
    val uiStyle by viewModel.uiStyle.collectAsState()
    val bufferingLevel by viewModel.bufferingLevel.collectAsState()
    val playerGlassTint by viewModel.playerGlassTint.collectAsState()
    val epgProgressStyle by viewModel.epgProgressStyle.collectAsState()
    val badgeShape by viewModel.badgeShape.collectAsState()
    val iconRotationEnabled by viewModel.iconRotationEnabled.collectAsState()
    val showPlayerTracksButton by viewModel.showPlayerTracksButton.collectAsState()
    val showPlayerSpeedButton by viewModel.showPlayerSpeedButton.collectAsState()
    val showPlayerPipButton by viewModel.showPlayerPipButton.collectAsState()
    val showPlayerAspectButton by viewModel.showPlayerAspectButton.collectAsState()
    val showPlayerPinButton by viewModel.showPlayerPinButton.collectAsState()
    val showPlayerFavoriteButton by viewModel.showPlayerFavoriteButton.collectAsState()
    val showPlayerPrevNextButtons by viewModel.showPlayerPrevNextButtons.collectAsState()
    val showPlayerArchiveButton by viewModel.showPlayerArchiveButton.collectAsState()
    val showPlayerBackButton by viewModel.showPlayerBackButton.collectAsState()
    val showPlayerRecentChannels by viewModel.showPlayerRecentChannels.collectAsState()

    val wheelNextAction by viewModel.wheelNextAction.collectAsState()
    val wheelPrevAction by viewModel.wheelPrevAction.collectAsState()
    val wheelChannelUpAction by viewModel.wheelChannelUpAction.collectAsState()
    val wheelChannelDownAction by viewModel.wheelChannelDownAction.collectAsState()
    val wheelPlayPauseAction by viewModel.wheelPlayPauseAction.collectAsState()

    val selectedPlaylists by viewModel.playlists.collectAsState()
    val selectedPlaylist = selectedPlaylists.firstOrNull { it.isSelected }

    var currentUrl by remember { mutableStateOf(url) }
    var archiveLiveUrl by remember { mutableStateOf<String?>(null) }
    var archiveStartTimeMs by remember { mutableStateOf<Long?>(null) }
    var archiveEndTimeMs by remember { mutableStateOf<Long?>(null) }
    var archiveStreamStartMs by remember { mutableStateOf<Long?>(null) }
    val isArchivePlayback = archiveLiveUrl != null && currentUrl != archiveLiveUrl
    val decodedUrl = remember(currentUrl) {
        try {
            URLDecoder.decode(currentUrl, StandardCharsets.UTF_8.toString())
        } catch (e: Exception) {
            currentUrl
        }
    }
    val currentChannel = remember(currentUrl, allChannels) {
        allChannels.find { it.url == currentUrl } ?: archiveLiveUrl?.let { live -> allChannels.find { it.url == live } }
    }

    val isKitTvChannel = remember(currentChannel, selectedPlaylist) {
        val chUrl = currentChannel?.url.orEmpty()
        val chName = currentChannel?.name.orEmpty()
        val plName = selectedPlaylist?.name.orEmpty()
        val plUrl = selectedPlaylist?.url.orEmpty()
        val plId = selectedPlaylist?.id.orEmpty()

        com.kraftplay.openiptv.model.isKitTvPlaylist(plName, plUrl, plId) ||
                com.kraftplay.openiptv.model.isKitTvPlaylist(chName, chUrl)
    }

    val showSourceOpt = showSourceSetting && !isKitTvChannel

    val forceLandscape by viewModel.forceLandscape.collectAsState()
    val aspectRatioMode by viewModel.aspectRatioMode.collectAsState()
    val autoHideTimeout by viewModel.autoHideTimeout.collectAsState()
    val playbackSpeed by viewModel.playbackSpeed.collectAsState()
    val audioVolumeBoost by viewModel.audioVolumeBoost.collectAsState()

    val activity = remember(context) { context.findActivity() }

    LaunchedEffect(activity, forceLandscape) {
        if (activity != null) {
            (activity as? com.kraftplay.openiptv.MainActivity)?.setForceLandscapeEnabled(forceLandscape)
            activity.requestedOrientation = if (forceLandscape) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    fun applyImmersiveMode() {
        val window = activity?.window ?: return
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    DisposableEffect(activity) {
        (activity as? com.kraftplay.openiptv.MainActivity)?.setPlayingVideoState(true)
        onDispose {
            (activity as? com.kraftplay.openiptv.MainActivity)?.setPlayingVideoState(false)
        }
    }

    DisposableEffect(activity, lifecycleOwner, forceLandscape) {
        val window = activity?.window
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                applyImmersiveMode()
                if (forceLandscape && activity != null) {
                    activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        applyImmersiveMode()
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (window != null) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
                WindowCompat.setDecorFitsSystemWindows(window, true)
                val controller = WindowInsetsControllerCompat(window, window.decorView)
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
            if (activity != null) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    val exoPlayer = remember {
        com.kraftplay.openiptv.service.SharedPlayerManager.getOrCreatePlayer(
            context,
            bufferingLevel,
            selectedPlaylist?.userAgent
        )
    }

    var showInfoPanel by remember { mutableStateOf(true) }
    var archivePositionMs by remember { mutableLongStateOf(0L) }
    var archiveDurationMs by remember { mutableLongStateOf(0L) }
    var isFiniteVodSeekable by remember { mutableStateOf(false) }
    var isUserSeeking by remember { mutableStateOf(false) }
    var hasVideoTrack by remember { mutableStateOf(true) }
    var hasAudioTrack by remember { mutableStateOf(false) }
    var hasSubtitleTrack by remember { mutableStateOf(false) }
    LaunchedEffect(exoPlayer, isArchivePlayback, archiveStartTimeMs, archiveEndTimeMs, archiveStreamStartMs, showInfoPanel) {
        val updatePosition = {
            val now = System.currentTimeMillis()
            val progStart = archiveStartTimeMs
            val progEnd = archiveEndTimeMs
            if (isArchivePlayback && progStart != null) {
                val effectiveEnd = minOf(progEnd ?: now, now)
                val totalProgDur = (effectiveEnd - progStart).coerceAtLeast(0L)
                val streamBase = archiveStreamStartMs ?: progStart
                val streamOffset = (streamBase - progStart).coerceAtLeast(0L)
                val playerPos = exoPlayer.currentPosition.coerceAtLeast(0L)
                val playerDur = exoPlayer.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: 0L
                val effectiveDur = if (totalProgDur > 0L) totalProgDur else playerDur
                if (!isUserSeeking) {
                    archivePositionMs = if (effectiveDur > 0L) {
                        (streamOffset + playerPos).coerceIn(0L, effectiveDur)
                    } else {
                        (streamOffset + playerPos).coerceAtLeast(0L)
                    }
                }
                archiveDurationMs = effectiveDur
                isFiniteVodSeekable = false
            } else {
                if (!isUserSeeking) {
                    archivePositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                }
                val dur = exoPlayer.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: 0L
                archiveDurationMs = dur
                isFiniteVodSeekable = !exoPlayer.isCurrentMediaItemLive && dur > 0L
            }
        }
        updatePosition()
        if (!showInfoPanel) return@LaunchedEffect
        while (true) {
            delay(500)
            updatePosition()
        }
    }
    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(true) }
    var currentVideoSize by remember { mutableStateOf<VideoSize?>(null) }
    val videoQuality = remember(currentVideoSize, resFormat) {
        val size = currentVideoSize
        if (size != null && size.width > 0 && size.height > 0) {
            val width = size.width
            val height = size.height
            val mode = resFormat.trim().lowercase(Locale.ROOT)
            if (mode == "labels" || mode == "label" || mode == "метки" || mode == "метка") {
                when {
                    height >= 2160 || width >= 3840 -> "4K UHD"
                    height >= 1440 || width >= 2560 -> "2K QHD"
                    height >= 1080 || width >= 1920 -> "1080p FHD"
                    height >= 720 || width >= 1280 -> "720p HD"
                    else -> "SD (${height}p)"
                }
            } else {
                "${width}x${height}"
            }
        } else {
            "Calculating…"
        }
    }
    var fps by remember { mutableStateOf("") }
    var bitRate by remember { mutableStateOf("") }
    var videoCodec by remember { mutableStateOf("H.264") }
    var audioCodec by remember { mutableStateOf("AAC") }

    var showTracksDialog by remember { mutableStateOf(false) }
    var showArchiveDialog by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showTvEpgOverlay by remember { mutableStateOf(false) }
    var showTvChannelsOverlay by remember { mutableStateOf(false) }
    var showPasswordDialog by remember { mutableStateOf<Triple<IptvChannel, String, String>?>(null) }
    var tempPassword by remember { mutableStateOf("") }
    var passwordError by remember { mutableStateOf(false) }
    var channelNumberInput by remember { mutableStateOf("") }
    var ignoreConfirmUpAfterShowPanel by remember { mutableStateOf(false) }

    LaunchedEffect(ignoreConfirmUpAfterShowPanel) {
        if (ignoreConfirmUpAfterShowPanel) {
            delay(600L)
            ignoreConfirmUpAfterShowPanel = false
        }
    }

    val autoFallbackEnabled by viewModel.autoFallbackStreams.collectAsState()
    var retryCount by remember { mutableIntStateOf(0) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var currentTime by remember { mutableStateOf("") }
    var lastInteractionTime by remember { mutableLongStateOf(System.currentTimeMillis()) }

    var totalDragX by remember { mutableFloatStateOf(0f) }

    val focusRequester = remember { FocusRequester() }
    val playerRootFocusRequester = remember { FocusRequester() }

    fun userInteracted() {
        lastInteractionTime = System.currentTimeMillis()
        showInfoPanel = true
    }

    fun switchToChannelNumber(rawInput: String) {
        val number = rawInput.toIntOrNull() ?: return
        val targetChannel = allChannels.getOrNull(number - 1)
        if (targetChannel == null) {
            Toast.makeText(context, tr("Канал #{0} не найден", number), Toast.LENGTH_SHORT).show()
            return
        }
        if (targetChannel.isLocked) {
            showPasswordDialog = Triple(targetChannel, "play", "")
            exoPlayer.pause()
        } else {
            archiveLiveUrl = null
            archiveStartTimeMs = null
            archiveEndTimeMs = null
            archiveStreamStartMs = null
            currentUrl = targetChannel.url
        }
        userInteracted()
    }

    LaunchedEffect(channelNumberInput) {
        if (channelNumberInput.isNotEmpty()) {
            delay(1800L)
            val pending = channelNumberInput
            channelNumberInput = ""
            switchToChannelNumber(pending)
        }
    }

    fun switchToNextChannel() {
        if (allChannels.isEmpty()) return
        val currentIndex = allChannels.indexOfFirst { it.url == currentUrl }
        val nextIndex = if (currentIndex != -1 && currentIndex < allChannels.size - 1) currentIndex + 1 else 0
        val targetChannel = allChannels[nextIndex]
        if (targetChannel.isLocked) {
            showPasswordDialog = Triple(targetChannel, "play", "")
            exoPlayer.pause()
        } else {
            archiveLiveUrl = null
            archiveStartTimeMs = null
            archiveEndTimeMs = null
            archiveStreamStartMs = null
            currentUrl = targetChannel.url
        }
        userInteracted()
    }

    fun switchToPreviousChannel() {
        if (allChannels.isEmpty()) return
        val currentIndex = allChannels.indexOfFirst { it.url == currentUrl }
        val prevIndex = if (currentIndex > 0) currentIndex - 1 else allChannels.size - 1
        val targetChannel = allChannels[prevIndex]
        if (targetChannel.isLocked) {
            showPasswordDialog = Triple(targetChannel, "play", "")
            exoPlayer.pause()
        } else {
            archiveLiveUrl = null
            archiveStartTimeMs = null
            archiveEndTimeMs = null
            archiveStreamStartMs = null
            currentUrl = targetChannel.url
        }
        userInteracted()
    }

    fun seekToPosition(targetOffsetMs: Long) {
        val ch = currentChannel
        val progStart = archiveStartTimeMs
        if (isArchivePlayback && ch != null && progStart != null) {
            val now = System.currentTimeMillis()
            val effectiveEnd = minOf(archiveEndTimeMs ?: now, now)
            val totalProgDur = (effectiveEnd - progStart).coerceAtLeast(0L)
            val clampedOffset = if (totalProgDur > 0L) {
                targetOffsetMs.coerceIn(0L, totalProgDur)
            } else {
                targetOffsetMs.coerceAtLeast(0L)
            }
            val streamBase = archiveStreamStartMs ?: progStart
            val localTarget = clampedOffset - (streamBase - progStart)
            val playerDur = exoPlayer.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: 0L
            if (exoPlayer.isCurrentMediaItemSeekable && playerDur > 0L && localTarget in 0L..playerDur) {
                archivePositionMs = clampedOffset
                exoPlayer.seekTo(localTarget)
                return
            }

            val maxSafeStart = (now - 10_000L).coerceAtLeast(progStart)
            val newStart = (progStart + clampedOffset).coerceIn(progStart, maxSafeStart)
            val newEnd = archiveEndTimeMs ?: now
            val effectiveMode = if (catchupMode.equals("Auto", true)) {
                ch.catchup?.takeIf { value -> value.isNotBlank() && !value.equals("none", true) && !value.equals("0", true) }
                    ?: if (!ch.catchupSource.isNullOrBlank()) "Default" else "Flussonic"
            } else catchupMode
            val rebuilt = CatchupUrlBuilder.build(
                liveUrl = ch.url,
                sourceTemplate = ch.catchupSource,
                mode = effectiveMode,
                startTimeMs = newStart,
                endTimeMs = newEnd
            ) ?: CatchupUrlBuilder.buildRelative(
                liveUrl = ch.url,
                mode = effectiveMode,
                secondsBack = ((now - newStart) / 1000L).coerceAtLeast(10L)
            )
            if (rebuilt != null) {
                archiveStreamStartMs = newStart
                archivePositionMs = (newStart - progStart).coerceAtLeast(0L)
                currentUrl = rebuilt
                isBuffering = true
                return
            }
        }
        val dur = exoPlayer.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: 0L
        val clamped = if (dur > 0L) targetOffsetMs.coerceIn(0L, dur) else targetOffsetMs.coerceAtLeast(0L)
        archivePositionMs = clamped
        exoPlayer.seekTo(clamped)
    }

    fun seekByDelta(deltaMs: Long) {
        val currentOffset = if (isArchivePlayback && archiveStartTimeMs != null) {
            val streamBase = archiveStreamStartMs ?: archiveStartTimeMs!!
            (streamBase - archiveStartTimeMs!!) + exoPlayer.currentPosition.coerceAtLeast(0L)
        } else {
            exoPlayer.currentPosition.coerceAtLeast(0L)
        }
        seekToPosition(currentOffset + deltaMs)
    }

    fun handleWheelAction(action: String) {
        userInteracted()
        when (action) {
            "NextChannel" -> switchToNextChannel()
            "PrevChannel" -> switchToPreviousChannel()
            "Skip10" -> seekByDelta(10_000L)
            "Skip30" -> seekByDelta(30_000L)
            "Skip60" -> seekByDelta(60_000L)
            "Rewind10" -> seekByDelta(-10_000L)
            "Rewind30" -> seekByDelta(-30_000L)
            "Rewind60" -> seekByDelta(-60_000L)
            else -> switchToNextChannel()
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val nextUrl = mediaItem?.mediaId
                if (!nextUrl.isNullOrBlank() && nextUrl != currentUrl) {
                    archiveLiveUrl = null
                    archiveStartTimeMs = null
                    archiveEndTimeMs = null
                    archiveStreamStartMs = null
                    currentUrl = nextUrl
                }
            }
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    currentVideoSize = videoSize
                    fps = "60 FPS"
                }
            }
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (playing) playbackError = null
            }
            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                val errorMsg = error.localizedMessage ?: "Could not play stream"
                val fallbackUrl = if (autoFallbackEnabled) com.kraftplay.openiptv.service.SharedPlayerManager.findFallbackStreamUrl(currentUrl, currentChannel, allChannels) else null
                if (!fallbackUrl.isNullOrBlank() && fallbackUrl != currentUrl) {
                    playbackError = tr("Переключение на резервное зеркало...")
                    CoroutineScope(Dispatchers.Main).launch {
                        delay(1000L)
                        currentUrl = fallbackUrl
                        com.kraftplay.openiptv.service.SharedPlayerManager.playStream(
                            context = context,
                            streamUrl = fallbackUrl,
                            channel = currentChannel,
                            allChannels = allChannels,
                            bufferingLevel = bufferingLevel,
                            customUserAgentOverride = selectedPlaylist?.userAgent
                        )
                    }
                } else if (retryCount < 3) {
                    retryCount += 1
                    playbackError = "Stream error. Auto-retrying ($retryCount/3)…"
                    CoroutineScope(Dispatchers.Main).launch {
                        delay(1200L * retryCount)
                        runCatching {
                            exoPlayer.seekToDefaultPosition()
                            exoPlayer.prepare()
                            exoPlayer.playWhenReady = true
                        }
                    }
                } else {
                    playbackError = errorMsg
                }
            }
            override fun onPlaybackStateChanged(state: Int) {
                isBuffering = state == Player.STATE_BUFFERING || state == Player.STATE_IDLE
            }
            override fun onEvents(player: Player, events: Player.Events) {
                if (events.contains(Player.EVENT_TRACKS_CHANGED) || events.contains(Player.EVENT_MEDIA_METADATA_CHANGED) || events.contains(Player.EVENT_PLAYBACK_STATE_CHANGED)) {
                    val currentPlayer = player as? ExoPlayer
                    val groups = currentPlayer?.currentTracks?.groups.orEmpty()
                    if (groups.isNotEmpty()) {
                        hasVideoTrack = groups.any { it.type == C.TRACK_TYPE_VIDEO && it.length > 0 }
                        hasAudioTrack = groups.any { it.type == C.TRACK_TYPE_AUDIO && it.length > 0 }
                        hasSubtitleTrack = groups.any { g ->
                            g.type == C.TRACK_TYPE_TEXT && (0 until g.length).any { idx ->
                                if (!g.isTrackSupported(idx)) return@any false
                                val mime = g.getTrackFormat(idx).sampleMimeType
                                !mime.isNullOrBlank() &&
                                    mime != androidx.media3.common.MimeTypes.APPLICATION_CEA608 &&
                                    mime != androidx.media3.common.MimeTypes.APPLICATION_CEA708
                            }
                        }
                    }
                    val videoFormat = groups
                        .firstOrNull { it.type == C.TRACK_TYPE_VIDEO }
                        ?.let { group -> (0 until group.length).firstOrNull { group.isTrackSelected(it) }?.let(group::getTrackFormat) }
                        ?: currentPlayer?.videoFormat
                    val audioFormat = groups
                        .firstOrNull { it.type == C.TRACK_TYPE_AUDIO }
                        ?.let { group -> (0 until group.length).firstOrNull { group.isTrackSelected(it) }?.let(group::getTrackFormat) }
                        ?: currentPlayer?.audioFormat
                    videoCodec = videoFormat?.codecs
                        ?: videoFormat?.sampleMimeType?.substringAfter("/")?.uppercase(Locale.ROOT)
                                ?: "Detecting"
                    audioCodec = audioFormat?.codecs
                        ?: audioFormat?.sampleMimeType?.substringAfter("/")?.uppercase(Locale.ROOT)
                                ?: "Detecting"
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose { exoPlayer.removeListener(listener) }
    }

    LaunchedEffect(playbackSpeed, audioVolumeBoost) {
        exoPlayer.setPlaybackSpeed(playbackSpeed)
        exoPlayer.volume = audioVolumeBoost
    }

    LaunchedEffect(currentUrl, archiveLiveUrl, retryCount) {
        isBuffering = true
        playbackError = null
        val ch = allChannels.find { it.url == currentUrl }
            ?: archiveLiveUrl?.let { live -> allChannels.find { it.url == live } }
        val isKnownRadio = ch != null && com.kraftplay.openiptv.domain.usecase.FilterChannelsUseCase.isAudioOrRadioChannel(ch)
        hasVideoTrack = !isKnownRadio
        hasAudioTrack = isKnownRadio
        currentVideoSize = null
        val targetUrl = currentUrl
        val decodedStreamUrl = if (targetUrl.startsWith("http%3A", ignoreCase = true) || targetUrl.startsWith("https%3A", ignoreCase = true)) {
            runCatching { URLDecoder.decode(targetUrl, StandardCharsets.UTF_8.toString()) }.getOrDefault(targetUrl)
        } else {
            targetUrl
        }
        val channel = allChannels.find { it.url == currentUrl }
            ?: archiveLiveUrl?.let { live -> allChannels.find { it.url == live } }
        com.kraftplay.openiptv.service.SharedPlayerManager.playStream(
            context = context,
            streamUrl = decodedStreamUrl,
            channel = channel,
            allChannels = allChannels,
            bufferingLevel = bufferingLevel,
            customUserAgentOverride = selectedPlaylist?.userAgent
        )
        if (exoPlayer.currentMediaItem?.mediaId == decodedStreamUrl && exoPlayer.playbackState == Player.STATE_READY) {
            isBuffering = false
            isPlaying = exoPlayer.isPlaying
            playbackError = null
        }
        channel?.let { viewModel.addToRecent(it) }
        showInfoPanel = true
        lastInteractionTime = System.currentTimeMillis()
    }

    LaunchedEffect(currentUrl) {
        retryCount = 0
        playbackError = null
    }

    LaunchedEffect(showInfoPanel, autoHideTimeout, lastInteractionTime, showTracksDialog, showSpeedDialog, showArchiveDialog, showPasswordDialog, showTvEpgOverlay, showTvChannelsOverlay) {
        if (showInfoPanel && !showTvEpgOverlay && !showTvChannelsOverlay) {
            if (showTracksDialog || showSpeedDialog || showArchiveDialog || showPasswordDialog != null) {
                return@LaunchedEffect
            }
            if (autoHideTimeout > 0) {
                delay(autoHideTimeout * 1000L)
                showInfoPanel = false
                applyImmersiveMode()
            }
        }
    }

    val shouldUpdateClock = showInfoPanel || (clockEnabled && clockPosition != "Off")
    LaunchedEffect(clockShowSeconds, shouldUpdateClock, showInfoPanel) {
        if (!shouldUpdateClock) return@LaunchedEffect
        val pattern = if (clockShowSeconds) "HH:mm:ss" else "HH:mm"
        val formatter = SimpleDateFormat(pattern, Locale.getDefault())
        while (true) {
            val now = System.currentTimeMillis()
            currentTime = formatter.format(Date(now))
            if (showInfoPanel) {
                exoPlayer.videoFormat?.let { bitRate = "${(it.bitrate / 1024)} kbps" }
            }
            delay(if (clockShowSeconds) 1000L else (60_000L - (now % 60_000L)).coerceAtLeast(1000L))
        }
    }

    var sessionStartTime by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(currentUrl) {
        sessionStartTime = System.currentTimeMillis()
        while(true) {
            delay(60000)
            val now = System.currentTimeMillis()
            val diffSeconds = (now - sessionStartTime) / 1000
            if (diffSeconds > 0) {
                viewModel.updateChannelViewingTime(currentUrl, diffSeconds)
                sessionStartTime = now
            }
        }
    }

    BackHandler {
        when {
            channelNumberInput.isNotEmpty() -> {
                channelNumberInput = ""
            }
            showTvEpgOverlay -> {
                showTvEpgOverlay = false
                runCatching { playerRootFocusRequester.requestFocus() }
            }
            showTvChannelsOverlay -> {
                showTvChannelsOverlay = false
                runCatching { playerRootFocusRequester.requestFocus() }
            }
            else -> when (playerBackAction(showInfoPanel)) {
                PlayerBackAction.HIDE_CONTROLS -> {
                    showInfoPanel = false
                    applyImmersiveMode()
                    runCatching { playerRootFocusRequester.requestFocus() }
                }
                PlayerBackAction.EXIT -> {
                    com.kraftplay.openiptv.service.SharedPlayerManager.stopPlayback()
                    onExitChannel()
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            if (!com.kraftplay.openiptv.ui.main.getSharedAudioMiniPlayerState().isPlaying) {
                com.kraftplay.openiptv.service.SharedPlayerManager.stopPlayback()
            }
        }
    }

    val isPlayerOverlayOpen = showArchiveDialog || showTvEpgOverlay || showTvChannelsOverlay ||
        showTracksDialog || showSpeedDialog || showPasswordDialog != null

    LaunchedEffect(showInfoPanel, isPlayerOverlayOpen) {
        if (!isPlayerOverlayOpen) {
            delay(80)
            if (showInfoPanel) {
                runCatching { focusRequester.requestFocus() }
            } else {
                runCatching { playerRootFocusRequester.requestFocus() }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { userInteracted() }
                )
            }
            .then(
                if (!isPlayerOverlayOpen) {
                    Modifier.pointerInput(currentUrl, allChannels) {
                        detectHorizontalDragGestures(
                            onDragStart = { totalDragX = 0f },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                totalDragX += dragAmount
                            },
                            onDragEnd = {
                                userInteracted()
                                if (totalDragX < -60f) switchToNextChannel()
                                else if (totalDragX > 60f) switchToPreviousChannel()
                            }
                        )
                    }
                } else {
                    Modifier
                }
            )
            .focusRequester(playerRootFocusRequester)
            .focusable(enabled = !isPlayerOverlayOpen)
            .onPreviewKeyEvent { event ->
                val keyCode = event.nativeKeyEvent.keyCode
                val isConfirm = keyCode == android.view.KeyEvent.KEYCODE_DPAD_CENTER ||
                        keyCode == android.view.KeyEvent.KEYCODE_ENTER ||
                        keyCode == android.view.KeyEvent.KEYCODE_NUMPAD_ENTER
                val digitChar = when (keyCode) {
                    android.view.KeyEvent.KEYCODE_0, android.view.KeyEvent.KEYCODE_NUMPAD_0 -> '0'
                    android.view.KeyEvent.KEYCODE_1, android.view.KeyEvent.KEYCODE_NUMPAD_1 -> '1'
                    android.view.KeyEvent.KEYCODE_2, android.view.KeyEvent.KEYCODE_NUMPAD_2 -> '2'
                    android.view.KeyEvent.KEYCODE_3, android.view.KeyEvent.KEYCODE_NUMPAD_3 -> '3'
                    android.view.KeyEvent.KEYCODE_4, android.view.KeyEvent.KEYCODE_NUMPAD_4 -> '4'
                    android.view.KeyEvent.KEYCODE_5, android.view.KeyEvent.KEYCODE_NUMPAD_5 -> '5'
                    android.view.KeyEvent.KEYCODE_6, android.view.KeyEvent.KEYCODE_NUMPAD_6 -> '6'
                    android.view.KeyEvent.KEYCODE_7, android.view.KeyEvent.KEYCODE_NUMPAD_7 -> '7'
                    android.view.KeyEvent.KEYCODE_8, android.view.KeyEvent.KEYCODE_NUMPAD_8 -> '8'
                    android.view.KeyEvent.KEYCODE_9, android.view.KeyEvent.KEYCODE_NUMPAD_9 -> '9'
                    else -> null
                }
                if (digitChar != null && !showTracksDialog && !showSpeedDialog && !showArchiveDialog && showPasswordDialog == null) {
                    if (event.nativeKeyEvent.action == android.view.KeyEvent.ACTION_DOWN && event.nativeKeyEvent.repeatCount == 0) {
                        if (channelNumberInput.length < 5) {
                            channelNumberInput += digitChar
                        }
                    }
                    return@onPreviewKeyEvent true
                }
                if (channelNumberInput.isNotEmpty() && isConfirm) {
                    if (event.nativeKeyEvent.action == android.view.KeyEvent.ACTION_DOWN) {
                        val pending = channelNumberInput
                        channelNumberInput = ""
                        switchToChannelNumber(pending)
                    }
                    return@onPreviewKeyEvent true
                }
                when {
                    keyCode == android.view.KeyEvent.KEYCODE_MEDIA_NEXT -> {
                        if (event.nativeKeyEvent.action == android.view.KeyEvent.ACTION_DOWN && event.nativeKeyEvent.repeatCount == 0) {
                            handleWheelAction(wheelNextAction)
                        }
                        true
                    }
                    keyCode == android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
                        if (event.nativeKeyEvent.action == android.view.KeyEvent.ACTION_DOWN && event.nativeKeyEvent.repeatCount == 0) {
                            handleWheelAction(wheelPrevAction)
                        }
                        true
                    }
                    keyCode == android.view.KeyEvent.KEYCODE_CHANNEL_UP -> {
                        if (event.nativeKeyEvent.action == android.view.KeyEvent.ACTION_DOWN && event.nativeKeyEvent.repeatCount == 0) {
                            handleWheelAction(wheelChannelUpAction)
                        }
                        true
                    }
                    keyCode == android.view.KeyEvent.KEYCODE_CHANNEL_DOWN -> {
                        if (event.nativeKeyEvent.action == android.view.KeyEvent.ACTION_DOWN && event.nativeKeyEvent.repeatCount == 0) {
                            handleWheelAction(wheelChannelDownAction)
                        }
                        true
                    }
                    keyCode == android.view.KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                        if (event.nativeKeyEvent.action == android.view.KeyEvent.ACTION_DOWN && event.nativeKeyEvent.repeatCount == 0) {
                            handleWheelAction("Skip10")
                        }
                        true
                    }
                    keyCode == android.view.KeyEvent.KEYCODE_MEDIA_REWIND -> {
                        if (event.nativeKeyEvent.action == android.view.KeyEvent.ACTION_DOWN && event.nativeKeyEvent.repeatCount == 0) {
                            handleWheelAction("Rewind10")
                        }
                        true
                    }
                    keyCode == android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE ||
                            keyCode == android.view.KeyEvent.KEYCODE_MEDIA_PLAY ||
                            keyCode == android.view.KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                        if (event.nativeKeyEvent.action == android.view.KeyEvent.ACTION_DOWN && event.nativeKeyEvent.repeatCount == 0) {
                            userInteracted()
                            when (wheelPlayPauseAction) {
                                "Mute" -> {
                                    exoPlayer.volume = if (exoPlayer.volume > 0f) 0f else audioVolumeBoost
                                }
                                "Reload" -> {
                                    exoPlayer.stop()
                                    exoPlayer.prepare()
                                    exoPlayer.playWhenReady = true
                                }
                                else -> {
                                    if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                                }
                            }
                        }
                        true
                    }
                    keyCode == android.view.KeyEvent.KEYCODE_DPAD_DOWN -> {
                        if (showInfoPanel || isPlayerOverlayOpen) {
                            if (showInfoPanel && !isPlayerOverlayOpen && event.nativeKeyEvent.action == android.view.KeyEvent.ACTION_DOWN) {
                                lastInteractionTime = System.currentTimeMillis()
                            }
                            false
                        } else {
                            if (event.nativeKeyEvent.action == android.view.KeyEvent.ACTION_DOWN &&
                                event.nativeKeyEvent.repeatCount == 0
                            ) {
                                showTvChannelsOverlay = false
                                showTvEpgOverlay = true
                            }
                            true
                        }
                    }
                    keyCode == android.view.KeyEvent.KEYCODE_DPAD_UP -> {
                        if (showInfoPanel || isPlayerOverlayOpen) {
                            if (showInfoPanel && !isPlayerOverlayOpen && event.nativeKeyEvent.action == android.view.KeyEvent.ACTION_DOWN) {
                                lastInteractionTime = System.currentTimeMillis()
                            }
                            false
                        } else {
                            if (event.nativeKeyEvent.action == android.view.KeyEvent.ACTION_DOWN &&
                                event.nativeKeyEvent.repeatCount == 0
                            ) {
                                showTvEpgOverlay = false
                                showTvChannelsOverlay = true
                            }
                            true
                        }
                    }
                    keyCode == android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        if (showInfoPanel || isPlayerOverlayOpen) {
                            if (showInfoPanel && !isPlayerOverlayOpen && event.nativeKeyEvent.action == android.view.KeyEvent.ACTION_DOWN) {
                                lastInteractionTime = System.currentTimeMillis()
                            }
                            false
                        }
                        else {
                            if (event.nativeKeyEvent.action == android.view.KeyEvent.ACTION_DOWN &&
                                event.nativeKeyEvent.repeatCount == 0) {
                                userInteracted()
                                switchToNextChannel()
                            }
                            true
                        }
                    }
                    keyCode == android.view.KeyEvent.KEYCODE_DPAD_LEFT -> {
                        if (showInfoPanel || isPlayerOverlayOpen) {
                            if (showInfoPanel && !isPlayerOverlayOpen && event.nativeKeyEvent.action == android.view.KeyEvent.ACTION_DOWN) {
                                lastInteractionTime = System.currentTimeMillis()
                            }
                            false
                        }
                        else {
                            if (event.nativeKeyEvent.action == android.view.KeyEvent.ACTION_DOWN &&
                                event.nativeKeyEvent.repeatCount == 0) {
                                userInteracted()
                                switchToPreviousChannel()
                            }
                            true
                        }
                    }
                    (keyCode == android.view.KeyEvent.KEYCODE_BACK || keyCode == android.view.KeyEvent.KEYCODE_ESCAPE) &&
                            showInfoPanel &&
                            !showTracksDialog &&
                            !showSpeedDialog &&
                            !showArchiveDialog &&
                            showPasswordDialog == null &&
                            !showTvEpgOverlay &&
                            !showTvChannelsOverlay -> {
                        if (event.nativeKeyEvent.action == android.view.KeyEvent.ACTION_DOWN) {
                            showInfoPanel = false
                            applyImmersiveMode()
                            runCatching { playerRootFocusRequester.requestFocus() }
                        }
                        true
                    }
                    isConfirm -> {
                        if (ignoreConfirmUpAfterShowPanel && event.nativeKeyEvent.action == android.view.KeyEvent.ACTION_UP) {
                            ignoreConfirmUpAfterShowPanel = false
                            true
                        } else if (showInfoPanel || showTvEpgOverlay || showTvChannelsOverlay) {
                            if (showInfoPanel && event.nativeKeyEvent.action == android.view.KeyEvent.ACTION_DOWN) {
                                lastInteractionTime = System.currentTimeMillis()
                            }
                            false
                        }
                        else {
                            if (event.nativeKeyEvent.action == android.view.KeyEvent.ACTION_DOWN) {
                                ignoreConfirmUpAfterShowPanel = true
                                userInteracted()
                            }
                            true
                        }
                    }
                    else -> false
                }
            }
    ) {
        val targetRatio = when (aspectRatioMode) {
            "4:3" -> 4f / 3f
            else -> 16f / 9f
        }
        val resizeModeVal = when (aspectRatioMode) {
            "Fit", "16:9", "4:3" -> androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT
            else -> androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FILL
        }

        val isAudioOnly = !isBuffering && playbackError == null && hasAudioTrack && !hasVideoTrack && currentVideoSize == null

        BoxWithConstraints(
            modifier = Modifier.fillMaxSize().background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            val boxScope = this
            val videoBoxModifier = if (isAudioOnly) {
                Modifier.size(1.dp).align(Alignment.TopStart)
            } else {
                when (aspectRatioMode) {
                    "Full Screen", "Fit", "Fill" -> Modifier.fillMaxSize()
                    else -> {
                        val safeWidth = boxScope.maxWidth.value.coerceAtLeast(1f)
                        val safeHeight = boxScope.maxHeight.value.coerceAtLeast(1f)
                        val fittedWidth = minOf(safeWidth, safeHeight * targetRatio).coerceAtLeast(1f)
                        val fittedHeight = (fittedWidth / targetRatio).coerceAtMost(safeHeight).coerceAtLeast(1f)
                        Modifier
                            .width(fittedWidth.dp)
                            .height(fittedHeight.dp)
                            .align(Alignment.Center)
                    }
                }
            }
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exoPlayer
                        useController = false
                        keepScreenOn = true
                        resizeMode = resizeModeVal
                        subtitleView?.visibility = android.view.View.VISIBLE
                        subtitleView?.setApplyEmbeddedStyles(true)
                        setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                        setBackgroundColor(android.graphics.Color.BLACK)
                    }
                },
                update = { view ->
                    if (view.player != exoPlayer) view.player = exoPlayer
                    view.keepScreenOn = true
                    view.resizeMode = resizeModeVal
                    view.subtitleView?.visibility = android.view.View.VISIBLE
                },
                onRelease = { view ->
                    view.player = null
                },
                modifier = videoBoxModifier
            )
        }

        if (isAudioOnly) {
            val glassType = LocalLiquidGlassType.current
            val isGlass = uiStyle == "LiquidGlass"
            var radioArtAttempt by remember(currentUrl) { mutableIntStateOf(0) }
            val seed = remember(currentUrl) { kotlin.math.abs(currentUrl.hashCode()) }
            val randomArtUrl = when (radioArtAttempt) {
                0 -> "https://picsum.photos/seed/$seed/600/360"
                1 -> "https://loremflickr.com/600/360/music,abstract?lock=${seed % 1000}"
                else -> currentChannel?.logoUrl
            }
            val radioArtRequest = remember(randomArtUrl) {
                randomArtUrl?.let { artUrl ->
                    coil.request.ImageRequest.Builder(context)
                        .data(artUrl)
                        .addHeader("User-Agent", "Mozilla/5.0 (Android 14; Mobile) OpenIPTV")
                        .crossfade(true)
                        .build()
                }
            }
            val radioShape = RoundedCornerShape(24.dp)
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                com.kraftplay.openiptv.ui.main.AudioVisualizerBackground(
                    primaryColor = MaterialTheme.colorScheme.primary,
                    secondaryColor = MaterialTheme.colorScheme.tertiary,
                    tertiaryColor = MaterialTheme.colorScheme.secondary
                )
                Surface(
                    shape = radioShape,
                    color = if (isGlass) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                    tonalElevation = if (isGlass) 0.dp else 10.dp,
                    modifier = Modifier
                        .widthIn(min = 280.dp, max = 380.dp)
                        .padding(20.dp)
                        .then(
                            if (isGlass) Modifier.liquidGlass(radioShape, glassType, 24.dp)
                            else Modifier
                        )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.MusicNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                                modifier = Modifier.size(56.dp)
                            )
                            AsyncImage(
                                model = radioArtRequest,
                                contentDescription = null,
                                onError = {
                                    if (radioArtAttempt < 2) radioArtAttempt += 1
                                },
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        }

                        Text(
                            text = currentChannel?.name ?: tr("Радио"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )

                        val radioSubtitle = currentPrograms[currentUrl]?.title?.takeIf { it.isNotBlank() }
                            ?: "${tr("Аудио / Радио")} • $audioCodec"
                        Text(
                            text = radioSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )

                        if ((isArchivePlayback || isFiniteVodSeekable) && archiveDurationMs > 0L) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = formatPlaybackTime(archivePositionMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Slider(
                                    value = archivePositionMs.coerceIn(0L, archiveDurationMs).toFloat(),
                                    onValueChange = {
                                        isUserSeeking = true
                                        archivePositionMs = it.toLong()
                                    },
                                    onValueChangeFinished = {
                                        seekToPosition(archivePositionMs)
                                        isUserSeeking = false
                                    },
                                    valueRange = 0f..archiveDurationMs.toFloat(),
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = formatPlaybackTime(archiveDurationMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ExpressivePlayerIconButton(
                                onClick = {
                                    userInteracted()
                                    switchToPreviousChannel()
                                },
                                icon = Icons.Rounded.SkipPrevious,
                                contentDescription = tr("Предыдущий канал")
                            )
                            ExpressivePlayerIconButton(
                                onClick = {
                                    userInteracted()
                                    if (isPlaying) exoPlayer.pause() else exoPlayer.play()
                                },
                                icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) tr("Остановить") else tr("Играть"),
                                active = true
                            )
                            ExpressivePlayerIconButton(
                                onClick = {
                                    userInteracted()
                                    switchToNextChannel()
                                },
                                icon = Icons.Rounded.SkipNext,
                                contentDescription = tr("Следующий канал")
                            )
                            ExpressivePlayerIconButton(
                                onClick = {
                                    exoPlayer.stop()
                                    onExitChannel()
                                },
                                icon = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = tr("Выйти")
                            )
                        }
                    }
                }
            }
        }

        if (channelNumberInput.isNotEmpty()) {
            val enteredNum = channelNumberInput.toIntOrNull()
            val matchedChannel = enteredNum?.let { allChannels.getOrNull(it - 1) }
            val isGlass = uiStyle == "LiquidGlass"
            val glassType = LocalLiquidGlassType.current
            val badgeShape = RoundedCornerShape(18.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 28.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                Surface(
                    shape = badgeShape,
                    color = if (isGlass) Color(0xFF0E131D).copy(alpha = 0.72f) else Color.Black.copy(alpha = 0.82f),
                    modifier = if (isGlass) Modifier.liquidGlass(badgeShape, glassType, 18.dp) else Modifier
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = channelNumberInput,
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Column {
                            Text(
                                text = matchedChannel?.name ?: tr("Канал не найден"),
                                color = if (matchedChannel != null) Color.White else Color.White.copy(alpha = 0.55f),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        if (isBuffering && playbackError == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                ExpressiveLoadingIndicator(size = 72.dp)
            }
        }

        if (playbackError != null) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.75f)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(playbackError ?: tr("Ошибка воспроизведения"), color = Color.White, style = MaterialTheme.typography.titleMedium)
                    Button(
                        onClick = {
                            retryCount = 0
                            playbackError = null
                            isBuffering = true
                            exoPlayer.seekToDefaultPosition()
                            exoPlayer.prepare()
                            exoPlayer.playWhenReady = true
                        },
                        shape = RoundedCornerShape(20.dp)
                    ) { Text(tr("Повторить")) }
                    OutlinedButton(onClick = onExitChannel, shape = RoundedCornerShape(20.dp)) { Text(tr("Назад к каналам")) }
                }
            }
        }

        if (showInfoPanel) {
            val program = currentPrograms[currentUrl]
            val nextProg = nextPrograms[currentUrl]
            val totalTime = channelViewingTimes[currentUrl] ?: 0L
            val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

            var isInfoPanelFocused by remember { mutableStateOf(false) }

            LaunchedEffect(Unit) {
                delay(16)
                runCatching { focusRequester.requestFocus() }
            }

            LaunchedEffect(isPlayerOverlayOpen, isInfoPanelFocused) {
                if (!isPlayerOverlayOpen && !isInfoPanelFocused) {
                    delay(50)
                    if (!isPlayerOverlayOpen && !isInfoPanelFocused) {
                        runCatching { focusRequester.requestFocus() }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .focusProperties { canFocus = !isPlayerOverlayOpen }
                    .onFocusChanged { isInfoPanelFocused = it.hasFocus }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .align(Alignment.TopStart),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val hours = totalTime / 3600
                        val minutes = (totalTime % 3600) / 60
                        Box(
                            Modifier
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f))
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text(
                                String.format(Locale.getDefault(), "%02d:%02d h", hours, minutes),
                                color = MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (showPlayerTracksButton) {
                            ExpressivePlayerIconButton(
                                onClick = { userInteracted(); showTracksDialog = true },
                                icon = Icons.Rounded.Audiotrack,
                                contentDescription = tr("Аудиодорожки")
                            )
                            if (hasSubtitleTrack) {
                                ExpressivePlayerIconButton(
                                    onClick = { userInteracted(); showTracksDialog = true },
                                    icon = Icons.Rounded.Subtitles,
                                    contentDescription = tr("Субтитры")
                                )
                            }
                        }
                        if (showPlayerSpeedButton) {
                            ExpressivePlayerIconButton(
                                onClick = { userInteracted(); showSpeedDialog = true },
                                icon = Icons.Rounded.Speed,
                                contentDescription = tr("Скорость воспроизведения")
                            )
                        }
                        if (showPlayerPipButton) {
                            ExpressivePlayerIconButton(
                                onClick = { userInteracted(); onTriggerPip() },
                                icon = Icons.Rounded.PictureInPicture,
                                contentDescription = tr("Режим картинка-в-картинке")
                            )
                        }

                        Box(
                            Modifier
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text(
                                currentTime,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (showPlayerRecentChannels && recentChannels.isNotEmpty()) {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 64.dp, start = 16.dp, end = 16.dp)
                            .align(Alignment.TopCenter),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(recentChannels) { channel ->
                            ExpressiveRecentChannelCard(
                                channel = channel,
                                onClick = {
                                    userInteracted()
                                    val fullChannel = allChannels.find { it.url == channel.url } ?: channel
                                    if (fullChannel.isLocked) {
                                        showPasswordDialog = Triple(fullChannel, "play", "")
                                        exoPlayer.pause()
                                    } else {
                                        archiveLiveUrl = null
                                        archiveStartTimeMs = null
                                        archiveEndTimeMs = null
                                        archiveStreamStartMs = null
                                        currentUrl = fullChannel.url
                                    }
                                }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isArchivePlayback || isFiniteVodSeekable) {
                        ExpressivePlaybackButton(
                            onClick = {
                                userInteracted()
                                seekByDelta(-30_000L)
                            },
                            icon = Icons.Rounded.FastRewind,
                            size = 56.dp,
                            badgeShape = badgeShape,
                            rotationEnabled = iconRotationEnabled
                        )

                        if (isArchivePlayback) {
                            ExpressivePlaybackButton(
                                onClick = {
                                    userInteracted()
                                    val liveUrl = archiveLiveUrl
                                    if (liveUrl != null) {
                                        currentUrl = liveUrl
                                        archiveLiveUrl = null
                                        archiveStartTimeMs = null
                                        archiveEndTimeMs = null
                                        archiveStreamStartMs = null
                                    } else {
                                        exoPlayer.seekToDefaultPosition()
                                    }
                                },
                                icon = Icons.Rounded.LiveTv,
                                size = 64.dp,
                                accent = true,
                                badgeShape = badgeShape,
                                rotationEnabled = iconRotationEnabled
                            )
                        }

                        ExpressivePlaybackButton(
                            onClick = {
                                userInteracted()
                                seekByDelta(30_000L)
                            },
                            icon = Icons.Rounded.FastForward,
                            size = 56.dp,
                            badgeShape = badgeShape,
                            rotationEnabled = iconRotationEnabled
                        )
                    }

                    ExpressivePlaybackButton(
                        onClick = { userInteracted(); if (isPlaying) exoPlayer.pause() else exoPlayer.play() },
                        icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        size = 72.dp,
                        focusRequester = focusRequester,
                        accent = true,
                        badgeShape = badgeShape,
                        rotationEnabled = iconRotationEnabled
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .align(Alignment.BottomCenter)
                        .clip(RoundedCornerShape(28.dp))
                        .background(
                            when (playerGlassTint) {
                                "OLED Black" -> Color.Black.copy(alpha = 0.95f)
                                "Transparent" -> Color.Transparent
                                else -> if (uiStyle == "LiquidGlass") Color.Black.copy(alpha = 0.6f) else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f)
                            }
                        )
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    if ((isArchivePlayback || isFiniteVodSeekable) && archiveDurationMs > 0L) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = formatPlaybackTime(archivePositionMs),
                                color = MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.labelMedium
                            )
                            Box(
                                modifier = Modifier.weight(1f).height(28.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                EpgProgressBar(
                                    progress = (archivePositionMs.toFloat() / archiveDurationMs.toFloat()).coerceIn(0f, 1f),
                                    style = epgProgressStyle,
                                    modifier = Modifier.fillMaxWidth().height(8.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                    isPlaying = isPlaying
                                )
                                Slider(
                                    value = archivePositionMs.coerceIn(0L, archiveDurationMs).toFloat(),
                                    onValueChange = { value ->
                                        isUserSeeking = true
                                        archivePositionMs = value.toLong()
                                        userInteracted()
                                    },
                                    onValueChangeFinished = {
                                        seekToPosition(archivePositionMs)
                                        isUserSeeking = false
                                    },
                                    valueRange = 0f..archiveDurationMs.toFloat(),
                                    modifier = Modifier.fillMaxWidth().onPreviewKeyEvent { keyEvent ->
                                        if (keyEvent.nativeKeyEvent.action == android.view.KeyEvent.ACTION_DOWN) {
                                            when (keyEvent.nativeKeyEvent.keyCode) {
                                                android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> {
                                                    userInteracted()
                                                    seekByDelta(30_000L)
                                                    true
                                                }
                                                android.view.KeyEvent.KEYCODE_DPAD_LEFT -> {
                                                    userInteracted()
                                                    seekByDelta(-30_000L)
                                                    true
                                                }
                                                else -> false
                                            }
                                        } else false
                                    },
                                    colors = SliderDefaults.colors(
                                        thumbColor = MaterialTheme.colorScheme.primary,
                                        activeTrackColor = Color.Transparent,
                                        inactiveTrackColor = Color.Transparent
                                    )
                                )
                            }
                            Text(
                                text = formatPlaybackTime(archiveDurationMs),
                                color = MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AsyncImage(
                            model = currentChannel?.logoUrl,
                            contentDescription = null,
                            modifier = Modifier.size(if (isLandscapeLayout) 48.dp else 56.dp).padding(end = 12.dp),
                            contentScale = ContentScale.Fit
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                currentChannel?.name ?: "Unknown",
                                color = MaterialTheme.colorScheme.onSurface,
                                style = if (isLandscapeLayout) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                            if (program != null) {
                                val now = System.currentTimeMillis()
                                val total = (program.endTime - program.startTime).toFloat()
                                val progress = if (total > 0) (now - program.startTime) / total else 0f

                                Text(
                                    program.title,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = if (isLandscapeLayout) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(top = 2.dp)
                                ) {
                                    Text(
                                        timeFormat.format(program.start),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                    EpgProgressBar(
                                        progress = progress.coerceIn(0f, 1f),
                                        style = epgProgressStyle,
                                        modifier = Modifier
                                            .width(if (isLandscapeLayout) 140.dp else 180.dp)
                                            .height(6.dp)
                                            .padding(horizontal = 6.dp),
                                        color = MaterialTheme.colorScheme.primary,
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                        isPlaying = isPlaying
                                    )
                                    Text(
                                        timeFormat.format(program.stop),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                                if (nextProg != null) {
                                    Text(
                                        "${tr("Далее:")} ${nextProg.title} (${timeFormat.format(nextProg.start)})",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                    )
                                }
                            } else {
                                Text(
                                    tr("Нет данных телепрограммы"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                            }
                        }

                        val aspectRatioLabel = when (aspectRatioMode) {
                            "Full Screen" -> "Fill"
                            "16:9" -> "16:9"
                            "4:3" -> "4:3"
                            "Fit" -> "Fit"
                            else -> aspectRatioMode
                        }

                        if (showPlayerAspectButton) {
                            ExpressivePlayerIconButton(
                                onClick = {
                                    userInteracted()
                                    val nextMode = when (aspectRatioMode) {
                                        "Full Screen" -> "16:9"
                                        "16:9" -> "4:3"
                                        "4:3" -> "Fit"
                                        else -> "Full Screen"
                                    }
                                    viewModel.updateSetting("aspect_ratio_mode", nextMode)
                                },
                                icon = when (aspectRatioMode) {
                                    "16:9", "4:3" -> Icons.Rounded.AspectRatio
                                    "Fit" -> Icons.Rounded.FitScreen
                                    else -> Icons.Rounded.Fullscreen
                                },
                                contentDescription = aspectRatioLabel
                            )
                        }

                        if (showPlayerPinButton) {
                            ExpressivePlayerIconButton(
                                onClick = { userInteracted(); currentChannel?.let { viewModel.togglePinChannel(it.url) } },
                                icon = Icons.Rounded.PushPin,
                                contentDescription = null,
                                active = currentChannel?.isPinned == true
                            )
                        }

                        if (showPlayerFavoriteButton) {
                            ExpressivePlayerIconButton(
                                onClick = { userInteracted(); currentChannel?.let { viewModel.toggleFavorite(it.url) } },
                                icon = if (currentChannel?.isFavorite == true) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = null,
                                active = currentChannel?.isFavorite == true
                            )
                        }

                        if (showPlayerPrevNextButtons) {
                            ExpressivePlayerIconButton(
                                onClick = { userInteracted(); switchToPreviousChannel() },
                                icon = Icons.Rounded.SkipPrevious,
                                contentDescription = null
                            )

                            ExpressivePlayerIconButton(
                                onClick = { userInteracted(); switchToNextChannel() },
                                icon = Icons.Rounded.SkipNext,
                                contentDescription = null
                            )
                        }

                        if (showPlayerArchiveButton) {
                            ExpressivePlayerIconButton(
                                onClick = { userInteracted(); showArchiveDialog = true },
                                icon = Icons.Rounded.History,
                                contentDescription = tr("Архив"),
                                enabled = currentChannel != null
                            )
                        }

                        if (showPlayerBackButton) {
                            ExpressivePlayerIconButton(
                                onClick = onExitChannel,
                                icon = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = tr("Назад")
                            )
                        }
                    }

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        modifier = Modifier.padding(vertical = 8.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            if (showResolutionOpt) {
                                Text(
                                    "${tr("Разрешение")}: $videoQuality",
                                    color = MaterialTheme.colorScheme.primary,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                            }
                            if (showCodecsOpt) {
                                Text(
                                    "${tr("Видео")}: $videoCodec | ${tr("Аудио")}: $audioCodec",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            val bitrateText = if (showBitrateOpt) "${tr("Битрейт")}: $bitRate" else ""
                            val fpsText = if (showFpsOpt) (if (bitrateText.isNotEmpty()) " | " else "") + "${tr("Кадры/сек")}: $fps" else ""
                            if (bitrateText.isNotEmpty() || fpsText.isNotEmpty()) {
                                Text(
                                    bitrateText + fpsText,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                            }

                            if (showSourceOpt) {
                                Text(
                                    text = "${tr("Источник")}: ${currentUrl.take(40)}...",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showTvEpgOverlay,
            enter = slideInVertically(
                animationSpec = tween(durationMillis = 110, easing = FastOutSlowInEasing),
                initialOffsetY = { it / 2 }
            ) + fadeIn(animationSpec = tween(durationMillis = 90)),
            exit = slideOutVertically(
                animationSpec = tween(durationMillis = 80, easing = FastOutLinearInEasing),
                targetOffsetY = { it / 2 }
            ) + fadeOut(animationSpec = tween(durationMillis = 70)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            val ch = currentChannel
            val overlayPrograms = remember(showTvEpgOverlay, ch?.url, epgPrograms) {
                if (ch == null) emptyList()
                else {
                    val past = viewModel.getChannelArchivePrograms(ch)
                    val upcoming = epgPrograms.filter { p ->
                        val pId = p.channelIdLower.ifEmpty { p.channelId.lowercase(Locale.ROOT).trim() }
                        val cEpg = ch.epgId?.lowercase(Locale.ROOT)?.trim()
                        val cTvg = ch.tvgName?.lowercase(Locale.ROOT)?.trim()
                        val cName = ch.name.lowercase(Locale.ROOT).trim()
                        pId == cEpg || pId == cTvg || pId == cName
                    }
                    (past + upcoming).distinctBy { "${it.startTime}_${it.title}" }.sortedBy { it.startTime }
                }
            }
            val chCatchup = ch?.catchup?.trim()?.lowercase(Locale.ROOT)
            val hasChannelCatchup = ch != null &&
                chCatchup != "none" && chCatchup != "0" && chCatchup != "false" && (
                !ch.catchupSource.isNullOrBlank() ||
                    !ch.catchup.isNullOrBlank() ||
                    (ch.catchupDays != null && ch.catchupDays > 0) ||
                    ch.url.contains("timeshift", ignoreCase = true) ||
                    ch.url.contains("catchup", ignoreCase = true) ||
                    ch.url.contains("archive", ignoreCase = true)
                )

            com.kraftplay.openiptv.ui.player.PlayerEpgTimelineOverlay(
                channelName = ch?.name ?: tr("Канал"),
                programs = overlayPrograms,
                hasCatchup = hasChannelCatchup,
                isArchivePlayback = isArchivePlayback,
                archiveStartTimeMs = archiveStartTimeMs,
                onPlayArchive = { prog ->
                    val targetCh = currentChannel ?: return@PlayerEpgTimelineOverlay
                    val effectiveMode = if (catchupMode.equals("Auto", true)) {
                        targetCh.catchup?.takeIf { value -> value.isNotBlank() && !value.equals("none", true) && !value.equals("0", true) }
                            ?: if (!targetCh.catchupSource.isNullOrBlank()) "Default" else "Flussonic"
                    } else catchupMode
                    val archiveUrl = CatchupUrlBuilder.build(
                        liveUrl = targetCh.url,
                        sourceTemplate = targetCh.catchupSource,
                        mode = effectiveMode,
                        startTimeMs = prog.startTime,
                        endTimeMs = prog.endTime
                    ) ?: CatchupUrlBuilder.buildRelative(
                        liveUrl = targetCh.url,
                        mode = effectiveMode,
                        secondsBack = ((System.currentTimeMillis() - prog.startTime) / 1000L).coerceAtLeast(10L)
                    )
                    if (archiveUrl != null) {
                        if (archiveLiveUrl == null) archiveLiveUrl = targetCh.url
                        archiveStartTimeMs = prog.startTime
                        archiveEndTimeMs = prog.endTime
                        archiveStreamStartMs = prog.startTime
                        currentUrl = archiveUrl
                        playbackError = null
                        isBuffering = true
                    }
                    showTvEpgOverlay = false
                    runCatching { playerRootFocusRequester.requestFocus() }
                },
                onJumpToLive = {
                    val live = archiveLiveUrl
                    if (live != null) {
                        archiveLiveUrl = null
                        archiveStartTimeMs = null
                        archiveEndTimeMs = null
                        archiveStreamStartMs = null
                        currentUrl = live
                    }
                    showTvEpgOverlay = false
                    runCatching { playerRootFocusRequester.requestFocus() }
                },
                onDismiss = {
                    showTvEpgOverlay = false
                    runCatching { playerRootFocusRequester.requestFocus() }
                }
            )
        }

        AnimatedVisibility(
            visible = showTvChannelsOverlay,
            enter = slideInVertically(
                animationSpec = tween(durationMillis = 110, easing = FastOutSlowInEasing),
                initialOffsetY = { -it / 2 }
            ) + fadeIn(animationSpec = tween(durationMillis = 90)),
            exit = slideOutVertically(
                animationSpec = tween(durationMillis = 80, easing = FastOutLinearInEasing),
                targetOffsetY = { -it / 2 }
            ) + fadeOut(animationSpec = tween(durationMillis = 70)),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            com.kraftplay.openiptv.ui.player.PlayerQuickChannelsOverlay(
                allChannels = allChannels,
                currentChannelUrl = archiveLiveUrl ?: currentUrl,
                currentPrograms = currentPrograms,
                onSelectChannel = { targetChannel ->
                    if (targetChannel.isLocked) {
                        showTvChannelsOverlay = false
                        showPasswordDialog = Triple(targetChannel, "play", "")
                        exoPlayer.pause()
                    } else {
                        archiveLiveUrl = null
                        archiveStartTimeMs = null
                        archiveEndTimeMs = null
                        archiveStreamStartMs = null
                        currentUrl = targetChannel.url
                        showTvChannelsOverlay = false
                        runCatching { playerRootFocusRequester.requestFocus() }
                    }
                },
                onDismiss = {
                    showTvChannelsOverlay = false
                    runCatching { playerRootFocusRequester.requestFocus() }
                }
            )
        }

        if (showArchiveDialog) {
            val ch = currentChannel
            val inMemoryPrograms = remember(showArchiveDialog, ch, epgPrograms) {
                if (ch == null) emptyList()
                else {
                    val past = viewModel.getChannelArchivePrograms(ch)
                    val upcoming = epgPrograms.filter { p ->
                        val pId = p.channelIdLower.ifEmpty { p.channelId.lowercase(Locale.ROOT).trim() }
                        val cEpg = ch.epgId?.lowercase(Locale.ROOT)?.trim()
                        val cTvg = ch.tvgName?.lowercase(Locale.ROOT)?.trim()
                        val cName = ch.name.lowercase(Locale.ROOT).trim()
                        pId == cEpg || pId == cTvg || pId == cName
                    }
                    (past + upcoming).distinctBy { "${it.startTime}_${it.title}" }.sortedBy { it.startTime }
                }
            }
            var extendedPrograms by remember(showArchiveDialog, ch?.url) { mutableStateOf<List<com.kraftplay.openiptv.model.EpgProgram>>(emptyList()) }
            LaunchedEffect(showArchiveDialog, ch?.url) {
                if (ch != null) {
                    extendedPrograms = viewModel.loadChannelFullGuide(ch)
                }
            }
            val overlayPrograms = remember(inMemoryPrograms, extendedPrograms) {
                if (extendedPrograms.isEmpty()) inMemoryPrograms
                else (extendedPrograms + inMemoryPrograms)
                    .distinctBy { "${it.startTime}_${it.title}" }
                    .sortedBy { it.startTime }
            }
            val chCatchup = ch?.catchup?.trim()?.lowercase(Locale.ROOT)
            val hasChannelCatchup = ch != null &&
                chCatchup != "none" && chCatchup != "0" && chCatchup != "false" && (
                !ch.catchupSource.isNullOrBlank() ||
                    !ch.catchup.isNullOrBlank() ||
                    (ch.catchupDays != null && ch.catchupDays > 0) ||
                    ch.url.contains("timeshift", ignoreCase = true) ||
                    ch.url.contains("catchup", ignoreCase = true) ||
                    ch.url.contains("archive", ignoreCase = true)
                )

            if (ch != null) {
                com.kraftplay.openiptv.ui.components.EpgScheduleDialog(
                    channel = ch,
                    programs = overlayPrograms,
                    hasCatchup = hasChannelCatchup,
                    isCurrentChannelLive = !isArchivePlayback,
                    onDismiss = {
                        showArchiveDialog = false
                        runCatching { playerRootFocusRequester.requestFocus() }
                    },
                    onWatchLive = {
                        val live = archiveLiveUrl
                        if (live != null) {
                            archiveLiveUrl = null
                            archiveStartTimeMs = null
                            archiveEndTimeMs = null
                            archiveStreamStartMs = null
                            currentUrl = live
                        }
                        showArchiveDialog = false
                        runCatching { playerRootFocusRequester.requestFocus() }
                    },
                    onPlayArchive = { prog ->
                        val targetCh = currentChannel ?: return@EpgScheduleDialog
                        val effectiveMode = if (catchupMode.equals("Auto", true)) {
                            targetCh.catchup?.takeIf { value -> value.isNotBlank() && !value.equals("none", true) && !value.equals("0", true) }
                                ?: if (!targetCh.catchupSource.isNullOrBlank()) "Default" else "Flussonic"
                        } else catchupMode
                        val archiveUrl = CatchupUrlBuilder.build(
                            liveUrl = targetCh.url,
                            sourceTemplate = targetCh.catchupSource,
                            mode = effectiveMode,
                            startTimeMs = prog.startTime,
                            endTimeMs = prog.endTime
                        ) ?: CatchupUrlBuilder.buildRelative(
                            liveUrl = targetCh.url,
                            mode = effectiveMode,
                            secondsBack = ((System.currentTimeMillis() - prog.startTime) / 1000L).coerceAtLeast(10L)
                        )
                        if (archiveUrl != null) {
                            if (archiveLiveUrl == null) archiveLiveUrl = targetCh.url
                            archiveStartTimeMs = prog.startTime
                            archiveEndTimeMs = prog.endTime
                            archiveStreamStartMs = prog.startTime
                            currentUrl = archiveUrl
                            playbackError = null
                            isBuffering = true
                            userInteracted()
                        }
                        showArchiveDialog = false
                        runCatching { playerRootFocusRequester.requestFocus() }
                    },
                    onSetReminder = { prog ->
                        EpgReminderManager.scheduleReminder(
                            context = context,
                            programTitle = prog.title,
                            channelName = ch.name,
                            channelUrl = ch.url,
                            startTimeMs = prog.startTime
                        )
                        Toast.makeText(context, tr("Напоминание установлено"), Toast.LENGTH_SHORT).show()
                    },
                    onQuickRewind = { secondsBack ->
                        val targetCh = currentChannel ?: return@EpgScheduleDialog
                        val nowMs = System.currentTimeMillis()
                        val startTimeMs = nowMs - secondsBack * 1000L
                        val effectiveMode = if (catchupMode.equals("Auto", true)) {
                            targetCh.catchup?.takeIf { value -> value.isNotBlank() && !value.equals("none", true) && !value.equals("0", true) }
                                ?: if (!targetCh.catchupSource.isNullOrBlank()) "Default" else "Flussonic"
                        } else catchupMode
                        val archiveUrl = CatchupUrlBuilder.build(
                            liveUrl = targetCh.url,
                            sourceTemplate = targetCh.catchupSource,
                            mode = effectiveMode,
                            startTimeMs = startTimeMs,
                            endTimeMs = nowMs
                        ) ?: CatchupUrlBuilder.buildRelative(
                            liveUrl = targetCh.url,
                            mode = effectiveMode,
                            secondsBack = secondsBack
                        )
                        if (archiveUrl != null) {
                            if (archiveLiveUrl == null) archiveLiveUrl = targetCh.url
                            archiveStartTimeMs = startTimeMs
                            archiveEndTimeMs = nowMs
                            archiveStreamStartMs = startTimeMs
                            currentUrl = archiveUrl
                            playbackError = null
                            isBuffering = true
                            userInteracted()
                        }
                        showArchiveDialog = false
                        runCatching { playerRootFocusRequester.requestFocus() }
                    }
                )
            } else {
                showArchiveDialog = false
            }
        }

        if (showTracksDialog) {
            val currentTracks = exoPlayer.currentTracks
            val audioGroups = currentTracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO && it.length > 0 }
            val subtitleGroups = currentTracks.groups.filter { g ->
                g.type == C.TRACK_TYPE_TEXT && (0 until g.length).any { idx ->
                    if (!g.isTrackSupported(idx)) return@any false
                    val mime = g.getTrackFormat(idx).sampleMimeType
                    !mime.isNullOrBlank() &&
                        mime != androidx.media3.common.MimeTypes.APPLICATION_CEA608 &&
                        mime != androidx.media3.common.MimeTypes.APPLICATION_CEA708
                }
            }
            val subtitlesDisabled = exoPlayer.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT)

            InPageDialog(
                onDismissRequest = { showTracksDialog = false },
                shape = RoundedCornerShape(28.dp),
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                title = { Text(tr("Аудиодорожки и субтитры")) },
                text = {
                    Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                        Text(
                            text = tr("Аудиодорожки"),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(6.dp))
                        if (audioGroups.isNotEmpty()) {
                            var audioIdx = 0
                            audioGroups.forEach { audioGroup ->
                                for (i in 0 until audioGroup.length) {
                                    audioIdx += 1
                                    val format = audioGroup.getTrackFormat(i)
                                    val isSelected = audioGroup.isTrackSelected(i)
                                    val label = buildString {
                                        val lang = format.label?.takeIf { it.isNotBlank() }
                                            ?: format.language?.takeIf { it.isNotBlank() }
                                            ?: "Audio $audioIdx"
                                        append(lang)
                                        if (format.channelCount > 0) append(" (${format.channelCount}ch)")
                                    }
                                    GroupItem(
                                        onClick = {
                                            userInteracted()
                                            val override = TrackSelectionOverride(audioGroup.mediaTrackGroup, i)
                                            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                                .buildUpon()
                                                .setOverrideForType(override)
                                                .build()
                                            showTracksDialog = false
                                        }
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth().padding(12.dp)
                                        ) {
                                            RadioButton(selected = isSelected, onClick = null)
                                            Spacer(Modifier.width(12.dp))
                                            Text(label, style = MaterialTheme.typography.titleMedium)
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                }
                            }
                        } else {
                            Text(tr("Нет доступных аудиодорожек"))
                        }

                        if (subtitleGroups.isNotEmpty()) {
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = tr("Субтитры"),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(6.dp))
                            GroupItem(
                                onClick = {
                                    userInteracted()
                                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                        .buildUpon()
                                        .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                                        .build()
                                    showTracksDialog = false
                                }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth().padding(12.dp)
                                ) {
                                    val noneSelected = subtitlesDisabled || subtitleGroups.none { g ->
                                        (0 until g.length).any { g.isTrackSelected(it) }
                                    }
                                    RadioButton(selected = noneSelected, onClick = null)
                                    Spacer(Modifier.width(12.dp))
                                    Text(tr("Выкл"), style = MaterialTheme.typography.titleMedium)
                                }
                            }
                            Spacer(Modifier.height(4.dp))

                            var subIdx = 0
                            subtitleGroups.forEach { subGroup ->
                                for (i in 0 until subGroup.length) {
                                    subIdx += 1
                                    val format = subGroup.getTrackFormat(i)
                                    val isSelected = !subtitlesDisabled && subGroup.isTrackSelected(i)
                                    val subLabel = format.label?.takeIf { it.isNotBlank() }
                                        ?: format.language?.takeIf { it.isNotBlank() }
                                        ?: "Subtitles $subIdx"
                                    GroupItem(
                                        onClick = {
                                            userInteracted()
                                            val override = TrackSelectionOverride(subGroup.mediaTrackGroup, i)
                                            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                                .buildUpon()
                                                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                                .setOverrideForType(override)
                                                .build()
                                            showTracksDialog = false
                                        }
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth().padding(12.dp)
                                        ) {
                                            RadioButton(selected = isSelected, onClick = null)
                                            Spacer(Modifier.width(12.dp))
                                            Text(subLabel, style = MaterialTheme.typography.titleMedium)
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                }
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { showTracksDialog = false }) { Text(tr("Закрыть")) } }
            )
        }

        if (showSpeedDialog) {
            InPageDialog(
                onDismissRequest = { showSpeedDialog = false },
                shape = RoundedCornerShape(28.dp),
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                title = { Text(tr("Скорость воспроизведения")) },
                text = {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        ButtonGroup(
                            options = listOf(
                                "0.5" to "0.5x",
                                "1.0" to "1.0x",
                                "1.25" to "1.25x",
                                "1.5" to "1.5x",
                                "2.0" to "2.0x"
                            ),
                            selected = playbackSpeed.toString(),
                            onSelect = {
                                userInteracted()
                                val spd = it.toFloatOrNull() ?: 1.0f
                                viewModel.updateSetting("playback_speed", spd)
                                showSpeedDialog = false
                            }
                        )
                    }
                },
                confirmButton = { TextButton(onClick = { showSpeedDialog = false }) { Text(tr("Закрыть")) } }
            )
        }

        if (showPasswordDialog != null) {
            val (channel, _, _) = showPasswordDialog!!
            val savedPassword = viewModel.getChannelPassword(channel.url) ?: ""
            InPageDialog(
                onDismissRequest = { showPasswordDialog = null; tempPassword = ""; passwordError = false },
                shape = RoundedCornerShape(28.dp),
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                title = { Text(tr("Введите пароль")) },
                text = {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = tempPassword,
                            onValueChange = { tempPassword = it },
                            readOnly = LocalIsAuto.current,
                            interactionSource = rememberCarKeyboardInteractionSource(
                                isAuto = LocalIsAuto.current,
                                currentValue = tempPassword,
                                inputType = "password",
                                onValueChange = { tempPassword = it }
                            ),
                            label = { Text(tr("Пароль")) },
                            isError = passwordError,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (passwordError) {
                            Text(tr("Неверный пароль"), color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            userInteracted()
                            if (tempPassword == savedPassword) {
                                currentUrl = channel.url
                                showPasswordDialog = null
                                tempPassword = ""
                                passwordError = false
                                exoPlayer.play()
                            } else {
                                passwordError = true
                            }
                        },
                        shape = RoundedCornerShape(20.dp)
                    ) { Text("OK") }
                },
                dismissButton = {
                    TextButton(onClick = { showPasswordDialog = null; tempPassword = ""; passwordError = false }) { Text(tr("Отмена")) }
                }
            )
        }

        if (clockEnabled && clockPosition != "Off") {
            val clockAlignment = when (clockPosition) {
                "Top left" -> Alignment.TopStart
                "Top right" -> Alignment.TopEnd
                "Bottom left" -> Alignment.BottomStart
                "Bottom right" -> Alignment.BottomEnd
                else -> Alignment.TopEnd
            }
            Box(
                modifier = Modifier
                    .align(clockAlignment)
                    .padding(18.dp)
                    .clip(CircleShape)
                    .background(
                        if (clockTransparentBg) Color.Transparent
                        else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f)
                    )
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    text = currentTime,
                    color = if (clockTransparentBg) Color.White else MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
