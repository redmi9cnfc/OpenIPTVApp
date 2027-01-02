package com.kraftplay.openiptv.ui.main

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.List
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.kraftplay.openiptv.model.EpgProgram
import com.kraftplay.openiptv.model.IptvChannel
import com.kraftplay.openiptv.service.SharedPlayerManager
import com.kraftplay.openiptv.ui.InPageDialog
import com.kraftplay.openiptv.ui.LocalLiquidGlassType
import com.kraftplay.openiptv.ui.LocalUiStyle
import com.kraftplay.openiptv.ui.liquidGlass
import com.kraftplay.openiptv.ui.tr
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Stable
class AudioMiniPlayerState {
    var currentIndex by mutableIntStateOf(0)
    var isPlaying by mutableStateOf(false)
    var isStopped by mutableStateOf(true)
    var isMuted by mutableStateOf(false)
    var isShuffle by mutableStateOf(false)
    var showAllDialog by mutableStateOf(false)
    var isDockedInTopBar by mutableStateOf(true)
    var artSeed by mutableIntStateOf(1024)
    var sleepMinutes by mutableIntStateOf(0)
    var sleepRemainingSec by mutableIntStateOf(0)
    var pausedByPreviewAudio by mutableStateOf(false)
    var wasPlayingBeforeChannel by mutableStateOf(false)

    fun currentChannel(channels: List<IptvChannel>): IptvChannel? {
        if (channels.isEmpty()) return null
        return channels.getOrNull(currentIndex.coerceIn(0, channels.lastIndex))
    }

    fun playChannelAt(
        context: android.content.Context,
        channels: List<IptvChannel>,
        index: Int,
        bufferingLevel: String
    ) {
        if (channels.isEmpty()) return
        val safeIdx = ((index % channels.size) + channels.size) % channels.size
        currentIndex = safeIdx
        val ch = channels[safeIdx]
        artSeed = abs(ch.url.hashCode()) % 100_000
        val player = SharedPlayerManager.getOrCreatePlayer(context, bufferingLevel)
        player.volume = if (isMuted) 0f else 1f
        SharedPlayerManager.playStream(
            context = context,
            streamUrl = ch.url,
            channel = ch,
            allChannels = channels,
            bufferingLevel = bufferingLevel
        )
        isPlaying = true
        isStopped = false
        pausedByPreviewAudio = false
    }

    fun stopPlayback(context: android.content.Context, bufferingLevel: String) {
        val player = SharedPlayerManager.getOrCreatePlayer(context, bufferingLevel)
        runCatching { player.stop() }
        isPlaying = false
        isStopped = true
        pausedByPreviewAudio = false
        wasPlayingBeforeChannel = false
    }

    fun pauseForPreviewAudio(context: android.content.Context, bufferingLevel: String) {
        if (isPlaying && !isStopped) {
            val player = SharedPlayerManager.getOrCreatePlayer(context, bufferingLevel)
            runCatching { player.pause() }
            isPlaying = false
            pausedByPreviewAudio = true
        }
    }

    fun resumeAfterPreviewAudio(context: android.content.Context, bufferingLevel: String) {
        if (pausedByPreviewAudio && !isStopped && !wasPlayingBeforeChannel) {
            val player = SharedPlayerManager.getOrCreatePlayer(context, bufferingLevel)
            player.volume = if (isMuted) 0f else 1f
            runCatching { player.play() }
            isPlaying = true
            pausedByPreviewAudio = false
        }
    }

    fun pauseForChannel(context: android.content.Context, bufferingLevel: String) {
        val shouldResume = (isPlaying || pausedByPreviewAudio) && !isStopped
        wasPlayingBeforeChannel = shouldResume
        pausedByPreviewAudio = false
        if (isPlaying) {
            val player = SharedPlayerManager.getOrCreatePlayer(context, bufferingLevel)
            runCatching { player.pause() }
            isPlaying = false
        }
    }

