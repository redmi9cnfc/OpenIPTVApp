package com.kraftplay.openiptv.ui.player

import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.kraftplay.openiptv.model.EpgProgram
import com.kraftplay.openiptv.model.IptvChannel
import com.kraftplay.openiptv.ui.tr
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val CATEGORY_ALL = "__ALL__"
private const val CATEGORY_FAVORITES = "__FAVORITES__"

/**
 * OTT Navigator-style semi-transparent horizontal EPG timeline overlay
 * shown over the bottom of the player when pressing D-pad DOWN.
 */
@Composable
fun PlayerEpgTimelineOverlay(
    channelName: String,
    programs: List<EpgProgram>,
    hasCatchup: Boolean,
    onPlayArchive: (EpgProgram) -> Unit,
    onJumpToLive: () -> Unit,
    onDismiss: () -> Unit,
    isArchivePlayback: Boolean = false,
    archiveStartTimeMs: Long? = null,
    modifier: Modifier = Modifier
) {
    val now = remember(programs) { System.currentTimeMillis() }
    val sortedPrograms = remember(programs) {
        programs.sortedBy { it.startTime }.distinctBy { "${it.startTime}_${it.title}" }
    }
    val currentIndex = remember(sortedPrograms, now, isArchivePlayback, archiveStartTimeMs) {
        val archiveIdx = if (isArchivePlayback && archiveStartTimeMs != null) {
            sortedPrograms.indexOfFirst { archiveStartTimeMs in it.startTime..it.endTime }
        } else -1
        val liveIdx = sortedPrograms.indexOfFirst { now in it.startTime..it.endTime }
        when {
            archiveIdx >= 0 -> archiveIdx
            liveIdx >= 0 -> liveIdx
            else -> sortedPrograms.indexOfFirst { it.startTime >= now }.takeIf { it >= 0 }
                ?: (sortedPrograms.size - 1).coerceAtLeast(0)
        }
    }

    val listState = rememberLazyListState()
    val initialFocusRequester = remember { FocusRequester() }
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    LaunchedEffect(sortedPrograms.size, currentIndex) {
        if (sortedPrograms.isNotEmpty()) {
            listState.scrollToItem(currentIndex.coerceIn(0, sortedPrograms.lastIndex))
            runCatching { initialFocusRequester.requestFocus() }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.45f),
                        Color.Black.copy(alpha = 0.72f)
                    )
                )
            )
            .onPreviewKeyEvent { event ->
                if (event.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                    when (event.nativeKeyEvent.keyCode) {
                        KeyEvent.KEYCODE_DPAD_UP,
                        KeyEvent.KEYCODE_BACK,
                        KeyEvent.KEYCODE_ESCAPE -> {
                            onDismiss()
                            true
                        }
                        else -> false
                    }
                } else {
                    false
                }
            }
            .padding(top = 28.dp, bottom = 20.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "$channelName • ${tr("Телепрограмма")}",
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = tr("▲ / Назад — закрыть"),
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 11.sp
                )
            }

            if (sortedPrograms.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 14.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black.copy(alpha = 0.45f))
                        .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(16.dp))
                        .padding(20.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = tr("Нет данных телепрограммы"),
                        color = Color.White.copy(alpha = 0.8f),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else {
                LazyRow(
                    state = listState,
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    itemsIndexed(
                        items = sortedPrograms,
                        key = { index, prog -> "${prog.startTime}_${prog.endTime}_$index" }
                    ) { index, program ->
                        val isLive = now in program.startTime..program.endTime
                        val isPast = program.endTime <= now
                        val isWatchingArchive = isArchivePlayback && archiveStartTimeMs != null &&
                            archiveStartTimeMs in program.startTime..program.endTime
                        val isFocusedTarget = index == currentIndex

                        EpgTimelineCard(
                            program = program,
                            timeRange = "${timeFmt.format(Date(program.startTime))} – ${timeFmt.format(Date(program.endTime))}",
                            isLive = isLive,
                            isPast = isPast,
                            isWatchingArchive = isWatchingArchive,
                            hasCatchup = hasCatchup,
                            nowMs = now,
                            modifier = if (isFocusedTarget) Modifier.focusRequester(initialFocusRequester) else Modifier,
                            onClick = {
                                when {
                                    isLive -> onJumpToLive()
                                    isPast && hasCatchup -> onPlayArchive(program)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EpgTimelineCard(
    program: EpgProgram,
    timeRange: String,
    isLive: Boolean,
    isPast: Boolean,
    isWatchingArchive: Boolean = false,
    hasCatchup: Boolean,
    nowMs: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)
    val archiveAccent = Color(0xFFFFA726)
    val liveAccent = Color(0xFFE53935)
    val bgColor = when {
        isFocused -> Color.White.copy(alpha = 0.22f)
        isWatchingArchive -> archiveAccent.copy(alpha = 0.26f)
        isLive -> liveAccent.copy(alpha = 0.26f)
        else -> Color.Black.copy(alpha = 0.45f)
    }
    val borderColor = when {
        isFocused -> Color.White
        isWatchingArchive -> archiveAccent
        isLive -> liveAccent
        else -> Color.White.copy(alpha = 0.2f)
    }

    Column(
        modifier = modifier
            .width(236.dp)
            .height(118.dp)
            .scale(if (isFocused) 1.05f else 1f)
            .clip(shape)
            .background(bgColor)
            .border(if (isFocused) 2.5.dp else if (isWatchingArchive || isLive) 1.8.dp else 1.dp, borderColor, shape)
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = timeRange,
                color = when {
                    isWatchingArchive -> archiveAccent
                    isLive -> liveAccent
                    else -> Color.White.copy(alpha = 0.85f)
                },
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
            when {
                isWatchingArchive -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(archiveAccent.copy(alpha = 0.9f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = tr("СМОТРИТЕ"),
                            color = Color.Black,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
                isLive -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(liveAccent.copy(alpha = 0.9f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LiveTv,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = tr("В ЭФИРЕ"),
                            color = Color.White,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
                isPast && hasCatchup -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.75f),
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = tr("Архив"),
                            color = Color.White.copy(alpha = 0.75f),
                            fontSize = 10.sp
                        )
                    }
                }
                isPast -> {
                    Text(
                        text = tr("Прошла"),
                        color = Color.White.copy(alpha = 0.5f),
                        fontSize = 10.sp
                    )
                }
                else -> {
                    Text(
                        text = tr("Далее"),
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 10.sp
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = program.title,
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 16.sp
            )
            if (!program.description.isNullOrBlank()) {
                Text(
                    text = program.description,
                    color = Color.White.copy(alpha = 0.68f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (isLive) {
            val total = (program.endTime - program.startTime).coerceAtLeast(1L)
            val progress = ((nowMs - program.startTime).toFloat() / total.toFloat()).coerceIn(0f, 1f)
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape),
                color = MaterialTheme.colorScheme.primary,
                trackColor = Color.White.copy(alpha = 0.25f)
            )
        } else {
            Spacer(Modifier.height(3.dp))
        }
    }
}

/**
 * OTT Navigator-style semi-transparent folders & channels quick-switcher overlay
 * shown over the top of the player when pressing D-pad UP.
 */
@Composable
fun PlayerQuickChannelsOverlay(
    allChannels: List<IptvChannel>,
    currentChannelUrl: String,
    currentPrograms: Map<String, EpgProgram?>,
    onSelectChannel: (IptvChannel) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val categories = remember(allChannels) {
        val unique = allChannels.mapNotNull { it.category?.takeIf { c -> c.isNotBlank() } }
            .distinct()
        buildList {
            add(CATEGORY_ALL)
            if (allChannels.any { it.isFavorite }) add(CATEGORY_FAVORITES)
            addAll(unique)
        }
    }

    val initialCategory = remember(currentChannelUrl, allChannels) {
        allChannels.find { it.url == currentChannelUrl }?.category?.takeIf { it.isNotBlank() }
            ?: CATEGORY_ALL
    }
    var selectedCategory by remember { mutableStateOf(initialCategory) }

    val filteredChannels = remember(allChannels, selectedCategory) {
        when (selectedCategory) {
            CATEGORY_ALL -> allChannels
            CATEGORY_FAVORITES -> allChannels.filter { it.isFavorite }
            else -> allChannels.filter { it.category == selectedCategory }
        }
    }

    val channelListState = rememberLazyListState()
    val currentChannelIndex = remember(filteredChannels, currentChannelUrl) {
        filteredChannels.indexOfFirst { it.url == currentChannelUrl }.coerceAtLeast(0)
    }
    val initialChannelFocusRequester = remember { FocusRequester() }
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    LaunchedEffect(selectedCategory, filteredChannels.size) {
        if (filteredChannels.isNotEmpty()) {
            val targetIdx = currentChannelIndex.coerceIn(0, filteredChannels.lastIndex)
            channelListState.scrollToItem(targetIdx)
            runCatching { initialChannelFocusRequester.requestFocus() }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.74f),
                        Color.Black.copy(alpha = 0.45f),
                        Color.Transparent
                    )
                )
            )
            .onPreviewKeyEvent { event ->
                if (event.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                    when (event.nativeKeyEvent.keyCode) {
                        KeyEvent.KEYCODE_BACK,
                        KeyEvent.KEYCODE_ESCAPE -> {
                            onDismiss()
                            true
                        }
                        else -> false
                    }
                } else {
                    false
                }
            }
            .padding(top = 18.dp, bottom = 28.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = tr("Папки и каналы"),
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = tr("▼ / Назад — закрыть"),
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 11.sp
                )
            }

            // Categories / Folders row
            LazyRow(
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(
                    items = categories,
                    key = { index, cat -> "cat_${cat}_$index" }
                ) { _, cat ->
                    val label = when (cat) {
                        CATEGORY_ALL -> tr("Все каналы")
                        CATEGORY_FAVORITES -> tr("Избранное")
                        else -> cat
                    }
                    val icon = if (cat == CATEGORY_FAVORITES) Icons.Rounded.Star else Icons.Rounded.Folder
                    QuickFolderChip(
                        label = label,
                        icon = icon,
                        isSelected = cat == selectedCategory,
                        onClick = { selectedCategory = cat }
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            // Channels row (pressing D-pad DOWN closes the overlay)
            LazyRow(
                state = channelListState,
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.onPreviewKeyEvent { event ->
                    if (event.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                        event.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_DOWN
                    ) {
                        onDismiss()
                        true
                    } else {
                        false
                    }
                }
            ) {
                itemsIndexed(
                    items = filteredChannels,
                    key = { index, ch -> "qch_${ch.url}_$index" }
                ) { index, channel ->
                    val isPlayingNow = channel.url == currentChannelUrl
                    val isFocusTarget = index == currentChannelIndex
                    val prog = currentPrograms[channel.url]
                    val progTime = prog?.let {
                        "${timeFmt.format(Date(it.startTime))}–${timeFmt.format(Date(it.endTime))}"
                    }
                    QuickChannelCard(
                        channel = channel,
                        programTitle = prog?.title,
                        programTime = progTime,
                        isPlayingNow = isPlayingNow,
                        modifier = if (isFocusTarget) Modifier.focusRequester(initialChannelFocusRequester) else Modifier,
                        onClick = {
                            onSelectChannel(channel)
                            if (!channel.isLocked) onDismiss()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickFolderChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = CircleShape
    val bgColor = when {
        isFocused -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
        isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
        else -> Color.Black.copy(alpha = 0.38f)
    }
    val borderColor = when {
        isFocused -> Color.White
        isSelected -> MaterialTheme.colorScheme.primary
        else -> Color.White.copy(alpha = 0.22f)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .scale(if (isFocused) 1.06f else 1f)
            .clip(shape)
            .background(bgColor)
            .border(if (isFocused) 2.dp else 1.dp, borderColor, shape)
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isSelected || isFocused) Color.White else Color.White.copy(alpha = 0.78f),
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = label,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = if (isSelected || isFocused) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun QuickChannelCard(
    channel: IptvChannel,
    programTitle: String?,
    programTime: String?,
    isPlayingNow: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)
    val bgColor = when {
        isFocused -> Color.Black.copy(alpha = 0.72f)
        isPlayingNow -> MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
        else -> Color.Black.copy(alpha = 0.42f)
    }
    val borderColor = when {
        isFocused -> MaterialTheme.colorScheme.primary
        isPlayingNow -> MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)
        else -> Color.White.copy(alpha = 0.2f)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .width(210.dp)
            .height(74.dp)
            .scale(if (isFocused) 1.05f else 1f)
            .clip(shape)
            .background(bgColor)
            .border(if (isFocused) 2.dp else 1.dp, borderColor, shape)
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        if (!channel.logoUrl.isNullOrBlank()) {
            AsyncImage(
                model = channel.logoUrl,
                contentDescription = channel.name,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(8.dp)),
                contentScale = ContentScale.Fit
            )
        } else {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.LiveTv,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = channel.name,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (channel.isLocked) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
            if (!programTitle.isNullOrBlank()) {
                Text(
                    text = programTitle,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.95f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!programTime.isNullOrBlank()) {
                Text(
                    text = programTime,
                    color = Color.White.copy(alpha = 0.62f),
                    fontSize = 10.sp,
                    maxLines = 1
                )
            }
        }
    }
}
