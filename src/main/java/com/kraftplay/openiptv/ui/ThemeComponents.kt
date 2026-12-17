package com.kraftplay.openiptv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

val LocalIsAuto = staticCompositionLocalOf { false }
val LocalUiStyle = staticCompositionLocalOf { "Material3" }
val LocalLiquidGlassType = staticCompositionLocalOf { "Soft" }

/**
 * Layered glass rendering modeled after `millkivey/liquid-glass` edge profiles:
 * - Soft: gentle curved bevel with smooth top-left shine and soft clear center.
 * - Round: crisp convex rim around the perimeter with strong top/bottom specular return.
 * - Drop: deep water-drop lens with clear center and subtle chromatic rainbow dispersion on the rim.
 * - Lip: upturned saucer-rim with a double outer + inner specular edge.
 */
fun Modifier.liquidGlass(
    shape: Shape,
    glassType: String = "Soft",
    cornerRadiusDp: Dp = 24.dp,
    isFocused: Boolean = false,
    focusColor: Color = Color.White,
    tintColor: Color = Color.White
): Modifier {
    val bgBrush = when (glassType) {
        "Round" -> Brush.linearGradient(
            colors = listOf(
                tintColor.copy(alpha = 0.14f),
                tintColor.copy(alpha = 0.05f),
                tintColor.copy(alpha = 0.11f)
            )
        )
        "Drop" -> Brush.radialGradient(
            colors = listOf(
                tintColor.copy(alpha = 0.03f),
                tintColor.copy(alpha = 0.08f),
                tintColor.copy(alpha = 0.16f)
            )
        )
        "Lip" -> Brush.verticalGradient(
            colors = listOf(
                tintColor.copy(alpha = 0.16f),
                tintColor.copy(alpha = 0.04f),
                tintColor.copy(alpha = 0.13f)
            )
        )
        else -> Brush.verticalGradient( // Soft
            colors = listOf(
                tintColor.copy(alpha = 0.12f),
                tintColor.copy(alpha = 0.05f),
                tintColor.copy(alpha = 0.08f)
            )
        )
    }

    val outerStrokeWidth = when {
        isFocused -> 2.5.dp
        glassType == "Drop" -> 1.6.dp
        glassType == "Round" -> 1.4.dp
        glassType == "Lip" -> 1.4.dp
        else -> 1.dp
    }

    val outerBorderBrush = if (isFocused) {
        Brush.linearGradient(listOf(focusColor, focusColor.copy(alpha = 0.75f)))
    } else {
        when (glassType) {
            "Round" -> Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.55f),
                    Color.White.copy(alpha = 0.14f),
                    Color.White.copy(alpha = 0.40f)
                )
            )
            "Drop" -> Brush.linearGradient(
                colors = listOf(
                    Color(0xFF7CE8FF).copy(alpha = 0.65f),
                    Color.White.copy(alpha = 0.55f),
                    Color(0xFFFF8AE2).copy(alpha = 0.50f),
                    Color(0xFF8AB4FF).copy(alpha = 0.60f)
                )
            )
            "Lip" -> Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.60f),
                    Color.White.copy(alpha = 0.18f),
                    Color.White.copy(alpha = 0.45f)
                )
            )
            else -> Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.38f),
                    Color.White.copy(alpha = 0.10f),
                    Color.White.copy(alpha = 0.24f)
                )
            )
        }
    }

    return this
        .clip(shape)
        .background(bgBrush)
        .border(width = outerStrokeWidth, brush = outerBorderBrush, shape = shape)
        .drawWithContent {
            drawContent()
            val radiusPx = cornerRadiusDp.toPx()
            // Subtle dark hairline shade inside outer edge (--glass-shade)
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.14f),
                topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
                size = Size(
                    (size.width - 2.dp.toPx()).coerceAtLeast(0f),
                    (size.height - 2.dp.toPx()).coerceAtLeast(0f)
                ),
                cornerRadius = CornerRadius((radiusPx - 1.dp.toPx()).coerceAtLeast(0f)),
                style = Stroke(width = 0.8.dp.toPx())
            )
            // Lip profile: second upturned inner saucer rim
            if (glassType == "Lip") {
                val inset = 3.5.dp.toPx()
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.32f),
                            Color.Transparent,
                            Color.White.copy(alpha = 0.22f)
                        )
                    ),
                    topLeft = Offset(inset, inset),
                    size = Size(
                        (size.width - inset * 2).coerceAtLeast(0f),
                        (size.height - inset * 2).coerceAtLeast(0f)
                    ),
                    cornerRadius = CornerRadius((radiusPx - inset).coerceAtLeast(0f)),
                    style = Stroke(width = 1.dp.toPx())
                )
            }
        }
}

