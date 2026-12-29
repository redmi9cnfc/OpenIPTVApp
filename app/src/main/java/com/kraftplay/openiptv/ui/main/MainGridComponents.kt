package com.kraftplay.openiptv.ui.main

import android.view.KeyEvent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.kraftplay.openiptv.R
import com.kraftplay.openiptv.model.EpgProgram
import com.kraftplay.openiptv.model.IptvChannel
import com.kraftplay.openiptv.ui.EpgProgressBar
import com.kraftplay.openiptv.ui.IconBadge
import com.kraftplay.openiptv.ui.LocalLiquidGlassType
import com.kraftplay.openiptv.ui.LocalUiStyle
import com.kraftplay.openiptv.ui.getCategoryDisplayName
import com.kraftplay.openiptv.ui.liquidGlass
import com.kraftplay.openiptv.ui.tr
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CategoryFolderCard(
    title: String,
    count: Int,
    uiStyle: String,
    isLocked: Boolean = false,
    dynamicCategoryIcons: Boolean = true,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {}
) {
    var isFocused by remember { mutableStateOf(false) }
    var isLongPressHandled by remember { mutableStateOf(false) }
    var isOkKeyDown by remember { mutableStateOf(false) }
    var longPressJob by remember { mutableStateOf<Job?>(null) }
    val keyScope = rememberCoroutineScope()
    val cardShape = if (uiStyle == "LiquidGlass") RoundedCornerShape(24.dp) else MaterialTheme.shapes.medium
    val isGlass = uiStyle == "LiquidGlass"
    val glassType = LocalLiquidGlassType.current

    Surface(
        shape = cardShape,
        tonalElevation = if (isGlass) 0.dp else (if (isFocused) 8.dp else 1.dp),
        color = if (isGlass) Color.Transparent else MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .height(110.dp)
            .onFocusChanged { isFocused = it.isFocused }
            .scale(if (isFocused) 1.08f else 1f)
            .then(
                if (isGlass) {
                    Modifier.liquidGlass(
                        shape = cardShape,
                        glassType = glassType,
                        cornerRadiusDp = 24.dp,
                        isFocused = isFocused,
                        focusColor = MaterialTheme.colorScheme.primary
                    )
                } else {
                    Modifier.border(
                        width = if (isFocused) 3.dp else 0.dp,
                        color = if (isFocused) MaterialTheme.colorScheme.primary else Color.Transparent,
                        shape = cardShape
                    )
                }
            )
            .focusable()
            .onPreviewKeyEvent { event ->
                val keyCode = event.nativeKeyEvent.keyCode
                val isConfirm = keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                    keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER
                if (!isConfirm) return@onPreviewKeyEvent false
                when (event.nativeKeyEvent.action) {
                    KeyEvent.ACTION_DOWN -> {
                        if (!isOkKeyDown) {
                            isOkKeyDown = true
                            isLongPressHandled = false
                            longPressJob?.cancel()
                            longPressJob = keyScope.launch {
                                delay(550)
                                if (isOkKeyDown && !isLongPressHandled) {
                                    isLongPressHandled = true
                                    onLongClick()
                                }
                            }
                        }
                        true
                    }
                    KeyEvent.ACTION_UP -> {
                        isOkKeyDown = false
                        longPressJob?.cancel()
                        longPressJob = null
                        if (!isLongPressHandled) onClick()
                        true
                    }
                    else -> true
                }
            }
            .combinedClickable(
                onClick = { if (!isLongPressHandled) onClick() },
                onLongClick = onLongClick
            )
    ) {
        Column(
            modifier = Modifier.padding(12.dp).fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(contentAlignment = Alignment.TopEnd) {
                when (val visual = CategoryIconResolver.resolve(title, dynamicCategoryIcons)) {
                    is CategoryVisual.Vector -> {
                        Icon(
                            imageVector = visual.icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                    is CategoryVisual.Flag -> {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .background(
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                    shape = CircleShape
                                )
                                .border(
                                    width = 1.5.dp,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                    shape = CircleShape
                                )
                        ) {
                            Text(
                                text = visual.emoji,
                                fontSize = 21.sp
                            )
                        }
                    }
                }
                if (isLocked) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = Color.Gray,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(getCategoryDisplayName(title), fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
            Text(stringResource(R.string.folder_channels_count, count), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun TvMenuItem(
    onClick: () -> Unit,
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier,
    shapeName: String = "Cookie",
    badgeColorName: String = "Purple",
    rotationEnabled: Boolean = false
) {
    var isFocused by remember { mutableStateOf(false) }
    var isKeyDownOnMe by remember { mutableStateOf(false) }
    val isGlass = LocalUiStyle.current == "LiquidGlass"
    val glassType = LocalLiquidGlassType.current
    val itemShape = RoundedCornerShape(if (isGlass) 20.dp else 16.dp)

    Surface(
        shape = itemShape,
        color = when {
            isFocused && isGlass -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            isFocused -> MaterialTheme.colorScheme.primaryContainer
            isGlass -> Color.Transparent
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        },
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .onFocusChanged { isFocused = it.isFocused }
            .scale(if (isFocused) 1.03f else 1f)
            .then(
                if (isGlass) {
                    Modifier.liquidGlass(
                        shape = itemShape,
                        glassType = glassType,
                        cornerRadiusDp = 20.dp,
                        isFocused = isFocused,
                        focusColor = MaterialTheme.colorScheme.primary
                    )
                } else {
                    Modifier.border(
                        width = if (isFocused) 2.dp else 0.dp,
                        color = if (isFocused) MaterialTheme.colorScheme.primary else Color.Transparent,
                        shape = itemShape
                    )
                }
            )
            .onPreviewKeyEvent { event ->
                val keyCode = event.nativeKeyEvent.keyCode
                val isConfirm = keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                    keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER
                if (!isConfirm) return@onPreviewKeyEvent false
                when (event.nativeKeyEvent.action) {
                    KeyEvent.ACTION_DOWN -> {
                        isKeyDownOnMe = true
                        true
                    }
                    KeyEvent.ACTION_UP -> {
                        if (isKeyDownOnMe) {
                            isKeyDownOnMe = false
                            onClick()
                        }
                        true
                    }
                    else -> true
                }
            }
            .clickable { onClick() }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            IconBadge(
                icon = icon,
                containerColor = if (isFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                contentColor = if (isFocused) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                size = 36.dp,
                shapeName = shapeName,
                badgeColorName = badgeColorName,
                rotationEnabled = rotationEnabled
            )
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium,
                color = if (isFocused) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

fun channelGridCells(mode: String): GridCells = when (mode) {
    "SimpleList", "CompactList", "CompactList2" -> GridCells.Fixed(1)
    "SideBySide", "SideBySideLarge", "SideBySideHuge" -> GridCells.Fixed(2)
    "SideBySideSmall" -> GridCells.Fixed(3)
    "NarrowCards" -> GridCells.Fixed(4)
    "Medium4" -> GridCells.Fixed(4)
    "Small5" -> GridCells.Fixed(5)
    "Tiny6" -> GridCells.Fixed(6)
    "SmallCards" -> GridCells.Adaptive(minSize = 112.dp)
    "LargeCards" -> GridCells.Adaptive(minSize = 220.dp)
    "Compact" -> GridCells.Adaptive(minSize = 140.dp)
    "Large" -> GridCells.Adaptive(minSize = 220.dp)
    else -> GridCells.Adaptive(minSize = 160.dp)
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ChannelCard(
    channel: IptvChannel,
    currentProgram: EpgProgram?,
    nextProgram: EpgProgram?,
    viewingTime: Long,
    fontSize: Float,
    listSize: String,
    uiStyle: String,
    epgProgressStyle: String = "Wavy",
    channelNumber: Int? = null,
    cornerRadius: Int = 22,
    scaleIntensity: Float = 1.08f,
    glowEnabled: Boolean = true,
    onFocus: (() -> Unit)? = null,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val isListLayout = listSize in listOf("SimpleList", "CompactList", "CompactList2")
    val height = when (listSize) {
        "SimpleList" -> 88.dp
        "CompactList" -> 68.dp
        "CompactList2" -> 54.dp
        "Compact" -> 160.dp
        "Large", "LargeCards" -> 220.dp
        "SmallCards" -> 138.dp
        "NarrowCards" -> 118.dp
        "Medium4" -> 168.dp
        "Small5" -> 156.dp
        "Tiny6" -> 140.dp
        "SideBySideSmall" -> 132.dp
        "SideBySideLarge" -> 220.dp
        "SideBySideHuge" -> 270.dp
        else -> 185.dp
    }
    val cardShape = remember(cornerRadius) { RoundedCornerShape(cornerRadius.dp) }
    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    var isFocused by remember { mutableStateOf(false) }
    var isLongPressHandled by remember { mutableStateOf(false) }
    var isOkKeyDown by remember { mutableStateOf(false) }
    var longPressJob by remember { mutableStateOf<Job?>(null) }
    val keyScope = rememberCoroutineScope()

    val isGlass = uiStyle == "LiquidGlass"
    val glassType = LocalLiquidGlassType.current

    Surface(
        shape = cardShape,
        tonalElevation = if (isGlass) 0.dp else (if (isFocused) 8.dp else 1.dp),
        color = if (isGlass) Color.Transparent else MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .onFocusChanged {
                isFocused = it.isFocused
                if (it.isFocused) onFocus?.invoke()
            }
            .scale(if (isFocused) scaleIntensity else 1f)
            .then(
                if (isGlass) {
                    Modifier.liquidGlass(
                        shape = cardShape,
                        glassType = glassType,
                        cornerRadiusDp = cornerRadius.dp,
                        isFocused = isFocused && glowEnabled,
                        focusColor = MaterialTheme.colorScheme.primary
                    )
                } else {
                    Modifier.border(
                        width = if (isFocused && glowEnabled) 3.dp else 0.dp,
                        color = if (isFocused && glowEnabled) MaterialTheme.colorScheme.primary else Color.Transparent,
                        shape = cardShape
                    )
                }
            )
            // Handle remote OK before clickable semantics. Some TV remotes do not
            // emit repeat events, so use a timer rather than relying on repeatCount.
            .focusable()
            .onPreviewKeyEvent { event ->
                val keyCode = event.nativeKeyEvent.keyCode
                val isConfirm = keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                    keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER
                if (!isConfirm) return@onPreviewKeyEvent false
                when (event.nativeKeyEvent.action) {
                    KeyEvent.ACTION_DOWN -> {
                        if (!isOkKeyDown) {
                            isOkKeyDown = true
                            isLongPressHandled = false
                            longPressJob?.cancel()
                            longPressJob = keyScope.launch {
                                delay(550)
                                if (isOkKeyDown && !isLongPressHandled) {
                                    isLongPressHandled = true
                                    onLongClick()
                                }
                            }
                        }
                        true
                    }
                    KeyEvent.ACTION_UP -> {
                        isOkKeyDown = false
                        longPressJob?.cancel()
                        longPressJob = null
                        // Keep the long-press flag until the next ACTION_DOWN so a
                        // combinedClickable release cannot trigger a normal click and close the menu.
                        if (!isLongPressHandled) onClick()
                        true
                    }
                    else -> true
                }
            }
            .combinedClickable(
                onClick = {
                    onFocus?.invoke()
                    if (!isLongPressHandled) onClick()
                },
                onLongClick = onLongClick
            )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            val hasCatchup = remember(channel.url, channel.catchup, channel.catchupSource, channel.catchupDays) {
                val chCatchup = channel.catchup?.trim()?.lowercase(Locale.ROOT)
                val isExplicitlyDisabled = chCatchup == "none" || chCatchup == "0" || chCatchup == "false"
                !isExplicitlyDisabled && (
                    !channel.catchupSource.isNullOrBlank() ||
                        !channel.catchup.isNullOrBlank() ||
                        (channel.catchupDays != null && channel.catchupDays > 0) ||
                        channel.url.contains("timeshift", ignoreCase = true) ||
                        channel.url.contains("catchup", ignoreCase = true) ||
                        channel.url.contains("archive", ignoreCase = true)
                    )
            }

            if (isListLayout) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = if (listSize == "CompactList2") 5.dp else 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AsyncImage(
                        model = channel.logoUrl,
                        contentDescription = null,
                        modifier = Modifier.size(if (listSize == "CompactList2") 34.dp else 48.dp),
                        contentScale = ContentScale.Fit
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                        val displayName = if (channelNumber != null) "#$channelNumber ${channel.name}" else channel.name
                        Text(displayName, maxLines = 1, fontSize = (if (listSize == "CompactList2") fontSize - 2 else fontSize).sp, fontWeight = FontWeight.Bold)
                        if (channel.isLocked) {
                            Text("🔒", fontSize = 10.sp)
                        } else if (currentProgram != null) {
                            Text(currentProgram.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = (fontSize - 3).coerceAtLeast(8f).sp, color = MaterialTheme.colorScheme.primary)
                            if (listSize != "CompactList2") {
                                Text("${timeFormat.format(currentProgram.start)} - ${timeFormat.format(currentProgram.stop)}", fontSize = (fontSize - 5).coerceAtLeast(8f).sp, color = Color.Gray)
                                if (!currentProgram.description.isNullOrBlank()) {
                                    Text(
                                        text = currentProgram.description,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontSize = (fontSize - 5).coerceAtLeast(8f).sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else if (listSize == "SimpleList") {
                            Text(stringResource(R.string.no_program_info), maxLines = 1, fontSize = (fontSize - 3).coerceAtLeast(8f).sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (hasCatchup) Icon(Icons.Default.History, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                    if (channel.isFavorite) Icon(Icons.Default.Favorite, null, tint = Color.Red, modifier = Modifier.size(14.dp))
                    if (channel.isPinned) Icon(Icons.Default.PushPin, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                }
            } else {
                val isUltraCompact = listSize in listOf("NarrowCards", "Medium4", "Small5", "Tiny6")
                val cardPadding = when (listSize) {
                    "Medium4" -> 7.dp
                    "Small5" -> 6.dp
                    "Tiny6" -> 5.dp
                    "NarrowCards" -> 4.dp
                    else -> 8.dp
                }
                Column(modifier = Modifier.padding(cardPadding).fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .heightIn(
                                max = when (listSize) {
                                    "Tiny6" -> 66.dp
                                    "Small5" -> 74.dp
                                    "Medium4" -> 78.dp
                                    "Compact" -> 48.dp
                                    else -> 75.dp
                                }
                            )
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        AsyncImage(
                            model = channel.logoUrl,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize().padding(8.dp),
                            contentScale = ContentScale.Fit
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = if (channelNumber != null) "#$channelNumber ${channel.name}" else channel.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontSize = fontSize.sp),
                        maxLines = 1,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    if (channel.isLocked) {
                        Icon(Icons.Default.Lock, null, tint = Color.Gray, modifier = Modifier.size(16.dp))
                    } else if (currentProgram != null) {
                        val now = System.currentTimeMillis()
                        val total = (currentProgram.endTime - currentProgram.startTime).toFloat()
                        val progress = if (total > 0) (now - currentProgram.startTime) / total else 0f

                        Text(
                            text = currentProgram.title,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = (fontSize - 2).sp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (listSize != "Tiny6") {
                            Text(
                                text = "${timeFormat.format(currentProgram.start)} - ${timeFormat.format(currentProgram.stop)}",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = (fontSize - 4).sp),
                                color = Color.Gray
                            )
                        }
                        if (listSize != "Compact" && !isUltraCompact && !currentProgram.description.isNullOrBlank()) {
                            Text(
                                text = currentProgram.description,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = (fontSize - 4).coerceAtLeast(9f).sp),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        EpgProgressBar(
                            progress = progress.coerceIn(0f, 1f),
                            style = epgProgressStyle,
                            modifier = Modifier.fillMaxWidth().height(6.dp).padding(vertical = 1.dp),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )

                        if (nextProgram != null && listSize != "Tiny6" && listSize != "Small5" && listSize != "Medium4") {
                            Text(
                                text = "${tr("Далее:")} ${nextProgram.title}",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = (fontSize - 4).sp),
                                maxLines = 1,
                                color = Color.Gray
                            )
                        }
                    } else {
                        Text(
                            text = stringResource(R.string.no_program_info),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = (fontSize - 2).sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (!isListLayout && viewingTime > 0) {
                val hours = viewingTime / 3600
                val minutes = (viewingTime % 3600) / 60
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                    shape = CircleShape,
                    modifier = Modifier.align(Alignment.TopStart).padding(4.dp)
                ) {
                    Text(
                        text = String.format(Locale.US, "⏱ %02d:%02d", hours, minutes),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
            }

            if (!isListLayout) {
                Row(modifier = Modifier.align(Alignment.TopEnd).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (hasCatchup) {
                        Icon(Icons.Default.History, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    }
                    if (channel.isPinned) {
                        Icon(Icons.Default.PushPin, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    }
                    if (channel.isFavorite) {
                        Icon(Icons.Default.Favorite, null, tint = Color.Red, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}
