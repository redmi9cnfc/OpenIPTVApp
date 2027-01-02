package com.kraftplay.openiptv.ui.components

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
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
import com.kraftplay.openiptv.ui.I18n
import com.kraftplay.openiptv.ui.LocalLiquidGlassType
import com.kraftplay.openiptv.ui.LocalUiStyle
import com.kraftplay.openiptv.ui.getCategoryDisplayName
import com.kraftplay.openiptv.ui.liquidGlass
import com.kraftplay.openiptv.ui.tr
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private data class EpgDayBucket(
    val key: Long,
    val label: String,
    val programs: List<EpgProgram>
)

private fun startOfDayKey(timeMs: Long): Long {
    val cal = Calendar.getInstance()
    cal.timeInMillis = timeMs
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    return cal.timeInMillis
}

private fun formatDayTabLabel(dayStartMs: Long, todayStartMs: Long, locale: Locale): String {
    val dayDiff = ((dayStartMs - todayStartMs) / 86_400_000L).toInt()
    val dateFmt = SimpleDateFormat("d MMM", locale)
    val shortDate = dateFmt.format(Date(dayStartMs))
    return when (dayDiff) {
        -1 -> "${tr("Вчера")}, $shortDate"
        0 -> "${tr("Сегодня")}, $shortDate"
        1 -> "${tr("Завтра")}, $shortDate"
        else -> {
            val fmt = SimpleDateFormat("EEE, d MMM", locale)
            fmt.format(Date(dayStartMs)).replaceFirstChar {
                if (it.isLowerCase()) it.titlecase(locale) else it.toString()
            }
        }
    }
}

private fun formatDurationMinutes(startMs: Long, endMs: Long): String {
    val mins = ((endMs - startMs) / 60_000L).coerceAtLeast(1L)
    return if (mins >= 60L) {
        val h = mins / 60L
        val m = mins % 60L
        if (m == 0L) tr("{0} ч", h) else tr("{0} ч {1} мин", h, m)
    } else {
        tr("{0} мин", mins)
    }
}

/**
 * TiviMate-inspired full-featured channel EPG guide dialog.
 * Supports D-pad remote navigation, day tabs, live progress tracking,
 * archive playback, reminders, and full Russian/English localization.
 */
