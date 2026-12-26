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
fun WavyEpgProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant
) {
    val infiniteTransition = rememberInfiniteTransition(label = "wavyProgress")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 2f * Math.PI.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )

    androidx.compose.foundation.Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val centerY = height / 2f
        val filledWidth = (width * progress.coerceIn(0f, 1f))

        if (filledWidth < width) {
            drawLine(
                color = trackColor,
                start = Offset(filledWidth, centerY),
                end = Offset(width, centerY),
                strokeWidth = (height * 0.5f).coerceAtLeast(2.dp.toPx()),
                cap = androidx.compose.ui.graphics.StrokeCap.Round
            )
        }

        if (filledWidth > 0f) {
            val wavePath = Path()
            val waveLength = 20.dp.toPx()
            val amplitude = (height * 0.4f).coerceAtLeast(2.dp.toPx())

            wavePath.moveTo(0f, centerY)
            var x = 0f
            val step = 2.dp.toPx()
            while (x <= filledWidth) {
                val y = centerY + sin((x / waveLength) * 2f * Math.PI.toFloat() - phase) * amplitude
                wavePath.lineTo(x, y)
                x += step
            }

            drawPath(
                path = wavePath,
                color = color,
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = (height * 0.7f).coerceAtLeast(2.dp.toPx()),
                    cap = androidx.compose.ui.graphics.StrokeCap.Round
                )
            )
        }
    }
}

@Composable
fun GlowEpgProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant
) {
    val infiniteTransition = rememberInfiniteTransition(label = "glowProgress")
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowAlpha"
    )

    androidx.compose.foundation.Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val centerY = height / 2f
        val filledWidth = (width * progress.coerceIn(0f, 1f))

        drawLine(
            color = trackColor,
            start = Offset(0f, centerY),
            end = Offset(width, centerY),
            strokeWidth = height,
            cap = androidx.compose.ui.graphics.StrokeCap.Round
        )

        if (filledWidth > 0f) {
            val glowColor = color.copy(alpha = glowAlpha)
            val brush = androidx.compose.ui.graphics.Brush.horizontalGradient(
                colors = listOf(color.copy(alpha = 0.6f), color, Color.White),
                startX = 0f,
                endX = filledWidth
            )

            drawLine(
                color = glowColor.copy(alpha = glowAlpha * 0.5f),
                start = Offset(0f, centerY),
                end = Offset(filledWidth, centerY),
                strokeWidth = height * 1.8f,
                cap = androidx.compose.ui.graphics.StrokeCap.Round
            )

            drawLine(
                brush = brush,
                start = Offset(0f, centerY),
                end = Offset(filledWidth, centerY),
                strokeWidth = height,
                cap = androidx.compose.ui.graphics.StrokeCap.Round
            )
        }
    }
}

@Composable
fun SolidEpgProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant
) {
    LinearProgressIndicator(
        progress = { progress.coerceIn(0f, 1f) },
        modifier = modifier.clip(CircleShape),
        color = color,
        trackColor = trackColor
    )
}

@Composable
fun EpgProgressBar(
    progress: Float,
    style: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant
) {
    when (style.trim().lowercase(java.util.Locale.ROOT)) {
        "wavy", "волнистый" -> WavyEpgProgressBar(
            progress = progress,
            modifier = modifier,
            color = color,
            trackColor = trackColor
        )
        "glow", "glowing", "светящийся" -> GlowEpgProgressBar(
            progress = progress,
            modifier = modifier,
            color = color,
            trackColor = trackColor
        )
        else -> SolidEpgProgressBar(
            progress = progress,
            modifier = modifier,
            color = color,
            trackColor = trackColor
        )
    }
}
