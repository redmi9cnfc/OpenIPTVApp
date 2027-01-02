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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * AGSL shader for real iOS-style Liquid Glass edge refraction distortion (API 33+).
 * Warps pixels near the rounded-rect perimeter inward/outward using an SDF normal.
 */
private const val LIQUID_GLASS_EDGE_WARP_AGSL = """
    uniform shader content;
    uniform float2 size;
    uniform float radius;
    uniform float edgeWidth;
    uniform float strength;

    float sdRoundRect(float2 p, float2 b, float r) {
        float2 q = abs(p) - b + float2(r);
        return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
    }

    half4 main(float2 fragCoord) {
        float2 halfSize = max(size * 0.5, float2(1.0));
        float r = clamp(radius, 0.0, min(halfSize.x, halfSize.y));
        float2 p = fragCoord - halfSize;
        float d = sdRoundRect(p, halfSize, r);

        // Inside the element and within edgeWidth of the curved rim
        float edgeMask = 1.0 - smoothstep(0.0, edgeWidth, -d);
        if (edgeMask <= 0.001) {
            return content.eval(fragCoord);
        }

        // Compute outward SDF normal using finite differences
        float eps = 1.5;
        float dx = sdRoundRect(p + float2(eps, 0.0), halfSize, r) - sdRoundRect(p - float2(eps, 0.0), halfSize, r);
        float dy = sdRoundRect(p + float2(0.0, eps), halfSize, r) - sdRoundRect(p - float2(0.0, eps), halfSize, r);
        float2 n = normalize(float2(dx, dy) + float2(0.0001));

        // Curved lens displacement (strongest right along the bent lip)
        float curve = edgeMask * edgeMask;
        float2 sampleCoord = clamp(fragCoord - n * (curve * strength), float2(0.0), size - float2(1.0));
        return content.eval(sampleCoord);
    }
"""

val LocalIsAuto = staticCompositionLocalOf { false }
val LocalUiStyle = staticCompositionLocalOf { "Material3" }
val LocalLiquidGlassType = staticCompositionLocalOf { "Soft" }
val LocalLiquidGlassEdgeMode = staticCompositionLocalOf { "Shine" }

/**
 * Snapshot-backed global edge mode read inside drawWithContent so all
 * Modifier.liquidGlass call sites update instantaneously without
 * Modifier.composed overhead during fast Android TV scrolling.
 */
object LiquidGlassEdgeState {
    var mode by mutableStateOf("Shine")

    private val cachedShader = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        object : ThreadLocal<RuntimeShader>() {
            override fun initialValue(): RuntimeShader = RuntimeShader(LIQUID_GLASS_EDGE_WARP_AGSL)
        }
    } else null

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun getOrCreateShader(): RuntimeShader = cachedShader!!.get()!!
}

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
        .graphicsLayer {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && LiquidGlassEdgeState.mode == "Curved") {
                val w = size.width
                val h = size.height
                if (w > 2f && h > 2f) {
                    val shader = LiquidGlassEdgeState.getOrCreateShader()
                    shader.setFloatUniform("size", w, h)
                    shader.setFloatUniform("radius", cornerRadiusDp.toPx())
                    shader.setFloatUniform("edgeWidth", 10.dp.toPx().coerceAtMost(minOf(w, h) * 0.28f))
                    shader.setFloatUniform("strength", 3.5.dp.toPx())
                    renderEffect = AndroidRenderEffect
                        .createRuntimeShaderEffect(shader, "content")
                        .asComposeRenderEffect()
                }
            } else {
                renderEffect = null
            }
        }
        .background(bgBrush)
        .border(width = outerStrokeWidth, brush = outerBorderBrush, shape = shape)
        .drawWithContent {
            drawContent()
            val radiusPx = cornerRadiusDp.toPx()
            val edgeMode = LiquidGlassEdgeState.mode
            if (edgeMode == "Curved") {
                // Curved bevel edges without bright highlight/glow
                val edgeDepth = 9.dp.toPx().coerceAtMost(minOf(size.width, size.height) * 0.25f)

                // Soft inner concave shading along all four edges (no white glow)
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.20f),
                            Color.Black.copy(alpha = 0.04f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = edgeDepth
                    ),
                    cornerRadius = CornerRadius(radiusPx)
                )
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.04f),
                            Color.Black.copy(alpha = 0.22f)
                        ),
                        startY = (size.height - edgeDepth).coerceAtLeast(0f),
                        endY = size.height
                    ),
                    cornerRadius = CornerRadius(radiusPx)
                )
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.14f),
                            Color.Transparent
                        ),
                        startX = 0f,
                        endX = edgeDepth * 0.85f
                    ),
                    cornerRadius = CornerRadius(radiusPx)
                )
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.14f)
                        ),
                        startX = (size.width - edgeDepth * 0.85f).coerceAtLeast(0f),
                        endX = size.width
                    ),
                    cornerRadius = CornerRadius(radiusPx)
                )

                // Subtle curved edge contour (no bright specular rim)
                val creaseInset = 1.dp.toPx()
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.18f),
                    topLeft = Offset(creaseInset, creaseInset),
                    size = Size(
                        (size.width - creaseInset * 2f).coerceAtLeast(0f),
                        (size.height - creaseInset * 2f).coerceAtLeast(0f)
                    ),
                    cornerRadius = CornerRadius((radiusPx - creaseInset).coerceAtLeast(0f)),
                    style = Stroke(width = 1.dp.toPx())
                )
            } else {
                // Default "Shine": crisp edge sheen (--glass-shade)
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
            }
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

