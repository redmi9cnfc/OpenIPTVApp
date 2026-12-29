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

    val cardShape = RoundedCornerShape(if (isGlass) 26.dp else 24.dp)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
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
            color = if (isGlass) Color(0xFF0E131D).copy(alpha = 0.94f) else Color(0xFF12161E).copy(alpha = 0.97f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = if (isGlass) 0.16f else 0.12f)),
            tonalElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth(if (isCompactScreen) 0.96f else 0.94f)
                .fillMaxHeight(if (isCompactScreen) 0.92f else 0.88f)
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
                        .background(Color.White.copy(alpha = 0.04f))
                        .padding(
                            horizontal = if (isCompactScreen) 14.dp else 20.dp,
                            vertical = if (isCompactScreen) 10.dp else 14.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (isCompactScreen) 10.dp else 14.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(if (isCompactScreen) 10.dp else 12.dp),
                        color = Color.White.copy(alpha = 0.08f),
                        modifier = Modifier.size(if (isCompactScreen) 38.dp else 48.dp)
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
                                    tint = MaterialTheme.colorScheme.primary,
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
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            val hasLiveNow = sortedPrograms.any { now in it.startTime..it.endTime }
                            if (hasLiveNow) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = Color(0xFFE53935).copy(alpha = 0.9f)
                                ) {
                                    Text(
                                        text = tr("В ЭФИРЕ"),
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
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
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (!channel.category.isNullOrBlank()) {
                                Text(
                                    text = "• ${getCategoryDisplayName(channel.category)}",
                                    color = Color.White.copy(alpha = 0.65f),
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (sortedPrograms.isNotEmpty()) {
                                Text(
                                    text = "• ${tr("{0} передач", sortedPrograms.size)}",
                                    color = Color.White.copy(alpha = 0.55f),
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
                            .background(Color.White.copy(alpha = 0.08f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = tr("Закрыть"),
                            tint = Color.White
                        )
                    }
                }

                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                // Day Tabs
                if (dayBuckets.isNotEmpty()) {
                    LazyRow(
                        state = dayRowState,
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        itemsIndexed(dayBuckets, key = { _, b -> b.key }) { index, bucket ->
                            val isSelected = index == selectedDayIndex
                            var isFocused by remember { mutableStateOf(false) }
                            val pillShape = RoundedCornerShape(12.dp)
                            Surface(
                                shape = pillShape,
                                color = when {
                                    isFocused -> MaterialTheme.colorScheme.primary
                                    isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                                    else -> Color.White.copy(alpha = 0.06f)
                                },
                                border = BorderStroke(
                                    width = if (isFocused) 2.dp else 1.dp,
                                    color = when {
                                        isFocused -> Color.White
                                        isSelected -> MaterialTheme.colorScheme.primary
                                        else -> Color.White.copy(alpha = 0.12f)
                                    }
                                ),
                                modifier = Modifier
                                    .onFocusChanged { isFocused = it.isFocused }
                                    .focusable()
                                    .clickable { selectedDayIndex = index }
                            ) {
                                Text(
                                    text = bucket.label,
                                    color = when {
                                        isFocused -> MaterialTheme.colorScheme.onPrimary
                                        isSelected -> Color.White
                                        else -> Color.White.copy(alpha = 0.78f)
                                    },
                                    fontSize = 13.sp,
                                    fontWeight = if (isSelected || isFocused) FontWeight.Bold else FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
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
                                        color = Color.White,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = tr("EPG для этого канала отсутствует — выберите время перемотки назад"),
                                        color = Color.White.copy(alpha = 0.6f),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                            itemsIndexed(quickRewindOptions) { index, (secondsBack, label) ->
                                var isFocused by remember { mutableStateOf(false) }
                                val rowShape = RoundedCornerShape(14.dp)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(
                                            if (index == 0) Modifier.focusRequester(closeFocus) else Modifier
                                        )
                                        .clip(rowShape)
                                        .background(
                                            if (isFocused) MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                                            else Color.White.copy(alpha = 0.05f)
                                        )
                                        .border(
                                            width = if (isFocused) 2.dp else 1.dp,
                                            color = if (isFocused) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.1f),
                                            shape = rowShape
                                        )
                                        .onFocusChanged { isFocused = it.isFocused }
                                        .focusable()
                                        .clickable { onQuickRewind(secondsBack) }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.History,
                                        contentDescription = null,
                                        tint = if (isFocused) Color.White else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = label,
                                        color = Color.White,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Medium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        tint = Color.White.copy(alpha = if (isFocused) 1f else 0.55f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            if (!isCurrentChannelLive) {
                                item {
                                    Spacer(Modifier.height(6.dp))
                                    Button(
                                        onClick = onWatchLive,
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE53935)),
                                        modifier = Modifier.fillMaxWidth()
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
                                    tint = Color.White.copy(alpha = 0.35f),
                                    modifier = Modifier.size(56.dp)
                                )
                                Text(
                                    text = tr("Нет данных телепрограммы"),
                                    color = Color.White.copy(alpha = 0.75f),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = tr("Попробуйте обновить источники EPG в настройках"),
                                    color = Color.White.copy(alpha = 0.45f),
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (!isCurrentChannelLive) {
                                    Spacer(Modifier.height(6.dp))
                                    Button(onClick = onWatchLive) {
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
                                                    if (event.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                                                        event.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_RIGHT
                                                    ) {
                                                        focusedProgram = program
                                                        runCatching { detailActionFocus.requestFocus() }
                                                        true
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

                                VerticalDivider(color = Color.White.copy(alpha = 0.08f))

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
                                            modifier = if (index == initialProgramIndex) {
                                                Modifier.focusRequester(initialProgramFocus)
                                            } else {
                                                Modifier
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
                                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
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
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                    // Footer remote hints
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.White.copy(alpha = 0.03f))
                            .padding(horizontal = 20.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = tr("▲▼ — передачи  •  OK — действие  •  Назад — закрыть"),
                            color = Color.White.copy(alpha = 0.55f),
                            fontSize = 11.sp
                        )
                        Text(
                            text = timeFormat.format(Date(now)),
                            color = Color.White.copy(alpha = 0.7f),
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
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    val bgColor = when {
        isFocused -> MaterialTheme.colorScheme.primary.copy(alpha = 0.38f)
        isSelected -> Color.White.copy(alpha = 0.14f)
        isLive -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
        else -> Color.White.copy(alpha = 0.03f)
    }
    val borderColor = when {
        isFocused -> Color.White
        isLive -> Color(0xFFE53935).copy(alpha = 0.8f)
        isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
        else -> Color.Transparent
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bgColor)
            .border(width = if (isFocused) 2.5.dp else 1.2.dp, color = borderColor, shape = shape)
            .onFocusChanged { state ->
                isFocused = state.isFocused
                if (state.isFocused) onFocused()
            }
            .focusable()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Time column
        val startStr = remember(program.startTime, timeFormat) { timeFormat.format(Date(program.startTime)) }
        val endStr = remember(program.endTime, timeFormat) { timeFormat.format(Date(program.endTime)) }
        Column(
            modifier = Modifier.width(54.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = startStr,
                color = when {
                    isLive -> MaterialTheme.colorScheme.primary
                    isPast -> Color.White.copy(alpha = 0.55f)
                    else -> Color.White.copy(alpha = 0.92f)
                },
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = endStr,
                color = Color.White.copy(alpha = if (isPast) 0.35f else 0.5f),
                fontSize = 11.sp
            )
        }

        // Accent bar
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(34.dp)
                .clip(CircleShape)
                .background(
                    when {
                        isLive -> Color(0xFFE53935)
                        isPast && hasCatchup -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.75f)
                        isPast -> Color.White.copy(alpha = 0.16f)
                        else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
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
                    isFocused || isLive -> Color.White
                    isPast -> Color.White.copy(alpha = 0.65f)
                    else -> Color.White.copy(alpha = 0.92f)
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
                    trackColor = Color.White.copy(alpha = 0.18f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(CircleShape)
                )
            } else if (!program.description.isNullOrBlank()) {
                Text(
                    text = program.description,
                    color = Color.White.copy(alpha = if (isPast) 0.35f else 0.52f),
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
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(18.dp)
            )
            !isPast -> Icon(
                imageVector = Icons.Rounded.NotificationsActive,
                contentDescription = tr("Напомнить"),
                tint = Color.White.copy(alpha = 0.4f),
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
    if (program == null) {
        Box(modifier = modifier.padding(20.dp), contentAlignment = Alignment.Center) {
            Text(
                text = tr("Выберите передачу"),
                color = Color.White.copy(alpha = 0.5f),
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
            .background(Color.White.copy(alpha = 0.025f))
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
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.White.copy(alpha = 0.06f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (compact) 104.dp else 156.dp)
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
                isPast && hasCatchup -> tr("АРХИВ") to MaterialTheme.colorScheme.secondary
                isPast -> tr("ПРОШЛА") to Color.White.copy(alpha = 0.35f)
                else -> tr("ДАЛЕЕ") to MaterialTheme.colorScheme.primary
            }
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = badgeColor.copy(alpha = if (isPast && !hasCatchup) 0.2f else 0.9f)
            ) {
                Text(
                    text = badgeText,
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            if (!program.category.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color.White.copy(alpha = 0.1f)
                ) {
                    Text(
                        text = program.category,
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }

        Text(
            text = program.title,
            color = Color.White,
            style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            maxLines = if (compact) 2 else 3,
            overflow = TextOverflow.Ellipsis
        )

        Text(
            text = "$dateLabel  •  ${timeFormat.format(Date(program.startTime))} – ${timeFormat.format(Date(program.endTime))}  •  $durationText",
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.95f),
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
                    trackColor = Color.White.copy(alpha = 0.16f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape)
                )
                Text(
                    text = tr("Осталось {0} мин", remainingMin),
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 11.sp
                )
            }
        }

        if (!compact) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = program.description?.takeIf { it.isNotBlank() }
                        ?: tr("Описание отсутствует"),
                    color = if (program.description.isNullOrBlank()) {
                        Color.White.copy(alpha = 0.45f)
                    } else {
                        Color.White.copy(alpha = 0.85f)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    lineHeight = 20.sp
                )
            }
        } else if (!program.description.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = program.description,
                    color = Color.White.copy(alpha = 0.82f),
                    style = MaterialTheme.typography.bodySmall,
                    lineHeight = 17.sp
                )
            }
        }

        var isActionFocused by remember { mutableStateOf(false) }
        val actionModifier = Modifier
            .weight(1f)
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
                if (isActionFocused) Modifier.border(2.5.dp, Color.White, RoundedCornerShape(24.dp))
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
                        border = BorderStroke(
                            if (isActionFocused) 2.dp else 1.dp,
                            if (isActionFocused) Color.White else MaterialTheme.colorScheme.primary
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
