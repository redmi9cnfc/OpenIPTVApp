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

// ============================================================================
// MATERIAL 3 EXPRESSIVE SETTINGS COMPONENTS
// Modern, animated, customizable settings UI based on Material 3 Expressive
// ============================================================================

enum class ShapeProfile { 
    SINE, CLOVER, BURST, SCALLOP, PENTAGON, HEXAGON, OCTAGON, STAR, SUNNY, PILL, TEARDROP, DIAMOND, SQUARE, CIRCLE 
}

data class WavySpec(
    val profile: ShapeProfile = ShapeProfile.SINE,
    val waves: Int = 10,
    val amplitudeFraction: Float = 0.08f
)

fun parseShapeProfile(name: String): ShapeProfile = when (name.lowercase()) {
    "clover", "клевер" -> ShapeProfile.CLOVER
    "burst", "вспышка" -> ShapeProfile.BURST
    "scallop", "фестон", "волна" -> ShapeProfile.SCALLOP
    "pentagon", "пятиугольник" -> ShapeProfile.PENTAGON
    "hexagon", "шестиугольник" -> ShapeProfile.HEXAGON
    "octagon", "восьмиугольник" -> ShapeProfile.OCTAGON
    "star", "звезда" -> ShapeProfile.STAR
    "sunny", "солнце", "солнышко" -> ShapeProfile.SUNNY
    "pill", "капсула" -> ShapeProfile.PILL
    "teardrop", "капля" -> ShapeProfile.TEARDROP
    "diamond", "ромб" -> ShapeProfile.DIAMOND
    "square", "квадрат" -> ShapeProfile.SQUARE
    "circle", "круг" -> ShapeProfile.CIRCLE
    else -> ShapeProfile.SINE
}

@Composable
fun ExpressiveLoadingIndicator(
    modifier: Modifier = Modifier,
    size: Dp = 68.dp,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
    strokeWidth: Dp = 6.dp
) {
    val infiniteTransition = rememberInfiniteTransition(label = "expressiveLoader")
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "loaderRot"
    )

    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "loaderWave"
    )

    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "loaderPulse"
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val strokePx = strokeWidth.toPx()
            val baseRadius = (min(this.size.width, this.size.height) - strokePx) / 2f
            val numWaves = 8
            val maxAmp = baseRadius * 0.12f * (0.5f + 0.5f * sin(wavePhase))

            // Background Track Circle
            drawCircle(
                color = trackColor,
                radius = baseRadius,
                center = center,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = strokePx, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            )

            // Wavy Morphing Animated Path
            val path = Path()
            val steps = 100
            for (i in 0..steps) {
                val angleDeg = (i * 360f / steps) + rotation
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
                color = color,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = strokePx, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            )
        }

        // Center Pulsing TV / Play Icon
        Box(
            modifier = Modifier
                .size(size * 0.45f)
                .scale(pulseScale)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Tv,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(size * 0.28f)
            )
        }
    }
}

@Composable
fun ExpressiveAmbientCanvas(enabled: Boolean = true) {
    if (!enabled) return
    val infiniteTransition = rememberInfiniteTransition(label = "ambientCanvas")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(20000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ambientPhase"
    )
    val primaryColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.07f)
    val secondaryColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.05f)

    Box(
        Modifier
            .fillMaxSize()
            .drawBehind {
                val center1 = Offset(
                    x = size.width * (0.3f + 0.2f * cos(Math.toRadians(phase.toDouble())).toFloat()),
                    y = size.height * (0.2f + 0.15f * sin(Math.toRadians(phase.toDouble())).toFloat())
                )
                val center2 = Offset(
                    x = size.width * (0.7f - 0.2f * sin(Math.toRadians(phase.toDouble())).toFloat()),
                    y = size.height * (0.8f - 0.15f * cos(Math.toRadians(phase.toDouble())).toFloat())
                )
                drawCircle(color = primaryColor, radius = size.width * 0.45f, center = center1)
                drawCircle(color = secondaryColor, radius = size.width * 0.5f, center = center2)
            }
    )
}