val LocalInternetBgEnabled = androidx.compose.runtime.compositionLocalOf { false }
val LocalInternetBgIntervalSec = androidx.compose.runtime.compositionLocalOf { 30 }
val LocalInternetBgDimEnabled = androidx.compose.runtime.compositionLocalOf { true }
val LocalInternetBgDimPercent = androidx.compose.runtime.compositionLocalOf { 35 }

private val SCENIC_BG_URLS = listOf(
    "https://images.unsplash.com/photo-1506744038136-46273834b3fb?w=1280&q=75&auto=format&fit=crop",
    "https://images.unsplash.com/photo-1469474968028-56623f02e42e?w=1280&q=75&auto=format&fit=crop",
    "https://images.unsplash.com/photo-1470071459604-3b5ec3a7fe05?w=1280&q=75&auto=format&fit=crop",
    "https://images.unsplash.com/photo-1441974231531-c6227db76b6e?w=1280&q=75&auto=format&fit=crop",
    "https://images.unsplash.com/photo-1501785888041-af3ef285b470?w=1280&q=75&auto=format&fit=crop",
    "https://images.unsplash.com/photo-1472214103451-9374bd1c798e?w=1280&q=75&auto=format&fit=crop",
    "https://images.unsplash.com/photo-1507525428034-b723cf961d3e?w=1280&q=75&auto=format&fit=crop",
    "https://images.unsplash.com/photo-1519681393784-d120267933ba?w=1280&q=75&auto=format&fit=crop",
    "https://images.unsplash.com/photo-1433086966358-54859d0ed716?w=1280&q=75&auto=format&fit=crop",
    "https://images.unsplash.com/photo-1493246507139-91e8fad9978e?w=1280&q=75&auto=format&fit=crop",
    "https://picsum.photos/id/10/1280/720",
    "https://picsum.photos/id/14/1280/720",
    "https://picsum.photos/id/16/1280/720",
    "http://picsum.photos/id/10/1280/720",
    "http://picsum.photos/id/14/1280/720"
)

@Composable
fun InternetBackgroundLayer(
    intervalSec: Int,
    modifier: Modifier = Modifier,
    dimEnabled: Boolean = LocalInternetBgDimEnabled.current,
    dimPercent: Int = LocalInternetBgDimPercent.current
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val bgIndex = androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableIntStateOf((System.currentTimeMillis() / 1000L).toInt().mod(SCENIC_BG_URLS.size))
    }
    val isLoaded = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val errorCount = androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val lastError = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    val useAmbientFallback = errorCount.intValue >= SCENIC_BG_URLS.size

    androidx.compose.runtime.LaunchedEffect(intervalSec, useAmbientFallback) {
        if (intervalSec > 0 && !useAmbientFallback) {
            while (true) {
                kotlinx.coroutines.delay(intervalSec * 1000L)
                bgIndex.intValue = (bgIndex.intValue + 1) % SCENIC_BG_URLS.size
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (!isLoaded.value) {
            ExpressiveAmbientCanvas(enabled = true)
        }
        if (!useAmbientFallback) {
            val url = SCENIC_BG_URLS[bgIndex.intValue.coerceIn(0, SCENIC_BG_URLS.lastIndex)]
            val request = androidx.compose.runtime.remember(url) {
                coil.request.ImageRequest.Builder(context)
                    .data(url)
                    .addHeader("User-Agent", "Mozilla/5.0 (Linux; Android TV) OpenIPTV/6.7")
                    .allowHardware(false)
                    .size(1280, 720)
                    .crossfade(true)
                    .build()
            }
            coil.compose.AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                onSuccess = {
                    isLoaded.value = true
                    errorCount.intValue = 0
                    lastError.value = null
                },
                onError = { state ->
                    isLoaded.value = false
                    val err = state.result.throwable
                    val msg = "${err.javaClass.simpleName}: ${err.message ?: "unknown"}"
                    lastError.value = "BG error (${errorCount.intValue + 1}/${SCENIC_BG_URLS.size}): $msg | $url"
                    com.kraftplay.openiptv.util.AppLogger.e("InternetBg", "Failed to load $url", err)
                    if (errorCount.intValue < SCENIC_BG_URLS.size) {
                        errorCount.intValue += 1
                        bgIndex.intValue = (bgIndex.intValue + 1) % SCENIC_BG_URLS.size
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
            if (isLoaded.value && dimEnabled && dimPercent > 0) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = (dimPercent / 100f).coerceIn(0f, 0.9f)))
                )
            }
        }
        val errText = lastError.value
        if (!isLoaded.value && !errText.isNullOrBlank()) {
            androidx.compose.material3.Text(
                text = errText,
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 3,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 64.dp, start = 16.dp, end = 16.dp)
                    .background(Color.Red.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
fun StyledBackground(
    uiStyle: String,
    content: @Composable () -> Unit
) {
    val internetBgEnabled = LocalInternetBgEnabled.current
    val intervalSec = LocalInternetBgIntervalSec.current
    val dimEnabled = LocalInternetBgDimEnabled.current
    val dimPercent = LocalInternetBgDimPercent.current

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (internetBgEnabled) {
            InternetBackgroundLayer(
                intervalSec = intervalSec,
                dimEnabled = dimEnabled,
                dimPercent = dimPercent
            )
        }
        content()
    }
}