    fun resumeAfterChannelIfNeeded(
        context: android.content.Context,
        channels: List<IptvChannel>,
        bufferingLevel: String
    ) {
        if (wasPlayingBeforeChannel) {
            wasPlayingBeforeChannel = false
            if (channels.isNotEmpty()) {
                playChannelAt(context, channels, currentIndex, bufferingLevel)
            }
        }
    }

    fun togglePlayPause(
        context: android.content.Context,
        channels: List<IptvChannel>,
        bufferingLevel: String
    ) {
        pausedByPreviewAudio = false
        val player = SharedPlayerManager.getOrCreatePlayer(context, bufferingLevel)
        if (isStopped) {
            playChannelAt(context, channels, currentIndex, bufferingLevel)
        } else if (isPlaying) {
            runCatching { player.pause() }
            isPlaying = false
        } else {
            player.volume = if (isMuted) 0f else 1f
            runCatching { player.play() }
            isPlaying = true
        }
    }

    fun nextChannel(
        context: android.content.Context,
        channels: List<IptvChannel>,
        bufferingLevel: String
    ) {
        if (channels.isEmpty()) return
        if (isShuffle && channels.size > 1) {
            var next = currentIndex
            repeat(5) {
                val candidate = Random.nextInt(channels.size)
                if (candidate != currentIndex) {
                    next = candidate
                    return@repeat
                }
            }
            playChannelAt(context, channels, next, bufferingLevel)
        } else {
            playChannelAt(context, channels, currentIndex + 1, bufferingLevel)
        }
    }

    fun prevChannel(
        context: android.content.Context,
        channels: List<IptvChannel>,
        bufferingLevel: String
    ) {
        playChannelAt(context, channels, currentIndex - 1, bufferingLevel)
    }

    fun toggleMute(context: android.content.Context, bufferingLevel: String) {
        isMuted = !isMuted
        val player = SharedPlayerManager.getOrCreatePlayer(context, bufferingLevel)
        player.volume = if (isMuted) 0f else 1f
    }

    fun cycleSleepTimer() {
        sleepMinutes = when (sleepMinutes) {
            0 -> 15
            15 -> 30
            30 -> 60
            else -> 0
        }
    }

    fun refreshCover() {
        artSeed = Random.nextInt(1, 999_999)
    }
}

private val sharedAudioMiniPlayerState = AudioMiniPlayerState()

@Composable
fun rememberAudioMiniPlayerState(): AudioMiniPlayerState = sharedAudioMiniPlayerState

fun getSharedAudioMiniPlayerState(): AudioMiniPlayerState = sharedAudioMiniPlayerState