fun liquidGlassBorder(
    glassType: String,
    isFocused: Boolean = false,
    focusColor: Color = Color.White
): BorderStroke {
    if (isFocused) return BorderStroke(2.5.dp, focusColor)
    return when (glassType) {
        "Round" -> BorderStroke(1.4.dp, Color.White.copy(alpha = 0.42f))
        "Drop" -> BorderStroke(
            1.6.dp,
            Brush.linearGradient(
                listOf(
                    Color(0xFF7CE8FF).copy(alpha = 0.65f),
                    Color.White.copy(alpha = 0.55f),
                    Color(0xFFFF8AE2).copy(alpha = 0.50f)
                )
            )
        )
        "Lip" -> BorderStroke(1.4.dp, Color.White.copy(alpha = 0.48f))
        else -> BorderStroke(1.dp, Color.White.copy(alpha = 0.32f))
    }
}

fun liquidGlassContainerColor(glassType: String): Color = when (glassType) {
    "Round" -> Color.White.copy(alpha = 0.10f)
    "Drop" -> Color.White.copy(alpha = 0.06f)
    "Lip" -> Color.White.copy(alpha = 0.11f)
    else -> Color.White.copy(alpha = 0.08f)
}

@Composable
fun InPageDialog(
    onDismissRequest: () -> Unit,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
    confirmButton: @Composable (() -> Unit)? = null,
    dismissButton: @Composable (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh
) {
    val isAuto = LocalIsAuto.current
    val isGlass = LocalUiStyle.current == "LiquidGlass"
    val glassType = LocalLiquidGlassType.current
    val resolvedShape = if (isGlass) RoundedCornerShape(24.dp) else shape
    val resolvedColor = if (isGlass) Color.Transparent else containerColor

    if (isAuto) {
        BackHandler(onBack = onDismissRequest)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(if (isGlass) Color.Transparent else Color.Black.copy(alpha = 0.45f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismissRequest
                ),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = modifier
                    .fillMaxWidth(0.92f)
                    .padding(16.dp)
                    .then(
                        if (isGlass) Modifier.liquidGlass(shape = resolvedShape, glassType = glassType)
                        else Modifier
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                shape = resolvedShape,
                color = resolvedColor,
                tonalElevation = if (isGlass) 0.dp else 8.dp
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    if (title != null) {
                        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                            title()
                        }
                        Spacer(Modifier.height(12.dp))
                    }
                    if (text != null) {
                        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant) {
                            text()
                        }
                        Spacer(Modifier.height(16.dp))
                    }
                    if (confirmButton != null || dismissButton != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (dismissButton != null) {
                                dismissButton()
                                Spacer(Modifier.width(8.dp))
                            }
                            if (confirmButton != null) {
                                confirmButton()
                            }
                        }
                    }
                }
            }
        }
    } else {
        AlertDialog(
            onDismissRequest = onDismissRequest,
            title = title,
            text = text,
            confirmButton = { confirmButton?.invoke() },
            dismissButton = dismissButton?.let { { it.invoke() } },
            modifier = if (isGlass) modifier.liquidGlass(shape = resolvedShape, glassType = glassType) else modifier,
            shape = resolvedShape,
            containerColor = if (isGlass) Color(0xFF0E131B).copy(alpha = 0.52f) else containerColor
        )
    }
}

@Composable
fun StyledCard(
    modifier: Modifier = Modifier,
    uiStyle: String,
    content: @Composable ColumnScope.() -> Unit
) {
    if (uiStyle == "LiquidGlass") {
        val glassType = LocalLiquidGlassType.current
        Box(
            modifier = modifier.liquidGlass(
                shape = RoundedCornerShape(28.dp),
                glassType = glassType,
                cornerRadiusDp = 28.dp
            )
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                content()
            }
        }
    } else {
        Card(
            modifier = modifier,
            shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
            )
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                content()
            }
        }
    }
}

@Composable
fun StyledBackground(
    uiStyle: String,
    content: @Composable () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        content()
    }
}
