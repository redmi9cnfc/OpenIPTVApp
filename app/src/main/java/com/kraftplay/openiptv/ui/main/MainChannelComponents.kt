package com.kraftplay.openiptv.ui

import com.kraftplay.openiptv.ui.main.ChannelCard
import com.kraftplay.openiptv.ui.main.channelGridCells
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.foundation.focusable
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.kraftplay.openiptv.R
import com.kraftplay.openiptv.model.EpgProgram
import com.kraftplay.openiptv.model.IptvChannel
import com.kraftplay.openiptv.service.EpgReminderManager
import com.kraftplay.openiptv.viewmodel.MainViewModel
import com.kraftplay.openiptv.util.CatchupUrlBuilder
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*

@Composable
internal fun ChannelGridContent(
    channels: List<IptvChannel>,
    currentPrograms: Map<String, EpgProgram?>,
    nextPrograms: Map<String, EpgProgram?>,
    channelViewingTimes: Map<String, Long>,
    fontSize: Float,
    listSize: String,
    uiStyle: String,
    epgProgressStyle: String,
    showChannelNumbers: Boolean,
    cardCornerRadius: Int,
    springScale: Float,
    expressiveGlow: Boolean,
    motionBlur: Boolean = false,
    isLoading: Boolean,
    onChannelFocused: ((IptvChannel) -> Unit)? = null,
    gridState: LazyGridState = rememberLazyGridState(),
    onChannelClick: (IptvChannel) -> Unit,
    onChannelLongClick: (IptvChannel) -> Unit,
    onPasswordPrompt: (IptvChannel) -> Unit,
    onUpdateLastChannel: (String) -> Unit
) {
    val isAuto = LocalIsAuto.current
    val isTv = isTvDevice()
    if (isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { ExpressiveLoadingIndicator(size = 72.dp) }
    } else {
        val isScrolling = gridState.isScrollInProgress
        val effectiveMotionBlur = motionBlur && !isTv
        val blurRadius by animateFloatAsState(
            targetValue = if (effectiveMotionBlur && isScrolling) 48f else 0f,
            animationSpec = tween(durationMillis = 80),
            label = "motionBlurRadius"
        )
        val gridColumns = channelGridCells(listSize)
        LazyVerticalGrid(
            state = gridState,
            columns = gridColumns,
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (effectiveMotionBlur && blurRadius > 0.5f) {
                        Modifier
                            .graphicsLayer {
                                alpha = 0.55f
                                scaleY = 0.96f
                            }
                            .blur(blurRadius.dp, BlurredEdgeTreatment.Unbounded)
                    } else Modifier
                ),
            contentPadding = PaddingValues(8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(
                items = channels,
                key = { index, channel -> "${channel.url}_${channel.name}_$index" }
            ) { index, channel ->
                ChannelCard(
                    channel = channel,
                    currentProgram = currentPrograms[channel.url],
                    nextProgram = nextPrograms[channel.url],
                    viewingTime = channelViewingTimes[channel.url] ?: 0L,
                    fontSize = fontSize,
                    listSize = listSize,
                    uiStyle = uiStyle,
                    epgProgressStyle = epgProgressStyle,
                    channelNumber = if (showChannelNumbers) index + 1 else null,
                    cornerRadius = cardCornerRadius,
                    scaleIntensity = springScale,
                    glowEnabled = expressiveGlow,
                    onFocus = { onChannelFocused?.invoke(channel) },
                    onClick = { 
                        if (channel.isLocked) {
                            onPasswordPrompt(channel)
                        } else {
                            onChannelClick(channel)
                            onUpdateLastChannel(channel.url)
                        }
                    },
                    onLongClick = { onChannelLongClick(channel) }
                )
            }
        }
    }
}

@Composable
internal fun ContinueWatchingRow(
        channels: List<IptvChannel>,
        viewingTimes: Map<String, Long>,
        currentPrograms: Map<String, EpgProgram?>,
        nextPrograms: Map<String, EpgProgram?>,
        fontSize: Float,
        onChannelClick: (IptvChannel) -> Unit,
        onLongClick: (IptvChannel) -> Unit
    ) {
        val items = com.kraftplay.openiptv.util.continueWatchingChannels(channels, viewingTimes)
        if (items.isEmpty()) return
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
            Text(
                text = stringResource(R.string.continue_watching),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                itemsIndexed(items, key = { index, channel -> "${channel.url}_${channel.name}_$index" }) { _, channel ->
                    Box(modifier = Modifier.width(200.dp)) {
                        ChannelCard(
                            channel = channel,
                            currentProgram = currentPrograms[channel.url],
                            nextProgram = nextPrograms[channel.url],
                            viewingTime = viewingTimes[channel.url] ?: 0L,
                            fontSize = fontSize,
                            listSize = "Compact",
                            uiStyle = "Material",
                            onClick = { onChannelClick(channel) },
                            onLongClick = { onLongClick(channel) }
                        )
                    }
                }
            }
        }
    }

