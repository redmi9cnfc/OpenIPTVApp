package com.kraftplay.openiptv.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.Indication
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusProperties
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

import androidx.compose.foundation.focusable
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent


@Composable
fun HeroCard(
    ready: Boolean,
    title: String,
    subtitle: String,
    stats: List<Pair<String, String>> = emptyList(),
    badgeShape: String = "Cookie",
    badgeColorName: String = "Purple",
    rotationEnabled: Boolean = true,
    uiStyle: String = "Material3"
) {
    val cs = MaterialTheme.colorScheme
    val infiniteTransition = rememberInfiniteTransition(label = "heroRotTransition")
    val rotationAngle by if (rotationEnabled) {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(16000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "heroRotAngle"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    val overrideContainer = getBadgeColor(badgeColorName, if (ready) cs.primary else cs.tertiary)
    val overrideContent = getBadgeContentColor(badgeColorName, if (ready) cs.onPrimary else cs.onTertiary)

    val container by animateColorAsState(
        if (ready) cs.primaryContainer else cs.tertiaryContainer,
        label = "heroBg"
    )
    val spec = remember(badgeShape) { WavySpec(parseShapeProfile(badgeShape), 10, 0.09f) }

    val activeUiStyle = if (uiStyle == "LiquidGlass" || LocalUiStyle.current == "LiquidGlass") "LiquidGlass" else "Material3"
    val glassType = LocalLiquidGlassType.current

    Column(
        Modifier
            .fillMaxWidth()
            .then(
                if (activeUiStyle == "LiquidGlass") {
                    Modifier.liquidGlass(RoundedCornerShape(28.dp), glassType, 28.dp, tintColor = container)
                } else {
                    Modifier
                        .clip(RoundedCornerShape(28.dp))
                        .background(container)
                }
            )
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                Modifier
                    .size(72.dp)
                    .wavyBackground(spec, overrideContainer) { rotationAngle },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (ready) Icons.Rounded.Check else Icons.Rounded.Tv,
                    contentDescription = null,
                    tint = overrideContent,
                    modifier = Modifier.size(36.dp)
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    tr(title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (ready) cs.onPrimaryContainer else cs.onTertiaryContainer
                )
                Text(
                    tr(subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = (if (ready) cs.onPrimaryContainer else cs.onTertiaryContainer).copy(alpha = 0.85f)
                )
            }
        }

        if (stats.isNotEmpty()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                stats.forEach { (label, value) ->
                    Box(
                        Modifier
                            .clip(CircleShape)
                            .background(cs.surfaceBright.copy(alpha = 0.8f))
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text(
                            "${tr(label)}: ${tr(value)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = cs.onSurface
                        )
                    }
                }
            }
        }
    }
}

val LocalGroupItemPressed = compositionLocalOf { false }

@Composable
fun GroupItem(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    glowEnabled: Boolean = true,
    cornerRadiusDp: Int = 22,
    uiStyle: String = "Material3",
    content: @Composable ColumnScope.() -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    var isFocused by remember { mutableStateOf(false) }
    val corner by animateDpAsState(
        if (pressed) (cornerRadiusDp - 6).coerceAtLeast(8).dp else cornerRadiusDp.dp,
        spring(dampingRatio = 0.7f, stiffness = 1200f),
        label = "groupCorner"
    )
    val cs = MaterialTheme.colorScheme

    val glowAlpha by animateFloatAsState(
        if (pressed && glowEnabled) 0.85f else 0f,
        tween(90),
        label = "glowAlpha"
    )

    val activeUiStyle = if (uiStyle == "LiquidGlass" || LocalUiStyle.current == "LiquidGlass") "LiquidGlass" else "Material3"
    val glassType = LocalLiquidGlassType.current

    Column(
        modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier
                        .onFocusChanged { isFocused = it.isFocused }
                        .scale(if (isFocused) 1.015f else 1f)
                } else Modifier
            )
            .then(
                if (activeUiStyle == "LiquidGlass") {
                    Modifier.liquidGlass(RoundedCornerShape(corner), glassType, corner, isFocused = isFocused, focusColor = cs.primary)
                } else {
                    Modifier
                        .clip(RoundedCornerShape(corner))
                        .background(if (isFocused) cs.surfaceContainerHighest else cs.surfaceContainerHigh)
                }
            )
            .then(
                if (isFocused && activeUiStyle != "LiquidGlass") {
                    Modifier.border(2.5.dp, cs.primary, RoundedCornerShape(corner))
                } else if (glowAlpha > 0f) {
                    Modifier.border(2.dp, cs.primary.copy(alpha = glowAlpha), RoundedCornerShape(corner))
                } else Modifier
            )
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interaction,
                        indication = LocalIndication.current,
                        onClick = onClick
                    )
                } else Modifier
            )
    ) {
        CompositionLocalProvider(LocalGroupItemPressed provides pressed) {
            content()
        }
    }
}