@Composable
fun EpgScheduleDialog(
    channel: IptvChannel,
    programs: List<EpgProgram>,
    hasCatchup: Boolean,
    onDismiss: () -> Unit,
    onWatchLive: () -> Unit,
    onPlayArchive: (EpgProgram) -> Unit,
    onSetReminder: (EpgProgram) -> Unit,
    onQuickRewind: ((secondsBack: Long) -> Unit)? = null,
    isCurrentChannelLive: Boolean = false
) {
    BackHandler { onDismiss() }

    val locale = remember(I18n.isEnglish) {
        if (I18n.isEnglish) Locale.ENGLISH else Locale("ru", "RU")
    }
    val timeFormat = remember(locale) { SimpleDateFormat("HH:mm", locale) }
    val fullDateFormat = remember(locale) { SimpleDateFormat("EEEE, d MMMM", locale) }

    val isGlass = LocalUiStyle.current == "LiquidGlass"
    val glassType = LocalLiquidGlassType.current
    val colorScheme = MaterialTheme.colorScheme
    val onBg = if (isGlass) Color.White else colorScheme.onSurface
    val onBgMuted = if (isGlass) Color.White.copy(alpha = 0.72f) else colorScheme.onSurfaceVariant
    val onBgSubtle = if (isGlass) Color.White.copy(alpha = 0.52f) else colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
    val dividerColor = if (isGlass) Color.White.copy(alpha = 0.12f) else colorScheme.outlineVariant.copy(alpha = 0.45f)
    val headerBg = if (isGlass) Color.White.copy(alpha = 0.06f) else colorScheme.surfaceContainerHighest.copy(alpha = 0.55f)
    val footerBg = if (isGlass) Color.White.copy(alpha = 0.04f) else colorScheme.surfaceContainer.copy(alpha = 0.7f)
    val now = remember(programs.size) { System.currentTimeMillis() }
    val todayStart = remember(now) { startOfDayKey(now) }

    val sortedPrograms = remember(programs) {
        programs
            .sortedBy { it.startTime }
            .distinctBy { "${it.startTime}_${it.title}" }
    }

    val dayBuckets = remember(sortedPrograms, todayStart, locale) {
        sortedPrograms
            .groupBy { startOfDayKey(it.startTime) }
            .toSortedMap()
            .map { (dayKey, items) ->
                EpgDayBucket(
                    key = dayKey,
                    label = formatDayTabLabel(dayKey, todayStart, locale),
                    programs = items
                )
            }
    }

    val initialDayIndex = remember(dayBuckets, todayStart, now) {
        val liveDayIdx = dayBuckets.indexOfFirst { bucket ->
            bucket.programs.any { now in it.startTime..it.endTime }
        }
        when {
            liveDayIdx >= 0 -> liveDayIdx
            dayBuckets.indexOfFirst { it.key == todayStart } >= 0 -> dayBuckets.indexOfFirst { it.key == todayStart }
            else -> dayBuckets.indexOfFirst { it.key > todayStart }.takeIf { it >= 0 }
                ?: (dayBuckets.size - 1).coerceAtLeast(0)
        }
    }

    var selectedDayIndex by remember(channel.url, dayBuckets.size) {
        mutableIntStateOf(initialDayIndex.coerceIn(0, (dayBuckets.size - 1).coerceAtLeast(0)))
    }

    val activeBucket = dayBuckets.getOrNull(selectedDayIndex)
    val dayPrograms = activeBucket?.programs.orEmpty()

    val initialProgramIndex = remember(activeBucket?.key, now) {
        val liveIdx = dayPrograms.indexOfFirst { now in it.startTime..it.endTime }
        if (liveIdx >= 0) liveIdx
        else dayPrograms.indexOfFirst { it.startTime >= now }.takeIf { it >= 0 }
            ?: (dayPrograms.size - 1).coerceAtLeast(0)
    }

    var focusedProgram by remember(activeBucket?.key) {
        mutableStateOf(dayPrograms.getOrNull(initialProgramIndex))
    }
    var displayedProgram by remember(activeBucket?.key) {
        mutableStateOf(dayPrograms.getOrNull(initialProgramIndex))
    }
    LaunchedEffect(focusedProgram) {
        delay(110)
        displayedProgram = focusedProgram
    }

    val listState = rememberLazyListState()
    val dayRowState = rememberLazyListState()
    val initialProgramFocus = remember { FocusRequester() }
    val detailActionFocus = remember { FocusRequester() }
    val closeFocus = remember { FocusRequester() }

    LaunchedEffect(activeBucket?.key, dayPrograms.size) {
        if (dayPrograms.isNotEmpty()) {
            val targetIdx = initialProgramIndex.coerceIn(0, dayPrograms.lastIndex)
            focusedProgram = dayPrograms[targetIdx]
            listState.scrollToItem(targetIdx)
            delay(80)
            runCatching { initialProgramFocus.requestFocus() }
        } else {
            delay(80)
            runCatching { closeFocus.requestFocus() }
        }
    }

    LaunchedEffect(selectedDayIndex) {
        if (dayBuckets.isNotEmpty()) {
            dayRowState.animateScrollToItem(selectedDayIndex.coerceIn(0, dayBuckets.lastIndex))
        }
    }

    val cardShape = RoundedCornerShape(if (isGlass) 30.dp else 28.dp)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = if (isGlass) 0.48f else 0.62f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .onPreviewKeyEvent { event ->
                if (event.nativeKeyEvent.action == KeyEvent.ACTION_UP &&
                    (event.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_BACK ||
                        event.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ESCAPE)
                ) {
                    onDismiss()
                    true
                } else {
                    false
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val isCompactScreen = maxWidth < 680.dp
        Surface(
            shape = cardShape,
            color = if (isGlass) Color(0xFF0B111C).copy(alpha = 0.62f) else colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
            border = if (isGlass) null else BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.4f)),
            tonalElevation = if (isGlass) 0.dp else 8.dp,
            shadowElevation = if (isGlass) 0.dp else 12.dp,
            modifier = Modifier
                .fillMaxWidth(if (isCompactScreen) 0.96f else 0.94f)
                .fillMaxHeight(if (isCompactScreen) 0.92f else 0.88f)
                .then(
                    if (isGlass) Modifier.liquidGlass(
                        shape = cardShape,
                        glassType = glassType,
                        cornerRadiusDp = 30.dp
                    ) else Modifier
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(headerBg)
                        .padding(
                            horizontal = if (isCompactScreen) 16.dp else 22.dp,
                            vertical = if (isCompactScreen) 12.dp else 16.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (isCompactScreen) 10.dp else 14.dp)
                ) {
                    val logoShape = RoundedCornerShape(if (isCompactScreen) 14.dp else 16.dp)
                    Surface(
                        shape = logoShape,
                        color = if (isGlass) Color.Transparent else colorScheme.surfaceVariant,
                        modifier = Modifier
                            .size(if (isCompactScreen) 42.dp else 52.dp)
                            .then(
                                if (isGlass) Modifier.liquidGlass(
                                    shape = logoShape,
                                    glassType = glassType,
                                    cornerRadiusDp = if (isCompactScreen) 14.dp else 16.dp
                                ) else Modifier
                            )
                    ) {
                        if (!channel.logoUrl.isNullOrBlank()) {
                            val context = LocalContext.current
                            val logoRequest = remember(channel.logoUrl) {
                                ImageRequest.Builder(context)
                                    .data(channel.logoUrl)
                                    .size(128, 128)
                                    .crossfade(false)
                                    .build()
                            }
                            AsyncImage(
                                model = logoRequest,
                                contentDescription = channel.name,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(6.dp)
                            )
                        } else {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Tv,
                                    contentDescription = null,
                                    tint = colorScheme.primary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = channel.name,
                                style = if (isCompactScreen) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = onBg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            val hasLiveNow = sortedPrograms.any { now in it.startTime..it.endTime }
                            if (hasLiveNow) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFFE53935).copy(alpha = 0.92f)
                                ) {
                                    Text(
                                        text = tr("В ЭФИРЕ"),
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = tr("Программа передач"),
                                color = colorScheme.primary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (!channel.category.isNullOrBlank()) {
                                Text(
                                    text = "• ${getCategoryDisplayName(channel.category)}",
                                    color = onBgMuted,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (sortedPrograms.isNotEmpty()) {
                                Text(
                                    text = "• ${tr("{0} передач", sortedPrograms.size)}",
                                    color = onBgSubtle,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .focusRequester(closeFocus)
                            .clip(CircleShape)
                            .then(
                                if (isGlass) Modifier.liquidGlass(
                                    shape = CircleShape,
                                    glassType = glassType,
                                    cornerRadiusDp = 24.dp
                                ) else Modifier.background(colorScheme.surfaceContainerHighest)
                            )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = tr("Закрыть"),
                            tint = onBg
                        )
                    }
                }

                HorizontalDivider(color = dividerColor)

                // Day Tabs
                if (dayBuckets.isNotEmpty()) {
                    LazyRow(
                        state = dayRowState,
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        itemsIndexed(dayBuckets, key = { _, b -> b.key }) { index, bucket ->
                            val isSelected = index == selectedDayIndex
                            var isFocused by remember { mutableStateOf(false) }
                            val pillShape = CircleShape
                            Surface(
                                shape = pillShape,
                                color = when {
                                    isFocused -> colorScheme.primary
                                    isGlass && isSelected -> colorScheme.primary.copy(alpha = 0.28f)
                                    isGlass -> Color.White.copy(alpha = 0.06f)
                                    isSelected -> colorScheme.primaryContainer
                                    else -> colorScheme.surfaceContainerHighest.copy(alpha = 0.7f)
                                },
                                border = if (isGlass && !isFocused && !isSelected) {
                                    null
                                } else {
                                    BorderStroke(
                                        width = if (isFocused) 2.dp else 1.dp,
                                        color = when {
                                            isFocused -> if (isGlass) Color.White else colorScheme.onPrimaryContainer
                                            isSelected -> colorScheme.primary.copy(alpha = if (isGlass) 0.9f else 0.55f)
                                            else -> colorScheme.outlineVariant.copy(alpha = 0.4f)
                                        }
                                    )
                                },
                                modifier = Modifier
                                    .then(
                                        if (isGlass && !isFocused) Modifier.liquidGlass(
                                            shape = pillShape,
                                            glassType = glassType,
                                            cornerRadiusDp = 24.dp,
                                            isFocused = isSelected,
                                            focusColor = colorScheme.primary
                                        ) else Modifier
                                    )
                                    .onFocusChanged { isFocused = it.isFocused }
                                    .focusable()
                                    .clickable { selectedDayIndex = index }
                            ) {
                                Text(
                                    text = bucket.label,
                                    color = when {
                                        isFocused -> colorScheme.onPrimary
                                        isGlass && isSelected -> Color.White
                                        isGlass -> Color.White.copy(alpha = 0.82f)
                                        isSelected -> colorScheme.onPrimaryContainer
                                        else -> colorScheme.onSurfaceVariant
                                    },
                                    fontSize = 13.sp,
                                    fontWeight = if (isSelected || isFocused) FontWeight.Bold else FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = dividerColor.copy(alpha = if (isGlass) 0.6f else 0.75f))
                }

                // Body
                if (sortedPrograms.isEmpty()) {
                    if (hasCatchup && onQuickRewind != null) {
                        val quickRewindOptions = remember {
                            listOf(
                                1_800L to tr("30 минут назад"),
                                3_600L to tr("1 час назад"),
                                7_200L to tr("2 часа назад"),
                                18_000L to tr("5 часов назад"),
                                43_200L to tr("12 часов назад"),
                                86_400L to tr("1 день назад"),
                                172_800L to tr("2 дня назад"),
                                259_200L to tr("3 дня назад"),
                                432_000L to tr("5 дней назад"),
                                604_800L to tr("7 дней назад")
                            )
                        }
                        LazyColumn(
                            contentPadding = PaddingValues(if (isCompactScreen) 14.dp else 20.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        ) {
                            item {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(bottom = 6.dp)
                                ) {
                                    Text(
                                        text = tr("Быстрый переход в архив"),
                                        color = onBg,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = tr("EPG для этого канала отсутствует — выберите время перемотки назад"),
                                        color = onBgMuted,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                            itemsIndexed(quickRewindOptions) { index, (secondsBack, label) ->
                                var isFocused by remember { mutableStateOf(false) }
                                val rowShape = RoundedCornerShape(18.dp)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(
                                            if (index == 0) Modifier.focusRequester(closeFocus) else Modifier
                                        )
                                        .clip(rowShape)
                                        .then(
                                            if (isGlass) {
                                                Modifier.liquidGlass(
                                                    shape = rowShape,
                                                    glassType = glassType,
                                                    cornerRadiusDp = 18.dp,
                                                    isFocused = isFocused,
                                                    focusColor = colorScheme.primary
                                                )
                                            } else {
                                                Modifier
                                                    .background(
                                                        if (isFocused) colorScheme.primaryContainer
                                                        else colorScheme.surfaceContainer
                                                    )
                                                    .border(
                                                        width = if (isFocused) 2.dp else 1.dp,
                                                        color = if (isFocused) colorScheme.primary else colorScheme.outlineVariant.copy(alpha = 0.35f),
                                                        shape = rowShape
                                                    )
                                            }
                                        )
                                        .onFocusChanged { isFocused = it.isFocused }
                                        .focusable()
                                        .clickable { onQuickRewind(secondsBack) }
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.History,
                                        contentDescription = null,
                                        tint = if (isFocused && !isGlass) colorScheme.onPrimaryContainer else colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = label,
                                        color = if (isFocused && !isGlass) colorScheme.onPrimaryContainer else onBg,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Medium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        tint = if (isFocused && !isGlass) colorScheme.onPrimaryContainer else onBgMuted,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            if (!isCurrentChannelLive) {
                                item {
                                    Spacer(Modifier.height(6.dp))
                                    Button(
                                        onClick = onWatchLive,
                                        shape = CircleShape,
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE53935)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(tr("Смотреть эфир"))
                                    }
                                }
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = null,
                                    tint = onBgSubtle,
                                    modifier = Modifier.size(56.dp)
                                )
                                Text(
                                    text = tr("Нет данных телепрограммы"),
                                    color = onBg,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = tr("Попробуйте обновить источники EPG в настройках"),
                                    color = onBgSubtle,
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (!isCurrentChannelLive) {
                                    Spacer(Modifier.height(6.dp))
                                    Button(
                                        onClick = onWatchLive,
                                        shape = CircleShape,
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(tr("Смотреть эфир"))
                                    }
                                }
                            }
                        }
                    }
                } else {
                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        val isWide = maxWidth >= 680.dp
                        if (isWide) {
                            Row(modifier = Modifier.fillMaxSize()) {
                                LazyColumn(
                                    state = listState,
                                    contentPadding = PaddingValues(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .weight(1.15f)
                                        .fillMaxHeight()
                                ) {
                                    itemsIndexed(
                                        items = dayPrograms,
                                        key = { idx, p -> "${p.startTime}_${p.endTime}_$idx" }
                                    ) { index, program ->
                                        val isLive = now in program.startTime..program.endTime
                                        val isPast = program.endTime <= now
                                        val isSelected = focusedProgram?.startTime == program.startTime &&
                                            focusedProgram?.title == program.title

                                        EpgProgramRow(
                                            program = program,
                                            timeFormat = timeFormat,
                                            isLive = isLive,
                                            isPast = isPast,
                                            hasCatchup = hasCatchup,
                                            isSelected = isSelected,
                                            nowMs = now,
                                            modifier = Modifier
                                                .then(
                                                    if (index == initialProgramIndex) Modifier.focusRequester(initialProgramFocus)
                                                    else Modifier
                                                )
                                                .onPreviewKeyEvent { event ->
                                                    if (event.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                                                        when (event.nativeKeyEvent.keyCode) {
                                                            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                                                                focusedProgram = program
                                                                runCatching { detailActionFocus.requestFocus() }
                                                                true
                                                            }
                                                            KeyEvent.KEYCODE_DPAD_DOWN -> index == dayPrograms.lastIndex
                                                            else -> false
                                                        }
                                                    } else false
                                                },
                                            onFocused = { focusedProgram = program },
                                            onClick = {
                                                focusedProgram = program
                                                when {
                                                    isLive -> onWatchLive()
                                                    isPast && hasCatchup -> onPlayArchive(program)
                                                    !isPast -> onSetReminder(program)
                                                }
                                            }
                                        )
                                    }
                                }

                                VerticalDivider(color = dividerColor)

                                EpgProgramDetailPane(
                                    program = displayedProgram ?: dayPrograms.firstOrNull(),
                                    nowMs = now,
                                    hasCatchup = hasCatchup,
                                    isCurrentChannelLive = isCurrentChannelLive,
                                    timeFormat = timeFormat,
                                    fullDateFormat = fullDateFormat,
                                    onWatchLive = onWatchLive,
                                    onPlayArchive = onPlayArchive,
                                    onSetReminder = onSetReminder,
                                    actionFocusRequester = detailActionFocus,
                                    onNavigateBackToList = { runCatching { initialProgramFocus.requestFocus() } },
                                    modifier = Modifier
                                        .weight(0.85f)
                                        .fillMaxHeight()
                                )
                            }
                        } else {
                            Column(modifier = Modifier.fillMaxSize()) {
                                LazyColumn(
                                    state = listState,
                                    contentPadding = PaddingValues(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                ) {
                                    itemsIndexed(
                                        items = dayPrograms,
                                        key = { idx, p -> "${p.startTime}_${p.endTime}_$idx" }
                                    ) { index, program ->
                                        val isLive = now in program.startTime..program.endTime
                                        val isPast = program.endTime <= now
                                        val isSelected = focusedProgram?.startTime == program.startTime &&
                                            focusedProgram?.title == program.title

                                        EpgProgramRow(
                                            program = program,
                                            timeFormat = timeFormat,
                                            isLive = isLive,
                                            isPast = isPast,
                                            hasCatchup = hasCatchup,
                                            isSelected = isSelected,
                                            nowMs = now,
                                            modifier = Modifier
                                                .then(
                                                    if (index == initialProgramIndex) Modifier.focusRequester(initialProgramFocus)
                                                    else Modifier
                                                )
                                                .onPreviewKeyEvent { event ->
                                                    event.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                                                        event.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_DOWN &&
                                                        index == dayPrograms.lastIndex
                                                },
                                            onFocused = { focusedProgram = program },
                                            onClick = {
                                                focusedProgram = program
                                                when {
                                                    isLive -> onWatchLive()
                                                    isPast && hasCatchup -> onPlayArchive(program)
                                                    !isPast -> onSetReminder(program)
                                                }
                                            }
                                        )
                                    }
                                }
                                HorizontalDivider(color = dividerColor)
                                EpgProgramDetailPane(
                                    program = displayedProgram ?: dayPrograms.firstOrNull(),
                                    nowMs = now,
                                    hasCatchup = hasCatchup,
                                    isCurrentChannelLive = isCurrentChannelLive,
                                    timeFormat = timeFormat,
                                    fullDateFormat = fullDateFormat,
                                    onWatchLive = onWatchLive,
                                    onPlayArchive = onPlayArchive,
                                    onSetReminder = onSetReminder,
                                    compact = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                if (!isCompactScreen) {
                    HorizontalDivider(color = dividerColor)

                    // Footer remote hints
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(footerBg)
                            .padding(horizontal = 22.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = tr("▲▼ — передачи  •  OK — действие  •  Назад — закрыть"),
                            color = onBgSubtle,
                            fontSize = 11.sp
                        )
                        Text(
                            text = timeFormat.format(Date(now)),
                            color = onBgMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EpgProgramRow(
    program: EpgProgram,
    timeFormat: SimpleDateFormat,
    isLive: Boolean,
    isPast: Boolean,
    hasCatchup: Boolean,
    isSelected: Boolean,
    nowMs: Long,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isGlass = LocalUiStyle.current == "LiquidGlass"
    val glassType = LocalLiquidGlassType.current
    val colorScheme = MaterialTheme.colorScheme
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(18.dp)
    val bgColor = when {
        isGlass && isFocused -> colorScheme.primary.copy(alpha = 0.30f)
        isGlass && isSelected -> Color.White.copy(alpha = 0.12f)
        isGlass && isLive -> colorScheme.primary.copy(alpha = 0.14f)
        isGlass -> Color.White.copy(alpha = 0.04f)
        isFocused -> colorScheme.primaryContainer
        isSelected -> colorScheme.secondaryContainer.copy(alpha = 0.75f)
        isLive -> colorScheme.primaryContainer.copy(alpha = 0.45f)
        else -> colorScheme.surfaceContainer.copy(alpha = 0.55f)
    }
    val borderColor = when {
        isFocused -> if (isGlass) Color.White else colorScheme.primary
        isLive -> Color(0xFFE53935).copy(alpha = 0.8f)
        isSelected -> colorScheme.primary.copy(alpha = if (isGlass) 0.75f else 0.55f)
        else -> Color.Transparent
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .then(
                if (isGlass && (isFocused || isSelected || isLive)) {
                    Modifier.liquidGlass(
                        shape = shape,
                        glassType = glassType,
                        cornerRadiusDp = 18.dp,
                        isFocused = isFocused,
                        focusColor = if (isLive && !isFocused) Color(0xFFE53935) else colorScheme.primary
                    )
                } else {
                    Modifier
                        .background(bgColor)
                        .border(width = if (isFocused) 2.dp else 1.dp, color = borderColor, shape = shape)
                }
            )
            .onFocusChanged { state ->
                isFocused = state.isFocused
                if (state.isFocused) onFocused()
            }
            .focusable()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Time column
        val startStr = remember(program.startTime, timeFormat) { timeFormat.format(Date(program.startTime)) }
        val endStr = remember(program.endTime, timeFormat) { timeFormat.format(Date(program.endTime)) }
        val primaryText = when {
            isGlass -> Color.White
            isFocused -> colorScheme.onPrimaryContainer
            isSelected -> colorScheme.onSecondaryContainer
            else -> colorScheme.onSurface
        }
        val secondaryText = when {
            isGlass -> Color.White.copy(alpha = if (isPast) 0.4f else 0.56f)
            isFocused -> colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
            else -> colorScheme.onSurfaceVariant.copy(alpha = if (isPast) 0.6f else 0.8f)
        }
        Column(
            modifier = Modifier.width(54.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = startStr,
                color = when {
                    isLive -> colorScheme.primary
                    isPast -> primaryText.copy(alpha = 0.6f)
                    else -> primaryText
                },
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = endStr,
                color = secondaryText,
                fontSize = 11.sp
            )
        }

        // Accent bar
        Box(
            modifier = Modifier
                .width(3.5.dp)
                .height(34.dp)
                .clip(CircleShape)
                .background(
                    when {
                        isLive -> Color(0xFFE53935)
                        isPast && hasCatchup -> colorScheme.secondary.copy(alpha = 0.82f)
                        isPast -> primaryText.copy(alpha = 0.2f)
                        else -> colorScheme.primary.copy(alpha = 0.5f)
                    }
                )
        )

        // Program info
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = program.title,
                color = when {
                    isFocused || isLive -> primaryText
                    isPast -> primaryText.copy(alpha = 0.7f)
                    else -> primaryText.copy(alpha = 0.94f)
                },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isLive || isFocused) FontWeight.Bold else FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (isLive) {
                val total = (program.endTime - program.startTime).coerceAtLeast(1L)
                val progress = ((nowMs - program.startTime).toFloat() / total.toFloat()).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { progress },
                    color = Color(0xFFE53935),
                    trackColor = primaryText.copy(alpha = 0.18f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.5.dp)
                        .clip(CircleShape)
                )
            } else if (!program.description.isNullOrBlank()) {
                Text(
                    text = program.description,
                    color = secondaryText,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Status icon
        when {
            isLive -> Icon(
                imageVector = Icons.Rounded.LiveTv,
                contentDescription = tr("В эфире"),
                tint = Color(0xFFE53935),
                modifier = Modifier.size(18.dp)
            )
            isPast && hasCatchup -> Icon(
                imageVector = Icons.Rounded.History,
                contentDescription = tr("Архив"),
                tint = colorScheme.secondary,
                modifier = Modifier.size(18.dp)
            )
            !isPast -> Icon(
                imageVector = Icons.Rounded.NotificationsActive,
                contentDescription = tr("Напомнить"),
                tint = secondaryText,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun EpgProgramDetailPane(
    program: EpgProgram?,
    nowMs: Long,
    hasCatchup: Boolean,
    isCurrentChannelLive: Boolean,
    timeFormat: SimpleDateFormat,
    fullDateFormat: SimpleDateFormat,
    onWatchLive: () -> Unit,
    onPlayArchive: (EpgProgram) -> Unit,
    onSetReminder: (EpgProgram) -> Unit,
    compact: Boolean = false,
    actionFocusRequester: FocusRequester? = null,
    onNavigateBackToList: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isGlass = LocalUiStyle.current == "LiquidGlass"
    val glassType = LocalLiquidGlassType.current
    val colorScheme = MaterialTheme.colorScheme
    val onBg = if (isGlass) Color.White else colorScheme.onSurface
    val onBgMuted = if (isGlass) Color.White.copy(alpha = 0.72f) else colorScheme.onSurfaceVariant
    val onBgSubtle = if (isGlass) Color.White.copy(alpha = 0.52f) else colorScheme.onSurfaceVariant.copy(alpha = 0.72f)

    if (program == null) {
        Box(modifier = modifier.padding(20.dp), contentAlignment = Alignment.Center) {
            Text(
                text = tr("Выберите передачу"),
                color = onBgSubtle,
                style = MaterialTheme.typography.bodyMedium
            )
        }
        return
    }

    val isLive = nowMs in program.startTime..program.endTime
    val isPast = program.endTime <= nowMs
    val durationText = formatDurationMinutes(program.startTime, program.endTime)
    val dateLabel = fullDateFormat.format(Date(program.startTime)).replaceFirstChar {
        if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
    }

    Column(
        modifier = modifier
            .background(if (isGlass) Color.White.copy(alpha = 0.03f) else colorScheme.surfaceContainer.copy(alpha = 0.4f))
            .padding(if (compact) 14.dp else 20.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)
    ) {
        if (!program.iconUrl.isNullOrBlank()) {
            val context = LocalContext.current
            val coverRequest = remember(program.iconUrl) {
                ImageRequest.Builder(context)
                    .data(program.iconUrl)
                    .size(480, 270)
                    .crossfade(false)
                    .build()
            }
            val coverShape = RoundedCornerShape(20.dp)
            Surface(
                shape = coverShape,
                color = if (isGlass) Color.White.copy(alpha = 0.06f) else colorScheme.surfaceVariant,
                border = if (isGlass) null else BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (compact) 104.dp else 156.dp)
                    .then(
                        if (isGlass) Modifier.liquidGlass(
                            shape = coverShape,
                            glassType = glassType,
                            cornerRadiusDp = 20.dp
                        ) else Modifier
                    )
            ) {
                AsyncImage(
                    model = coverRequest,
                    contentDescription = program.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val (badgeText, badgeColor) = when {
                isLive -> tr("В ЭФИРЕ") to Color(0xFFE53935)
                isPast && hasCatchup -> tr("АРХИВ") to colorScheme.secondary
                isPast -> tr("ПРОШЛА") to onBgSubtle
                else -> tr("ДАЛЕЕ") to colorScheme.primary
            }
            Surface(
                shape = CircleShape,
                color = badgeColor.copy(alpha = if (isPast && !hasCatchup) 0.22f else 0.92f)
            ) {
                Text(
                    text = badgeText,
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
            if (!program.category.isNullOrBlank()) {
                Surface(
                    shape = CircleShape,
                    color = if (isGlass) Color.White.copy(alpha = 0.12f) else colorScheme.surfaceVariant
                ) {
                    Text(
                        text = program.category,
                        color = onBgMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
            }
        }

        Text(
            text = program.title,
            color = onBg,
            style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            maxLines = if (compact) 2 else 3,
            overflow = TextOverflow.Ellipsis
        )

        Text(
            text = "$dateLabel  •  ${timeFormat.format(Date(program.startTime))} – ${timeFormat.format(Date(program.endTime))}  •  $durationText",
            color = colorScheme.primary.copy(alpha = 0.95f),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )

        if (isLive) {
            val total = (program.endTime - program.startTime).coerceAtLeast(1L)
            val elapsed = (nowMs - program.startTime).coerceIn(0L, total)
            val progress = elapsed.toFloat() / total.toFloat()
            val remainingMin = ((program.endTime - nowMs) / 60_000L).coerceAtLeast(1L)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                LinearProgressIndicator(
                    progress = { progress },
                    color = Color(0xFFE53935),
                    trackColor = onBg.copy(alpha = 0.16f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape)
                )
                Text(
                    text = tr("Осталось {0} мин", remainingMin),
                    color = onBgMuted,
                    fontSize = 11.sp
                )
            }
        }

        val descShape = RoundedCornerShape(18.dp)
        if (!compact) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(descShape)
                    .background(if (isGlass) Color.White.copy(alpha = 0.04f) else colorScheme.surfaceContainerHighest.copy(alpha = 0.45f))
                    .padding(14.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = program.description?.takeIf { it.isNotBlank() }
                        ?: tr("Описание отсутствует"),
                    color = if (program.description.isNullOrBlank()) onBgSubtle else onBgMuted,
                    style = MaterialTheme.typography.bodyMedium,
                    lineHeight = 20.sp
                )
            }
        } else if (!program.description.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .clip(descShape)
                    .background(if (isGlass) Color.White.copy(alpha = 0.04f) else colorScheme.surfaceContainerHighest.copy(alpha = 0.45f))
                    .padding(10.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = program.description,
                    color = onBgMuted,
                    style = MaterialTheme.typography.bodySmall,
                    lineHeight = 17.sp
                )
            }
        }

        var isActionFocused by remember { mutableStateOf(false) }
        val actionModifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .then(if (actionFocusRequester != null) Modifier.focusRequester(actionFocusRequester) else Modifier)
            .onFocusChanged { isActionFocused = it.isFocused }
            .onPreviewKeyEvent { event ->
                if (event.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                    event.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_LEFT &&
                    onNavigateBackToList != null
                ) {
                    onNavigateBackToList()
                    true
                } else false
            }
            .then(
                if (isActionFocused) Modifier.border(2.5.dp, if (isGlass) Color.White else colorScheme.onSurface, CircleShape)
                else Modifier
            )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when {
                isLive -> {
                    Button(
                        onClick = onWatchLive,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE53935)),
                        modifier = actionModifier
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isCurrentChannelLive) tr("Закрыть") else tr("Смотреть эфир"))
                    }
                }
                isPast && hasCatchup -> {
                    Button(
                        onClick = { onPlayArchive(program) },
                        shape = CircleShape,
                        modifier = actionModifier
                    ) {
                        Icon(Icons.Rounded.History, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(tr("Смотреть архив"))
                    }
                }
                !isPast -> {
                    OutlinedButton(
                        onClick = { onSetReminder(program) },
                        shape = CircleShape,
                        border = BorderStroke(
                            if (isActionFocused) 2.dp else 1.dp,
                            if (isActionFocused) (if (isGlass) Color.White else colorScheme.onSurface) else colorScheme.primary
                        ),
                        modifier = actionModifier
                    ) {
                        Icon(Icons.Rounded.NotificationsActive, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(tr("Напомнить"))
                    }
                }
            }
        }
    }
}