@Composable
fun AudioMiniPlayerEffects(
    state: AudioMiniPlayerState,
    audioChannels: List<IptvChannel>,
    currentPrograms: Map<String, EpgProgram?>,
    bufferingLevel: String
) {
    val context = LocalContext.current

    LaunchedEffect(state.sleepMinutes, state.isPlaying) {
        if (state.sleepMinutes > 0 && state.isPlaying) {
            state.sleepRemainingSec = state.sleepMinutes * 60
            while (state.sleepRemainingSec > 0 && state.isPlaying) {
                delay(1000)
                state.sleepRemainingSec -= 1
            }
            if (state.sleepRemainingSec == 0 && state.sleepMinutes > 0) {
                state.stopPlayback(context, bufferingLevel)
                state.sleepMinutes = 0
            }
        } else if (state.sleepMinutes == 0) {
            state.sleepRemainingSec = 0
        }
    }

    if (state.showAllDialog) {
        InPageDialog(
            onDismissRequest = { state.showAllDialog = false },
            title = {
                Text(
                    text = tr("Аудио-каналы ({0})", audioChannels.size),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    itemsIndexed(
                        items = audioChannels,
                        key = { idx, ch -> "${ch.url}_$idx" }
                    ) { idx, ch ->
                        val isCurrent = idx == state.currentIndex && !state.isStopped
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                    else Color.Transparent
                                )
                                .clickable {
                                    state.playChannelAt(context, audioChannels, idx, bufferingLevel)
                                    state.showAllDialog = false
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (isCurrent && state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.Radio,
                                contentDescription = null,
                                tint = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = ch.name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                val subtitle = currentPrograms[ch.url]?.title ?: ch.category
                                if (!subtitle.isNullOrBlank()) {
                                    Text(
                                        text = subtitle,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (ch.isFavorite) {
                                Icon(
                                    imageVector = Icons.Rounded.Favorite,
                                    contentDescription = null,
                                    tint = Color(0xFFEF4444),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { state.showAllDialog = false }) {
                    Text(tr("Закрыть"))
                }
            }
        )
    }
}

/**
 * Compact audio mini-player embedded right inside the top bar.
 * Includes a pop-down button to expand it below the top bar above folders.
 */
@Composable
fun AudioMiniPlayerTopBarChip(
    state: AudioMiniPlayerState,
    audioChannels: List<IptvChannel>,
    bufferingLevel: String = "Standard",
    onOpenChannel: (IptvChannel) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val currentChannel = state.currentChannel(audioChannels) ?: return
    val context = LocalContext.current
    val isGlass = LocalUiStyle.current == "LiquidGlass"
    val glassType = LocalLiquidGlassType.current
    val chipShape = RoundedCornerShape(16.dp)

    val artUrl = "https://picsum.photos/seed/${state.artSeed}/120/120"
    val artRequest = remember(artUrl) {
        ImageRequest.Builder(context)
            .data(artUrl)
            .crossfade(true)
            .build()
    }

    Surface(
        shape = chipShape,
        color = if (isGlass) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.9f),
        modifier = modifier
            .padding(horizontal = 4.dp)
            .then(
                if (isGlass) {
                    Modifier.liquidGlass(shape = chipShape, glassType = glassType, cornerRadiusDp = 16.dp)
                } else {
                    Modifier.border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                        shape = chipShape
                    )
                }
            )
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f))
                    .clickable { state.refreshCover() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Radio,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
                AsyncImage(
                    model = artRequest,
                    contentDescription = currentChannel.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (state.isPlaying) {
                MiniEqualizerBars(
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(width = 12.dp, height = 10.dp)
                )
            }

            Text(
                text = currentChannel.name,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 110.dp)
            )

            MiniPlayerIconButton(
                icon = Icons.Rounded.SkipPrevious,
                contentDescription = tr("Назад"),
                sizeDp = 26,
                iconSizeDp = 15,
                onClick = { state.prevChannel(context, audioChannels, bufferingLevel) }
            )
            MiniPlayerIconButton(
                icon = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (state.isPlaying) tr("Пауза") else tr("Воспроизвести"),
                tint = MaterialTheme.colorScheme.primary,
                highlighted = true,
                sizeDp = 26,
                iconSizeDp = 16,
                onClick = { state.togglePlayPause(context, audioChannels, bufferingLevel) }
            )
            MiniPlayerIconButton(
                icon = Icons.Rounded.Stop,
                contentDescription = tr("Остановить"),
                sizeDp = 26,
                iconSizeDp = 15,
                onClick = { state.stopPlayback(context, bufferingLevel) }
            )
            MiniPlayerIconButton(
                icon = Icons.Rounded.SkipNext,
                contentDescription = tr("Вперёд"),
                sizeDp = 26,
                iconSizeDp = 15,
                onClick = { state.nextChannel(context, audioChannels, bufferingLevel) }
            )
            MiniPlayerIconButton(
                icon = Icons.Rounded.List,
                contentDescription = tr("Все аудио-каналы"),
                tint = MaterialTheme.colorScheme.primary,
                sizeDp = 26,
                iconSizeDp = 15,
                onClick = { state.showAllDialog = true }
            )
            MiniPlayerIconButton(
                icon = Icons.Rounded.Fullscreen,
                contentDescription = tr("Полный экран"),
                tint = MaterialTheme.colorScheme.primary,
                sizeDp = 26,
                iconSizeDp = 16,
                onClick = { onOpenChannel(currentChannel) }
            )
            MiniPlayerIconButton(
                icon = Icons.Rounded.KeyboardArrowDown,
                contentDescription = tr("Вынести вниз"),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                sizeDp = 26,
                iconSizeDp = 16,
                onClick = { state.isDockedInTopBar = false }
            )
        }
    }
}

/**
 * Compact vertical audio mini-player chip docked neatly inside the Left/Right side control bar.
 */
@Composable
fun AudioMiniPlayerSideBarChip(
    state: AudioMiniPlayerState,
    audioChannels: List<IptvChannel>,
    bufferingLevel: String = "Standard",
    onOpenChannel: (IptvChannel) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val currentChannel = state.currentChannel(audioChannels) ?: return
    val context = LocalContext.current
    val isGlass = LocalUiStyle.current == "LiquidGlass"
    val glassType = LocalLiquidGlassType.current
    val chipShape = RoundedCornerShape(14.dp)

    val artUrl = "https://picsum.photos/seed/${state.artSeed}/120/120"
    val artRequest = remember(artUrl) {
        ImageRequest.Builder(context)
            .data(artUrl)
            .crossfade(true)
            .build()
    }

    Surface(
        shape = chipShape,
        color = if (isGlass) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.9f),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 2.dp)
            .then(
                if (isGlass) {
                    Modifier.liquidGlass(shape = chipShape, glassType = glassType, cornerRadiusDp = 14.dp)
                } else {
                    Modifier.border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                        shape = chipShape
                    )
                }
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f))
                    .clickable { state.refreshCover() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Radio,
                    contentDescription = currentChannel.name,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
                AsyncImage(
                    model = artRequest,
                    contentDescription = currentChannel.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                if (state.isPlaying) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.32f)),
                        contentAlignment = Alignment.Center
                    ) {
                        MiniEqualizerBars(
                            color = Color.White,
                            modifier = Modifier.size(width = 12.dp, height = 10.dp)
                        )
                    }
                }
            }

            MiniPlayerIconButton(
                icon = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (state.isPlaying) tr("Пауза") else tr("Воспроизвести"),
                tint = MaterialTheme.colorScheme.primary,
                highlighted = true,
                sizeDp = 26,
                iconSizeDp = 15,
                onClick = { state.togglePlayPause(context, audioChannels, bufferingLevel) }
            )
            MiniPlayerIconButton(
                icon = Icons.Rounded.SkipPrevious,
                contentDescription = tr("Назад"),
                sizeDp = 24,
                iconSizeDp = 14,
                onClick = { state.prevChannel(context, audioChannels, bufferingLevel) }
            )
            MiniPlayerIconButton(
                icon = Icons.Rounded.SkipNext,
                contentDescription = tr("Вперёд"),
                sizeDp = 24,
                iconSizeDp = 14,
                onClick = { state.nextChannel(context, audioChannels, bufferingLevel) }
            )
            MiniPlayerIconButton(
                icon = Icons.Rounded.Stop,
                contentDescription = tr("Остановить"),
                sizeDp = 24,
                iconSizeDp = 14,
                onClick = { state.stopPlayback(context, bufferingLevel) }
            )
            MiniPlayerIconButton(
                icon = Icons.Rounded.List,
                contentDescription = tr("Все аудио-каналы"),
                tint = MaterialTheme.colorScheme.primary,
                sizeDp = 24,
                iconSizeDp = 14,
                onClick = { state.showAllDialog = true }
            )
            MiniPlayerIconButton(
                icon = Icons.Rounded.Fullscreen,
                contentDescription = tr("Полный экран"),
                tint = MaterialTheme.colorScheme.primary,
                sizeDp = 24,
                iconSizeDp = 14,
                onClick = { onOpenChannel(currentChannel) }
            )
            MiniPlayerIconButton(
                icon = Icons.Rounded.KeyboardArrowDown,
                contentDescription = tr("Вынести вниз"),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                sizeDp = 24,
                iconSizeDp = 14,
                onClick = { state.isDockedInTopBar = false }
            )
        }
    }
}