fun getBadgeColor(colorName: String, fallbackContainer: Color): Color {
    return when (colorName.trim().lowercase(java.util.Locale.ROOT)) {
        "purple", "фиолетовый", "sirenevy", "сиреневый" -> Color(0xFF9C27B0)
        "cyan", "бирюзовый" -> Color(0xFF00E5FF)
        "gold", "золотой" -> Color(0xFFFFD600)
        "lime", "лаймовый" -> Color(0xFF76FF03)
        "orange", "оранжевый" -> Color(0xFFFF6D00)
        "pink", "розовый" -> Color(0xFFFF4081)
        "red", "красный" -> Color(0xFFF44336)
        "blue", "синий" -> Color(0xFF2196F3)
        "green", "зеленый" -> Color(0xFF4CAF50)
        else -> Color(0xFF9C27B0)
    }
}

fun getBadgeContentColor(colorName: String, fallbackContent: Color): Color {
    return when (colorName.trim().lowercase(java.util.Locale.ROOT)) {
        "cyan", "бирюзовый", "gold", "золотой", "lime", "лаймовый" -> Color.Black
        "purple", "фиолетовый", "orange", "оранжевый", "pink", "розовый", "red", "красный", "blue", "синий", "green", "зеленый" -> Color.White
        else -> fallbackContent
    }
}

@Composable
fun IconBadge(
    icon: ImageVector,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    size: Dp = 42.dp,
    shapeName: String = "Cookie",
    badgeColorName: String = "Purple",
    rotationEnabled: Boolean = true
) {
    val isHeldPressed = LocalGroupItemPressed.current
    val shouldRotate = rotationEnabled || isHeldPressed
    val angle by if (shouldRotate) {
        val infiniteTransition = rememberInfiniteTransition(label = "badgeRotation")
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(if (isHeldPressed) 1200 else 8000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "badgeAngle"
        )
    } else remember { mutableFloatStateOf(0f) }

    val overrideContainer = getBadgeColor(badgeColorName, containerColor)
    val overrideContent = getBadgeContentColor(badgeColorName, contentColor)

    val profile = remember(shapeName) { parseShapeProfile(shapeName) }
    val spec = remember(profile) { WavySpec(profile, 8, 0.07f) }
    Box(
        Modifier
            .size(size)
            .wavyBackground(spec, overrideContainer, rotationProvider = { angle }),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = overrideContent,
            modifier = Modifier.size(size * 0.55f)
        )
    }
}