@Composable
fun ChannelPreviewSidePanel(
    channel: IptvChannel,
    currentProgram: EpgProgram?,
    nextProgram: EpgProgram?,
    bufferingLevel: String = "Standard",
    isAudioEnabled: Boolean = false,
    onToggleAudio: () -> Unit = {},
    cardCornerRadius: Int = 20,
    epgProgressStyle: String = "Wavy",
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isGlass = LocalUiStyle.current == "LiquidGlass"
    val glassType = LocalLiquidGlassType.current
    val panelRadius = cardCornerRadius.coerceAtLeast(0).dp
    val videoRadius = (cardCornerRadius - 4).coerceAtLeast(0).dp
    val panelShape = RoundedCornerShape(panelRadius)
    var debouncedChannel by remember { mutableStateOf<IptvChannel?>(null) }

    LaunchedEffect(channel.url) {
        kotlinx.coroutines.delay(300)
        debouncedChannel = channel
    }

    Surface(
        modifier = modifier
            .fillMaxHeight()
            .padding(start = 6.dp, end = 8.dp, top = 4.dp, bottom = 8.dp)
            .then(
                if (isGlass) {
                    Modifier.liquidGlass(
                        shape = panelShape,
                        glassType = glassType,
                        cornerRadiusDp = panelRadius
                    )
                } else Modifier
            ),
        shape = panelShape,
        color = if (isGlass) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = if (isGlass) 0.dp else 6.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!channel.logoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = channel.logoUrl,
                        contentDescription = channel.name,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp)),
                        contentScale = ContentScale.Fit
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.Tv,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = channel.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!channel.category.isNullOrBlank()) {
                        Text(
                            text = channel.category,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(videoRadius))
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                val audioMiniPlayerState = remember { com.kraftplay.openiptv.ui.main.getSharedAudioMiniPlayerState() }
                val previewPlayer = remember(bufferingLevel) {
                    com.kraftplay.openiptv.service.SharedPlayerManager.createPreviewPlayer(context, bufferingLevel)
                }

                LaunchedEffect(previewPlayer, isAudioEnabled) {
                    previewPlayer.volume = if (isAudioEnabled) 1f else 0f
                    if (isAudioEnabled) {
                        audioMiniPlayerState.pauseForPreviewAudio(context, bufferingLevel)
                    } else {
                        audioMiniPlayerState.resumeAfterPreviewAudio(context, bufferingLevel)
                    }
                }

                val previewLifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
                DisposableEffect(previewPlayer, previewLifecycleOwner) {
                    val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                        when (event) {
                            androidx.lifecycle.Lifecycle.Event.ON_STOP -> {
                                runCatching { previewPlayer.pause() }
                            }
                            androidx.lifecycle.Lifecycle.Event.ON_START -> {
                                runCatching { previewPlayer.play() }
                            }
                            else -> {}
                        }
                    }
                    previewLifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        previewLifecycleOwner.lifecycle.removeObserver(observer)
                        runCatching { previewPlayer.release() }
                        audioMiniPlayerState.resumeAfterPreviewAudio(context, bufferingLevel)
                    }
                }

                val currentDebounced = debouncedChannel
                if (currentDebounced != null) {
                    var isPreviewBuffering by remember(currentDebounced.url) { mutableStateOf(true) }
                    var previewError by remember(currentDebounced.url) { mutableStateOf(false) }
                    var previewTimedOut by remember(currentDebounced.url) { mutableStateOf(false) }
                    var isPreviewAudioOnly by remember(currentDebounced.url) { mutableStateOf(false) }

                    LaunchedEffect(currentDebounced.url, isPreviewBuffering, previewError) {
                        if (isPreviewBuffering && !previewError) {
                            kotlinx.coroutines.delay(8000)
                            if (isPreviewBuffering && !previewError) {
                                previewTimedOut = true
                                isPreviewBuffering = false
                                runCatching { previewPlayer.stop() }
                            }
                        }
                    }

                    DisposableEffect(previewPlayer, currentDebounced.url) {
                        val listener = object : androidx.media3.common.Player.Listener {
                            override fun onPlaybackStateChanged(playbackState: Int) {
                                when (playbackState) {
                                    androidx.media3.common.Player.STATE_BUFFERING -> {
                                        isPreviewBuffering = true
                                    }
                                    androidx.media3.common.Player.STATE_READY -> {
                                        isPreviewBuffering = false
                                        previewError = false
                                        previewTimedOut = false
                                    }
                                    androidx.media3.common.Player.STATE_ENDED -> {
                                        isPreviewBuffering = false
                                    }
                                    androidx.media3.common.Player.STATE_IDLE -> {
                                        isPreviewBuffering = false
                                    }
                                }
                            }

                            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                                previewError = true
                                isPreviewBuffering = false
                                runCatching { previewPlayer.stop() }
                            }

                            override fun onTracksChanged(tracks: androidx.media3.common.Tracks) {
                                val hasVideo = tracks.groups.any {
                                    it.type == androidx.media3.common.C.TRACK_TYPE_VIDEO && it.isSelected
                                }
                                val hasAudio = tracks.groups.any {
                                    it.type == androidx.media3.common.C.TRACK_TYPE_AUDIO && it.isSelected
                                }
                                isPreviewAudioOnly = hasAudio && !hasVideo
                            }

                            override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
                                if (videoSize.width > 0 && videoSize.height > 0) {
                                    isPreviewAudioOnly = false
                                }
                            }
                        }
                        previewPlayer.addListener(listener)
                        previewPlayer.volume = if (isAudioEnabled) 1f else 0f
                        previewPlayer.setMediaItem(
                            com.kraftplay.openiptv.service.SharedPlayerManager.buildMediaItem(
                                currentDebounced.url,
                                currentDebounced
                            )
                        )
                        previewPlayer.prepare()
                        previewPlayer.playWhenReady = true
                        onDispose {
                            previewPlayer.removeListener(listener)
                        }
                    }

                    AndroidView(
                        factory = { ctx ->
                            androidx.media3.ui.PlayerView(ctx).apply {
                                player = previewPlayer
                                useController = false
                            }
                        },
                        update = { view ->
                            if (view.player != previewPlayer) {
                                view.player = previewPlayer
                            }
                        },
                        onRelease = { view ->
                            view.player = null
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    if (previewError || previewTimedOut) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.85f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.WifiOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(32.dp)
                                )
                                Text(
                                    text = tr("Поток недоступен"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            }
                        }
                    } else if (isPreviewAudioOnly && !isPreviewBuffering) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.82f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MusicNote,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = tr("Только аудио / Радио"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            }
                        }
                    } else if (isPreviewBuffering) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                } else {
                    CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            val previewScrollState = rememberScrollState()
            LaunchedEffect(
                channel.url,
                currentProgram?.title,
                currentProgram?.description
            ) {
                previewScrollState.scrollTo(0)
                while (true) {
                    delay(2200)
                    val maxScroll = previewScrollState.maxValue
                    if (maxScroll > 0 && !previewScrollState.isScrollInProgress) {
                        val downDurationMs = (maxScroll * 28).coerceIn(2500, 30000)
                        previewScrollState.animateScrollTo(
                            value = maxScroll,
                            animationSpec = tween(durationMillis = downDurationMs, easing = LinearEasing)
                        )
                        delay(2000)
                        if (!previewScrollState.isScrollInProgress) {
                            previewScrollState.animateScrollTo(
                                value = 0,
                                animationSpec = tween(durationMillis = 800)
                            )
                        }
                    } else {
                        delay(1000)
                    }
                }
            }

            // Fixed "Live now" header + progress bar (does not scroll with description)
            if (currentProgram != null) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = tr("В эфире:"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = currentProgram.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    val now = System.currentTimeMillis()
                    val total = (currentProgram.endTime - currentProgram.startTime).coerceAtLeast(1)
                    val elapsed = (now - currentProgram.startTime).coerceIn(0, total)
                    val progress = elapsed.toFloat() / total

                    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            timeFmt.format(Date(currentProgram.startTime)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            timeFmt.format(Date(currentProgram.endTime)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    EpgProgressBar(
                        progress = progress.coerceIn(0f, 1f),
                        style = epgProgressStyle,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .padding(vertical = 1.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }

                // Only the description scrolls
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(previewScrollState)
                ) {
                    if (!currentProgram.description.isNullOrBlank()) {
                        Text(
                            text = currentProgram.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    Text(
                        text = tr("Нет данных телепрограммы"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Fixed "Next" section at the bottom (does not scroll away with description)
            if (nextProgram != null) {
                HorizontalDivider(
                    color = if (isGlass) Color.White.copy(alpha = 0.14f)
                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                )
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = tr("Далее:"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = nextProgram.title,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = if (isGlass) Color.White.copy(alpha = 0.92f) else MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}