/**
 * Full-width audio mini-player shown below the top bar (above folders/categories)
 * when popped down. Automatically adapts to a clean 2-row layout in portrait mode.
 */
@Composable
fun AudioMiniPlayerBar(
    state: AudioMiniPlayerState,
    audioChannels: List<IptvChannel>,
    currentPrograms: Map<String, EpgProgram?>,
    bufferingLevel: String = "Standard",
    onToggleFavorite: (String) -> Unit,
    onOpenChannel: (IptvChannel) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val currentChannel = state.currentChannel(audioChannels) ?: return
    val context = LocalContext.current
    val isGlass = LocalUiStyle.current == "LiquidGlass"
    val glassType = LocalLiquidGlassType.current

    val barShape = RoundedCornerShape(if (isGlass) 20.dp else 16.dp)
    val artUrl = "https://picsum.photos/seed/${state.artSeed}/240/240"
    val artRequest = remember(artUrl) {
        ImageRequest.Builder(context)
            .data(artUrl)
            .crossfade(true)
            .build()
    }
    val epgTitle = currentPrograms[currentChannel.url]?.title?.takeIf { it.isNotBlank() }

    Surface(
        shape = barShape,
        color = if (isGlass) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = if (isGlass) 0.dp else 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .then(
                if (isGlass) {
                    Modifier.liquidGlass(
                        shape = barShape,
                        glassType = glassType,
                        cornerRadiusDp = 20.dp
                    )
                } else {
                    Modifier.border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        shape = barShape
                    )
                }
            )
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            val containerMaxWidth = maxWidth
            val isPortraitCompact = containerMaxWidth < 560.dp
            val isLandscapeCompact = containerMaxWidth in 560.dp..839.dp

            val coverBox: @Composable () -> Unit = {
                Box(
                    modifier = Modifier
                        .size(if (isPortraitCompact) 40.dp else 44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f))
                        .clickable { state.refreshCover() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Radio,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                        modifier = Modifier.size(20.dp)
                    )
                    AsyncImage(
                        model = artRequest,
                        contentDescription = currentChannel.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            val infoColumn: @Composable (Modifier) -> Unit = { mod ->
                Column(
                    modifier = mod,
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    when {
                                        state.isPlaying -> Color(0xFF10B981).copy(alpha = 0.22f)
                                        state.isStopped -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                                        else -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.22f)
                                    }
                                )
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = when {
                                    state.isPlaying -> "LIVE"
                                    state.isStopped -> tr("СТОП")
                                    else -> tr("ПАУЗА")
                                },
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = when {
                                    state.isPlaying -> Color(0xFF34D399)
                                    state.isStopped -> MaterialTheme.colorScheme.onSurfaceVariant
                                    else -> MaterialTheme.colorScheme.tertiary
                                }
                            )
                        }
                        Text(
                            text = currentChannel.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (state.isPlaying) {
                            MiniEqualizerBars(
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(width = 16.dp, height = 12.dp)
                            )
                        }
                    }
                    Text(
                        text = epgTitle
                            ?: currentChannel.category?.takeIf { it.isNotBlank() }
                            ?: "${tr("Аудио поток")} · ${state.currentIndex + 1}/${audioChannels.size}",
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            val controlsRow: @Composable (Modifier) -> Unit = { mod ->
                Row(
                    modifier = mod,
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    MiniPlayerIconButton(
                        icon = Icons.Rounded.SkipPrevious,
                        contentDescription = tr("Назад"),
                        onClick = { state.prevChannel(context, audioChannels, bufferingLevel) }
                    )
                    MiniPlayerIconButton(
                        icon = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (state.isPlaying) tr("Пауза") else tr("Воспроизвести"),
                        tint = MaterialTheme.colorScheme.primary,
                        highlighted = true,
                        onClick = { state.togglePlayPause(context, audioChannels, bufferingLevel) }
                    )
                    MiniPlayerIconButton(
                        icon = Icons.Rounded.Stop,
                        contentDescription = tr("Остановить"),
                        onClick = { state.stopPlayback(context, bufferingLevel) }
                    )
                    MiniPlayerIconButton(
                        icon = Icons.Rounded.SkipNext,
                        contentDescription = tr("Вперёд"),
                        onClick = { state.nextChannel(context, audioChannels, bufferingLevel) }
                    )
                    MiniPlayerIconButton(
                        icon = Icons.Rounded.Fullscreen,
                        contentDescription = tr("Полный экран"),
                        tint = MaterialTheme.colorScheme.primary,
                        onClick = { onOpenChannel(currentChannel) }
                    )
                    MiniPlayerIconButton(
                        icon = if (currentChannel.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = tr("Избранное"),
                        tint = if (currentChannel.isFavorite) Color(0xFFEF4444) else MaterialTheme.colorScheme.onSurfaceVariant,
                        onClick = { onToggleFavorite(currentChannel.url) }
                    )
                    MiniPlayerIconButton(
                        icon = if (state.isMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                        contentDescription = if (state.isMuted) tr("Включить звук") else tr("Выключить звук"),
                        tint = if (state.isMuted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        onClick = { state.toggleMute(context, bufferingLevel) }
                    )
                    MiniPlayerIconButton(
                        icon = Icons.Rounded.Shuffle,
                        contentDescription = tr("Перемешивать"),
                        tint = if (state.isShuffle) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        onClick = { state.isShuffle = !state.isShuffle }
                    )
                    MiniPlayerIconButton(
                        icon = Icons.Rounded.Timer,
                        contentDescription = tr("Таймер сна"),
                        tint = if (state.sleepMinutes > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        badge = if (state.sleepRemainingSec > 0) "${(state.sleepRemainingSec + 59) / 60}m" else null,
                        onClick = { state.cycleSleepTimer() }
                    )
                    MiniPlayerIconButton(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = tr("Обновить обложку"),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        onClick = { state.refreshCover() }
                    )
                    MiniPlayerIconButton(
                        icon = Icons.Rounded.List,
                        contentDescription = tr("Все аудио-каналы"),
                        tint = MaterialTheme.colorScheme.primary,
                        onClick = { state.showAllDialog = true }
                    )
                    MiniPlayerIconButton(
                        icon = Icons.Rounded.KeyboardArrowUp,
                        contentDescription = tr("Вернуть в верхнюю панель"),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        onClick = { state.isDockedInTopBar = true }
                    )
                }
            }

            if (isPortraitCompact) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        coverBox()
                        infoColumn(Modifier.weight(1f))
                    }
                    controlsRow(
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    )
                }
            } else if (isLandscapeCompact) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    coverBox()
                    infoColumn(Modifier.weight(1f))
                    controlsRow(
                        Modifier
                            .widthIn(max = containerMaxWidth * 0.58f)
                            .horizontalScroll(rememberScrollState())
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    coverBox()
                    infoColumn(Modifier.weight(1f))
                    controlsRow(Modifier)
                }
            }
        }
    }
}