@Composable
fun ItemTitle(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    shapeName: String = "Cookie",
    badgeColorName: String = "Purple",
    rotationEnabled: Boolean = true
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        IconBadge(icon = icon, shapeName = shapeName, badgeColorName = badgeColorName, rotationEnabled = rotationEnabled)
        Column(Modifier.weight(1f)) {
            Text(
                tr(title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold
            )
            if (subtitle != null) {
                Text(
                    tr(subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun ToggleItem(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    shapeName: String = "Cookie",
    badgeColorName: String = "Purple",
    rotationEnabled: Boolean = true,
    uiStyle: String = "Material3"
) {
    GroupItem(onClick = { onCheckedChange(!checked) }, uiStyle = uiStyle) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(Modifier.weight(1f)) {
                ItemTitle(icon, title, subtitle, shapeName = shapeName, badgeColorName = badgeColorName, rotationEnabled = rotationEnabled)
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.focusProperties { canFocus = false },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = MaterialTheme.colorScheme.primary
                )
            )
        }
    }
}

@Composable
fun ActionItem(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
    shapeName: String = "Cookie",
    badgeColorName: String = "Purple",
    rotationEnabled: Boolean = true,
    uiStyle: String = "Material3"
) {
    GroupItem(onClick = onClick, uiStyle = uiStyle) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(Modifier.weight(1f)) {
                ItemTitle(icon, title, subtitle, shapeName = shapeName, badgeColorName = badgeColorName, rotationEnabled = rotationEnabled)
            }
            if (trailing != null) trailing()
            else Icon(
                Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun SliderItem(
    icon: ImageVector,
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    format: (Float) -> String,
    onCommit: (Float) -> Unit,
    steps: Int = 0,
    shapeName: String = "Cookie",
    badgeColorName: String = "Purple",
    rotationEnabled: Boolean = true,
    uiStyle: String = "Material3"
) {
    var local by remember(value) { mutableFloatStateOf(value) }
    var isFocused by remember { mutableStateOf(false) }

    val stepDelta = remember(range, steps) {
        if (steps > 0) (range.endInclusive - range.start) / (steps + 1)
        else (range.endInclusive - range.start) / 20f
    }

    GroupItem(uiStyle = uiStyle) {
        Column(
            Modifier
                .fillMaxWidth()
                .onFocusChanged { isFocused = it.isFocused }
                .scale(if (isFocused) 1.02f else 1f)
                .border(
                    width = if (isFocused) 2.dp else 0.dp,
                    color = if (isFocused) MaterialTheme.colorScheme.primary else Color.Transparent,
                    shape = RoundedCornerShape(22.dp)
                )
                .focusable()
                .onPreviewKeyEvent { event ->
                    if (event.nativeKeyEvent.action != android.view.KeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
                    when (event.nativeKeyEvent.keyCode) {
                        android.view.KeyEvent.KEYCODE_DPAD_LEFT -> {
                            val newVal = (local - stepDelta).coerceIn(range.start, range.endInclusive)
                            local = newVal
                            onCommit(newVal)
                            true
                        }
                        android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> {
                            val newVal = (local + stepDelta).coerceIn(range.start, range.endInclusive)
                            local = newVal
                            onCommit(newVal)
                            true
                        }
                        else -> false
                    }
                }
                .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                IconBadge(icon, shapeName = shapeName, badgeColorName = badgeColorName, rotationEnabled = rotationEnabled)
                Text(
                    tr(title),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold
                )
                Box(
                    Modifier
                        .clip(CircleShape)
                        .background(if (isFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer)
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(
                        format(local),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isFocused) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            Slider(
                value = local,
                onValueChange = { local = it },
                onValueChangeFinished = { onCommit(local) },
                valueRange = range,
                steps = steps,
                modifier = Modifier.padding(start = 56.dp).focusProperties { canFocus = false }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ButtonGroup(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
    uiStyle: String = "Material3"
) {
    val cs = MaterialTheme.colorScheme
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        options.forEach { (id, label) ->
            val isSel = id == selected
            var isFocused by remember { mutableStateOf(false) }

            val scale by animateFloatAsState(
                when {
                    isFocused -> 1.07f
                    isSel -> 1.05f
                    else -> 1f
                },
                spring(dampingRatio = 0.7f, stiffness = 1100f),
                label = "buttonScale"
            )
            val corner by animateDpAsState(
                if (isSel || isFocused) 20.dp else 12.dp,
                spring(dampingRatio = 0.7f, stiffness = 1100f),
                label = "buttonCorner"
            )
            val activeUiStyle = if (uiStyle == "LiquidGlass" || LocalUiStyle.current == "LiquidGlass") "LiquidGlass" else "Material3"
            val bg = if (activeUiStyle == "LiquidGlass") {
                if (isSel) cs.primary.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.08f)
            } else {
                if (isSel) cs.primary else cs.secondaryContainer
            }
            val textColor = if (activeUiStyle == "LiquidGlass") {
                if (isSel) cs.onPrimary else cs.onSurface
            } else {
                if (isSel) cs.onPrimary else cs.onSecondaryContainer
            }

            Box(
                Modifier
                    .onFocusChanged { isFocused = it.isFocused }
                    .scale(scale)
                    .heightIn(min = 40.dp)
                    .clip(RoundedCornerShape(corner))
                    .background(bg)
                    .then(
                        when {
                            isFocused -> Modifier.border(
                                width = 2.5.dp,
                                color = if (isSel) Color.White else cs.primary,
                                shape = RoundedCornerShape(corner)
                            )
                            activeUiStyle == "LiquidGlass" -> Modifier.border(
                                width = 1.dp,
                                color = if (isSel) cs.primary else Color.White.copy(alpha = 0.20f),
                                shape = RoundedCornerShape(corner)
                            )
                            else -> Modifier
                        }
                    )
                    .clickable { onSelect(id) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    tr(label),
                    color = textColor,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    maxLines = 2,
                    softWrap = true,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun ChoiceItem(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
    shapeName: String = "Cookie",
    badgeColorName: String = "Purple",
    rotationEnabled: Boolean = true,
    uiStyle: String = "Material3"
) {
    GroupItem(uiStyle = uiStyle) {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ItemTitle(icon, title, subtitle, shapeName = shapeName, badgeColorName = badgeColorName, rotationEnabled = rotationEnabled)
            ButtonGroup(options, selected, onSelect, uiStyle = uiStyle)
        }
    }
}

@Composable
fun CategoryTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badgeCount: Int = 0,
    onClick: () -> Unit,
    shapeName: String = "Cookie",
    badgeColorName: String = "Purple",
    rotationEnabled: Boolean = true,
    uiStyle: String = "Material3"
) {
    val cs = MaterialTheme.colorScheme
    val overrideContainer = getBadgeColor(badgeColorName, cs.primaryContainer)
    val overrideContent = getBadgeContentColor(badgeColorName, cs.onPrimaryContainer)

    val profile = remember(shapeName) { parseShapeProfile(shapeName) }
    val expressiveSpec = remember(profile) { WavySpec(profile, 10, 0.08f) }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    val infiniteTransition = rememberInfiniteTransition(label = "tileRotation")
    val continuousRot by if (rotationEnabled) {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(12000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "tileContinuousRot"
        )
    } else remember { mutableFloatStateOf(0f) }

    val rot = continuousRot + if (pressed) 25f else 0f
    val corner by animateDpAsState(
        if (pressed) 14.dp else 24.dp,
        spring(dampingRatio = 0.7f, stiffness = 1200f),
        label = "tileCorner"
    )

    val activeUiStyle = if (uiStyle == "LiquidGlass" || LocalUiStyle.current == "LiquidGlass") "LiquidGlass" else "Material3"
    val glassType = LocalLiquidGlassType.current
    var isFocused by remember { mutableStateOf(false) }

    Row(
        Modifier
            .fillMaxWidth()
            .onFocusChanged { isFocused = it.isFocused }
            .scale(if (isFocused) 1.02f else 1f)
            .then(
                if (activeUiStyle == "LiquidGlass") {
                    Modifier.liquidGlass(RoundedCornerShape(corner), glassType, corner, isFocused = isFocused, focusColor = cs.primary)
                } else {
                    Modifier
                        .clip(RoundedCornerShape(corner))
                        .background(if (isFocused) cs.surfaceContainerHighest else cs.surfaceContainerHigh)
                        .then(
                            if (isFocused) Modifier.border(2.5.dp, cs.primary, RoundedCornerShape(corner))
                            else Modifier
                        )
                }
            )
            .clickable(interactionSource = interaction, indication = LocalIndication.current, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            Modifier
                .size(48.dp)
                .wavyBackground(expressiveSpec, overrideContainer) { rot },
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = overrideContent, modifier = Modifier.size(24.dp))
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr(title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = cs.onSurface)
                if (badgeCount > 0) {
                    Box(
                        Modifier
                            .clip(CircleShape)
                            .background(cs.primary)
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("$badgeCount", style = MaterialTheme.typography.labelSmall, color = cs.onPrimary, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Text(
                tr(subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = cs.onSurfaceVariant)
    }
}

@Composable
fun SettingsSection(
    title: String,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(Modifier.padding(horizontal = 4.dp, vertical = 4.dp)) {
            Text(
                tr(title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            if (subtitle != null) {
                Text(
                    tr(subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        content()
    }
}

@Composable
fun SettingsSearch(
    query: String,
    onQueryChange: (String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val isAuto = com.kraftplay.openiptv.ui.LocalIsAuto.current
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        readOnly = isAuto,
        interactionSource = com.kraftplay.openiptv.ui.rememberCarKeyboardInteractionSource(
            isAuto = isAuto,
            currentValue = query,
            inputType = "search",
            onValueChange = onQueryChange
        ),
        placeholder = { Text(tr("Поиск настроек: тема, EPG, плеер...")) },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = cs.primary) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Rounded.Clear, contentDescription = null)
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(24.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = cs.primary,
            unfocusedBorderColor = cs.outlineVariant,
            focusedContainerColor = cs.surfaceContainerHigh,
            unfocusedContainerColor = cs.surfaceContainer
        ),
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
    )
}
