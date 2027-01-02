package com.kraftplay.openiptv.ui

import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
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

@Composable
internal fun ExpressivePlayerIconButton(
    onClick: () -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String? = null,
    active: Boolean = false,
    enabled: Boolean = true
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocusedByInteraction by interactionSource.collectIsFocusedAsState()
    var hasFocus by remember { mutableStateOf(false) }
    val isFocused = hasFocus || isFocusedByInteraction
    val scale by animateFloatAsState(if (isFocused) 1.18f else 1f, spring(dampingRatio = 0.75f, stiffness = 1100f), label = "btnScale")
    val cs = MaterialTheme.colorScheme
    val isGlass = LocalUiStyle.current == "LiquidGlass"
    val glassType = LocalLiquidGlassType.current

    IconButton(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = Modifier
            .scale(scale)
            .onFocusChanged { hasFocus = it.isFocused || it.hasFocus }
            .then(
                if (isGlass) {
                    Modifier.liquidGlass(
                        shape = CircleShape,
                        glassType = glassType,
                        cornerRadiusDp = 24.dp,
                        isFocused = isFocused,
                        focusColor = Color.White
                    )
                } else {
                    Modifier
                        .clip(CircleShape)
                        .background(
                            when {
                                isFocused -> cs.primary
                                active -> cs.primary.copy(alpha = 0.85f)
                                else -> cs.surfaceContainerHigh.copy(alpha = 0.85f)
                            }
                        )
                }
            )
            .then(
                if (isFocused) {
                    Modifier.border(
                        BorderStroke(3.dp, if (isGlass) Color.White else cs.onSurface),
                        CircleShape
                    )
                } else Modifier
            )
            .then(
                if (isGlass && active && !isFocused) Modifier.background(cs.primary.copy(alpha = 0.38f), CircleShape)
                else if (isGlass && isFocused) Modifier.background(cs.primary.copy(alpha = 0.52f), CircleShape)
                else Modifier
            )
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = when {
                isFocused && isGlass -> Color.White
                isFocused -> cs.onPrimary
                isGlass && active -> Color.White
                isGlass -> Color.White.copy(alpha = if (enabled) 0.95f else 0.4f)
                active -> cs.onPrimary
                else -> cs.onSurface
            }
        )
    }
}