@Composable
private fun MiniPlayerIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    highlighted: Boolean = false,
    sizeDp: Int = 34,
    iconSizeDp: Int = 19,
    badge: String? = null,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val isCompact = sizeDp <= 28
    Box(contentAlignment = Alignment.Center) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
                .background(
                    when {
                        isFocused -> MaterialTheme.colorScheme.primary.copy(alpha = if (isCompact) 0.18f else 0.22f)
                        highlighted -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        else -> Color.Transparent
                    }
                )
                .border(
                    width = if (isFocused) (if (isCompact) 1.dp else 1.5.dp) else 0.dp,
                    color = if (isFocused) MaterialTheme.colorScheme.primary else Color.Transparent,
                    shape = CircleShape
                )
                .onFocusChanged { isFocused = it.isFocused }
                .focusable()
                .clickable(onClick = onClick)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(iconSizeDp.dp)
            )
        }
        if (badge != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.primary)
                    .padding(horizontal = 2.dp)
            ) {
                Text(
                    text = badge,
                    fontSize = 7.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    }
}

@Composable
fun MiniEqualizerBars(
    color: Color,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "miniEq")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "eqPhase"
    )
    Canvas(modifier = modifier) {
        val bars = 4
        val gap = size.width * 0.12f
        val barWidth = (size.width - gap * (bars - 1)) / bars
        for (i in 0 until bars) {
            val hFactor = (0.3f + 0.65f * abs(sin(phase + i * 1.15f))).coerceIn(0.2f, 1f)
            val barH = size.height * hFactor
            val x = i * (barWidth + gap) + barWidth / 2f
            drawLine(
                color = color,
                start = Offset(x, size.height),
                end = Offset(x, size.height - barH),
                strokeWidth = barWidth,
                cap = StrokeCap.Round
            )
        }
    }
}