fun Modifier.wavyBackground(
    spec: WavySpec,
    color: Color,
    rotationProvider: () -> Float = { 0f }
): Modifier = this.drawBehind {
    val center = Offset(size.width / 2f, size.height / 2f)
    val radius = min(size.width, size.height) / 2f
    val rot = rotationProvider()
    val maxAmp = radius * spec.amplitudeFraction

    if (spec.profile == ShapeProfile.CIRCLE) {
        drawCircle(color = color, radius = radius, center = center)
        return@drawBehind
    }

    rotate(rot, center) {
        when (spec.profile) {
            ShapeProfile.SQUARE -> {
                val corner = radius * 0.45f
                drawRoundRect(
                    color = color,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = Size(radius * 2f, radius * 2f),
                    cornerRadius = CornerRadius(corner, corner)
                )
            }
            ShapeProfile.PILL -> {
                val corner = radius * 0.85f
                drawRoundRect(
                    color = color,
                    topLeft = Offset(center.x - radius, center.y - radius * 0.75f),
                    size = Size(radius * 2f, radius * 1.5f),
                    cornerRadius = CornerRadius(corner, corner)
                )
            }
            ShapeProfile.DIAMOND, ShapeProfile.PENTAGON, ShapeProfile.HEXAGON, ShapeProfile.OCTAGON, ShapeProfile.STAR, ShapeProfile.BURST -> {
                val sides = when (spec.profile) {
                    ShapeProfile.DIAMOND -> 4
                    ShapeProfile.PENTAGON -> 5
                    ShapeProfile.HEXAGON -> 6
                    ShapeProfile.OCTAGON -> 8
                    ShapeProfile.STAR -> 10
                    ShapeProfile.BURST -> 24
                    else -> 4
                }
                val path = Path()
                for (i in 0 until sides) {
                    val angleDeg = (i * 360f / sides) - 90f
                    val angleRad = Math.toRadians(angleDeg.toDouble())
                    val r = if (spec.profile == ShapeProfile.STAR && i % 2 != 0) radius * 0.5f
                            else if (spec.profile == ShapeProfile.BURST && i % 2 != 0) radius * 0.75f
                            else radius
                    val x = center.x + (r * cos(angleRad)).toFloat()
                    val y = center.y + (r * sin(angleRad)).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                drawPath(path, color)
            }
            ShapeProfile.TEARDROP -> {
                val path = Path()
                path.moveTo(center.x, center.y - radius)
                path.cubicTo(
                    center.x + radius, center.y - radius * 0.5f,
                    center.x + radius, center.y + radius,
                    center.x, center.y + radius
                )
                path.cubicTo(
                    center.x - radius, center.y + radius,
                    center.x - radius, center.y - radius * 0.5f,
                    center.x, center.y - radius
                )
                path.close()
                drawPath(path, color)
            }
            ShapeProfile.SINE, ShapeProfile.CLOVER, ShapeProfile.SCALLOP, ShapeProfile.SUNNY -> {
                val waves = when (spec.profile) {
                    ShapeProfile.CLOVER -> 4
                    ShapeProfile.SCALLOP -> 8
                    ShapeProfile.SUNNY -> 8
                    else -> spec.waves
                }
                val amp = if (spec.profile == ShapeProfile.SUNNY) radius * 0.18f else maxAmp
                val path = Path()
                val steps = 120
                for (i in 0..steps) {
                    val angleDeg = i * 360f / steps
                    val angleRad = Math.toRadians(angleDeg.toDouble())
                    val waveOffset = sin(angleRad * waves) * amp
                    val r = radius - amp + waveOffset
                    val x = center.x + (r * cos(angleRad)).toFloat()
                    val y = center.y + (r * sin(angleRad)).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                drawPath(path, color)
            }
            else -> {
                drawCircle(color = color, radius = radius, center = center)
            }
        }
    }
}