@Composable
internal fun ExpressivePlaybackButton(
    onClick: () -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    size: androidx.compose.ui.unit.Dp,
    focusRequester: FocusRequester? = null,
    accent: Boolean = false,
    badgeShape: String = "Cookie",
    rotationEnabled: Boolean = true
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        if (isFocused) 1.22f else 1f,
        spring(dampingRatio = 0.75f, stiffness = 1100f),
        label = "playBtnScale"
    )
    val cs = MaterialTheme.colorScheme
    val isGlass = LocalUiStyle.current == "LiquidGlass"
    val glassType = LocalLiquidGlassType.current

    if (isGlass) {
        Box(
            modifier = Modifier
                .size(size)
                .scale(scale)
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .onFocusChanged { isFocused = it.isFocused }
                .liquidGlass(
                    shape = CircleShape,
                    glassType = glassType,
                    cornerRadiusDp = size / 2,
                    isFocused = isFocused,
                    focusColor = cs.primary
                )
                .then(
                    if (accent) Modifier.background(cs.primary.copy(alpha = if (isFocused) 0.48f else 0.34f), CircleShape)
                    else if (isFocused) Modifier.background(cs.primaryContainer.copy(alpha = 0.30f), CircleShape)
                    else Modifier
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = androidx.compose.foundation.LocalIndication.current,
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(size * if (accent) 0.44f else 0.46f)
            )
        }
        return
    }

    val continuousRotation: Float
    val wavePhase: Float
    if (rotationEnabled) {
        val infiniteTransition = rememberInfiniteTransition(label = "playbackBtnAnim")
        continuousRotation = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(2400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "playRotAngle"
        ).value
        wavePhase = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2 * Math.PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(1600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "playWavePhase"
        ).value
    } else {
        continuousRotation = 0f
        wavePhase = 0f
    }

    val profile = remember(badgeShape) { parseShapeProfile(badgeShape) }
    val ampFraction = if (isFocused) 0.14f else 0.09f
    val spec = remember(profile, ampFraction) { WavySpec(profile, 8, ampFraction) }

    val containerColor = if (accent) cs.primary
    else if (isFocused) cs.primaryContainer
    else cs.surfaceContainerHigh.copy(alpha = 0.88f)

    val iconColor = if (accent) cs.onPrimary
    else if (isFocused) cs.onPrimaryContainer
    else cs.onSurface

    Box(
        modifier = Modifier
            .size(size)
            .scale(scale)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = androidx.compose.foundation.LocalIndication.current,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        if (accent) {
            androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                val strokePx = 5.dp.toPx()
                val center = Offset(this.size.width / 2f, this.size.height / 2f)
                val baseRadius = (min(this.size.width, this.size.height) - strokePx) / 2f
                val numWaves = 8
                val maxAmp = baseRadius * 0.14f * (0.5f + 0.5f * sin(wavePhase))

                drawCircle(
                    color = cs.primaryContainer.copy(alpha = 0.5f),
                    radius = baseRadius,
                    center = center,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = strokePx, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                )

                rotate(continuousRotation, center) {
                    val path = Path()
                    val steps = 100
                    for (i in 0..steps) {
                        val angleDeg = i * 360f / steps
                        val angleRad = Math.toRadians(angleDeg.toDouble())
                        val waveOffset = sin(angleRad * numWaves + wavePhase) * maxAmp
                        val r = baseRadius + waveOffset
                        val x = center.x + (r * cos(angleRad)).toFloat()
                        val y = center.y + (r * sin(angleRad)).toFloat()
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    path.close()

                    drawPath(
                        path = path,
                        color = cs.primary,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = strokePx, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(size * 0.62f)
                    .clip(CircleShape)
                    .background(cs.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = cs.onPrimary,
                    modifier = Modifier.size(size * 0.35f)
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .wavyBackground(spec, containerColor) { continuousRotation },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(size * 0.50f)
                )
            }
        }
    }
}

@Composable
internal fun ExpressiveRecentChannelCard(
    channel: com.kraftplay.openiptv.model.IptvChannel,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (isFocused) 1.1f else 1f, spring(dampingRatio = 0.75f, stiffness = 1100f), label = "recentScale")
    val cs = MaterialTheme.colorScheme
    val isGlass = LocalUiStyle.current == "LiquidGlass"
    val glassType = LocalLiquidGlassType.current

    Surface(
        shape = CircleShape,
        color = if (isGlass) Color.Transparent else if (isFocused) cs.primaryContainer else cs.surfaceContainerHigh.copy(alpha = 0.85f),
        modifier = Modifier
            .scale(scale)
            .then(
                if (isGlass) {
                    Modifier.liquidGlass(
                        shape = CircleShape,
                        glassType = glassType,
                        cornerRadiusDp = 24.dp,
                        isFocused = isFocused,
                        focusColor = cs.primary
                    )
                } else Modifier
            )
            .onFocusChanged { isFocused = it.isFocused || it.hasFocus }
            .then(
                if (isFocused && !isGlass) {
                    Modifier.border(BorderStroke(2.dp, Color.White), CircleShape)
                } else Modifier
            )
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = channel.logoUrl,
                contentDescription = null,
                modifier = Modifier.size(22.dp).padding(end = 6.dp),
                contentScale = ContentScale.Fit
            )
            Text(
                channel.name,
                color = if (isFocused) cs.onPrimaryContainer else cs.onSurface,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1
            )
        }
    }
}

internal fun formatPlaybackTime(positionMs: Long): String {
    val totalSeconds = (positionMs.coerceAtLeast(0L) / 1000L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0) {
        String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

fun android.content.Context.findActivity(): Activity? {
    var ctx = this
    while (ctx is android.content.ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}