/**
 * Animated iridescent aurora & flowing wave background for audio-only channels
 * in full-screen PlayerScreen.
 */
@Composable
fun AudioVisualizerBackground(
    primaryColor: Color = MaterialTheme.colorScheme.primary,
    secondaryColor: Color = MaterialTheme.colorScheme.tertiary,
    tertiaryColor: Color = Color(0xFF7CE8FF),
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "audioVisualizerBg")
    val t by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "audioBgTime"
    )
    val pulse = 1.0f + 0.14f * sin(t)

    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF070A12),
                    Color(0xFF0D1324),
                    Color(0xFF06080F)
                )
            )
        )

        val w = size.width
        val h = size.height
        val baseRadius = minOf(w, h) * 0.45f * pulse

        // All multipliers of t are exact integers so t = 2π seamlessly equals t = 0
        val orb1 = Offset(
            x = w * (0.28f + 0.18f * cos(t)),
            y = h * (0.35f + 0.16f * sin(t * 2f))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(primaryColor.copy(alpha = 0.42f), Color.Transparent),
                center = orb1,
                radius = baseRadius
            ),
            radius = baseRadius,
            center = orb1
        )

        val orb2 = Offset(
            x = w * (0.72f + 0.16f * sin(t)),
            y = h * (0.62f + 0.18f * cos(t * 2f))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(secondaryColor.copy(alpha = 0.38f), Color.Transparent),
                center = orb2,
                radius = baseRadius * 0.92f
            ),
            radius = baseRadius * 0.92f,
            center = orb2
        )

        val orb3 = Offset(
            x = w * (0.50f + 0.24f * cos(t + 2f)),
            y = h * (0.50f + 0.22f * sin(t * 2f + 1f))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(tertiaryColor.copy(alpha = 0.24f), Color.Transparent),
                center = orb3,
                radius = baseRadius * 0.8f
            ),
            radius = baseRadius * 0.8f,
            center = orb3
        )

        val waveColors = listOf(
            primaryColor.copy(alpha = 0.28f),
            tertiaryColor.copy(alpha = 0.22f),
            secondaryColor.copy(alpha = 0.24f)
        )
        waveColors.forEachIndexed { idx, waveColor ->
            val path = Path()
            val amp = h * (0.045f + idx * 0.015f)
            val centerY = h * (0.52f + (idx - 1) * 0.08f)
            val freq = (idx + 2).toFloat()
            val speed = t * (idx + 1).toFloat()
            val steps = 48
            for (s in 0..steps) {
                val px = (s.toFloat() / steps) * w
                val norm = (s.toFloat() / steps) * (2f * PI.toFloat())
                val py = centerY + sin(norm * freq + speed) * amp
                if (s == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            drawPath(
                path = path,
                color = waveColor,
                style = Stroke(width = (3f - idx * 0.5f).dp.toPx(), cap = StrokeCap.Round)
            )
        }
    }
}
