package com.kraftplay.openiptv.model

import kotlinx.serialization.Serializable
import java.util.Locale
import kotlin.math.abs
import kotlin.random.Random

@Serializable
data class CustomThemeConfig(
    val enabled: Boolean = true,
    val isLightTheme: Boolean = false,
    val backgroundColorHex: String = "#0A0A12",
    val primaryColorHex: String = "#00FFCC",
    val secondaryColorHex: String = "#7C4DFF",
    val accentColorHex: String = "#FF007F",
    val surfaceColorHex: String = "#121226",
    val surfaceVariantColorHex: String = "#1D1D3B",
    val textColorHex: String = "#E0E0FF",
    val secondaryTextColorHex: String = "#A5A8C8",
    val topBarColorHex: String = "#181830",
    val cardBorderColorHex: String = "#00FFCC",
    val badgeColorHex: String = "#00FFCC",
    val cardCornerRadiusDp: Int = 22,
    val cardAlpha: Float = 0.92f,
    val glassEffect: Boolean = false,
    // Extended app-wide appearance & UI settings (optional in JSON; applied when present)
    val uiStyle: String? = null,
    val fontSize: Float? = null,
    val listSize: String? = null,
    val epgProgressStyle: String? = null,
    val badgeShape: String? = null,
    val badgeColor: String? = null,
    val cardBadgeStyle: String? = null,
    val playerGlassTint: String? = null,
    val expressiveGlow: Boolean? = null,
    val motionBlur: Boolean? = null,
    val ambientCanvas: Boolean? = null,
    val iconRotationEnabled: Boolean? = null,
    val dynamicCategoryIcons: Boolean? = null,
    val showClock: Boolean? = null,
    val topBarPosition: String? = null,
    val springScale: Float? = null,
    val waveAmplitude: Float? = null,
    val waveSpeed: Float? = null
) {
    companion object {
        val DEFAULT = CustomThemeConfig(enabled = false)

        val SAMPLE_CYBERPUNK = """
        {
          "enabled": true,
          "isLightTheme": false,
          "backgroundColorHex": "#0D0221",
          "primaryColorHex": "#00F0FF",
          "secondaryColorHex": "#9D4EDD",
          "accentColorHex": "#FF007F",
          "surfaceColorHex": "#1A0836",
          "surfaceVariantColorHex": "#28104E",
          "textColorHex": "#F6F7F8",
          "secondaryTextColorHex": "#B8B2D8",
          "topBarColorHex": "#260C4E",
          "cardBorderColorHex": "#00F0FF",
          "badgeColorHex": "#FF007F",
          "cardCornerRadiusDp": 24,
          "cardAlpha": 0.85,
          "glassEffect": true,
          "uiStyle": "LiquidGlass",
          "fontSize": 14.0,
          "listSize": "Standard",
          "epgProgressStyle": "Wavy",
          "badgeShape": "Cookie",
          "badgeColor": "Cyan",
          "cardBadgeStyle": "Floating Pill",
          "playerGlassTint": "Dark Glass",
          "expressiveGlow": true,
          "motionBlur": false,
          "ambientCanvas": true,
          "iconRotationEnabled": false,
          "dynamicCategoryIcons": true,
          "showClock": true,
          "topBarPosition": "Top",
          "springScale": 1.08,
          "waveAmplitude": 0.08,
          "waveSpeed": 1.0
        }
        """.trimIndent()

        val SAMPLE_GOLD = """
        {
          "enabled": true,
          "isLightTheme": false,
          "backgroundColorHex": "#14100B",
          "primaryColorHex": "#FFD700",
          "secondaryColorHex": "#FFA000",
          "accentColorHex": "#FF9900",
          "surfaceColorHex": "#241D13",
          "surfaceVariantColorHex": "#32281A",
          "textColorHex": "#FFF8E7",
          "secondaryTextColorHex": "#D4C4A8",
          "topBarColorHex": "#302619",
          "cardBorderColorHex": "#FFD700",
          "badgeColorHex": "#FFD700",
          "cardCornerRadiusDp": 20,
          "cardAlpha": 0.95,
          "glassEffect": false,
          "uiStyle": "Material3",
          "epgProgressStyle": "Wavy",
          "badgeShape": "Squircle",
          "badgeColor": "Orange",
          "expressiveGlow": true,
          "ambientCanvas": true
        }
        """.trimIndent()

        val SAMPLE_MONET = """
        {
          "enabled": true,
          "isLightTheme": false,
          "backgroundColorHex": "#0F141C",
          "primaryColorHex": "#A8C7FA",
          "secondaryColorHex": "#7CACF8",
          "accentColorHex": "#7CACF8",
          "surfaceColorHex": "#1E2430",
          "surfaceVariantColorHex": "#2A3344",
          "textColorHex": "#E1E2E6",
          "secondaryTextColorHex": "#AEB4C0",
          "topBarColorHex": "#283040",
          "cardBorderColorHex": "#A8C7FA",
          "badgeColorHex": "#A8C7FA",
          "cardCornerRadiusDp": 28,
          "cardAlpha": 0.92,
          "glassEffect": true,
          "uiStyle": "LiquidGlass",
          "epgProgressStyle": "Wavy",
          "badgeShape": "Cookie",
          "badgeColor": "Blue",
          "expressiveGlow": true,
          "ambientCanvas": true
        }
        """.trimIndent()

        fun generateRandom(): CustomThemeConfig {
            val useProcedural = Random.nextBoolean()
            val isLight = if (useProcedural) Random.nextFloat() < 0.18f else false

            val c = if (!useProcedural) {
                val palettes = listOf(
                    listOf("#0D0221", "#00F0FF", "#9D4EDD", "#FF007F", "#1A0836", "#28104E", "#F6F7F8", "#B8B2D8", "#260C4E"),
                    listOf("#14100B", "#FFD700", "#FFA000", "#FF9900", "#241D13", "#32281A", "#FFF8E7", "#D4C4A8", "#302619"),
                    listOf("#061A14", "#00FF87", "#2DD4BF", "#60EFF2", "#0F2B22", "#173D31", "#E8FFF8", "#9DD4C2", "#173E32"),
                    listOf("#0F0C1B", "#B18CFF", "#7C3AED", "#FF6584", "#1E1833", "#2B2248", "#F2ECFF", "#C0B4DF", "#2B2248"),
                    listOf("#1C0C0B", "#FF5E36", "#FB923C", "#FFAE00", "#2E1513", "#3F1E1B", "#FFEFEA", "#DAB8B0", "#401E1B"),
                    listOf("#0B151F", "#82C8FF", "#38BDF8", "#50E3C2", "#152433", "#1F3448", "#EBF5FF", "#A7C4DD", "#1F3448"),
                    listOf("#12001A", "#FF0055", "#C026D3", "#00E5FF", "#220030", "#330048", "#FFEBF2", "#D3A6BA", "#330048"),
                    listOf("#0A1118", "#38BDF8", "#6366F1", "#818CF8", "#14202C", "#1E2F40", "#F0F9FF", "#A5C0D6", "#1E2F40"),
                    listOf("#000000", "#39FF14", "#00E676", "#00BFA5", "#111611", "#1B241B", "#F1FFF0", "#9BC299", "#151D15"),
                    listOf("#1A120B", "#E5B80B", "#D97706", "#F59E0B", "#2A1E13", "#3B2B1C", "#FFFBEB", "#D6C39A", "#352618"),
                    listOf("#0D1B2A", "#E07A5F", "#F2CC8F", "#81B29A", "#1B263B", "#273752", "#F4F1DE", "#B8C4D4", "#223047"),
                    listOf("#160F29", "#F72585", "#7209B7", "#4CC9F0", "#241942", "#32235B", "#F8F7FF", "#BEB5DB", "#2D1F52")
                )
                palettes.random()
            } else {
                val baseHue = Random.nextFloat() * 360f
                val accentHue = (baseHue + listOf(30f, 60f, 150f, 180f, 210f).random()) % 360f
                val secHue = (baseHue + listOf(25f, 45f, 300f).random()) % 360f
                if (isLight) {
                    listOf(
                        hslToHex(baseHue, 0.25f, 0.96f),
                        hslToHex(baseHue, 0.80f, 0.42f),
                        hslToHex(secHue, 0.72f, 0.48f),
                        hslToHex(accentHue, 0.85f, 0.48f),
                        hslToHex(baseHue, 0.22f, 0.91f),
                        hslToHex(baseHue, 0.20f, 0.86f),
                        "#12151C",
                        "#4A5162",
                        hslToHex(baseHue, 0.25f, 0.88f)
                    )
                } else {
                    val bgLightness = listOf(0.04f, 0.07f, 0.10f).random()
                    listOf(
                        hslToHex(baseHue, 0.42f, bgLightness),
                        hslToHex(baseHue, 0.90f, 0.62f),
                        hslToHex(secHue, 0.82f, 0.60f),
                        hslToHex(accentHue, 0.92f, 0.60f),
                        hslToHex(baseHue, 0.36f, bgLightness + 0.06f),
                        hslToHex(baseHue, 0.34f, bgLightness + 0.11f),
                        "#F4F6FB",
                        "#B0B8CC",
                        hslToHex(baseHue, 0.38f, bgLightness + 0.09f)
                    )
                }
            }

            val glass = Random.nextBoolean()
            val radius = listOf(12, 16, 20, 24, 28, 32).random()
            val alpha = listOf(0.80f, 0.86f, 0.92f, 0.96f).random()

            return CustomThemeConfig(
                enabled = true,
                isLightTheme = isLight,
                backgroundColorHex = c[0],
                primaryColorHex = c[1],
                secondaryColorHex = c[2],
                accentColorHex = c[3],
                surfaceColorHex = c[4],
                surfaceVariantColorHex = c[5],
                textColorHex = c[6],
                secondaryTextColorHex = c[7],
                topBarColorHex = c[8],
                cardBorderColorHex = c[1],
                badgeColorHex = c[3],
                cardCornerRadiusDp = radius,
                cardAlpha = alpha,
                glassEffect = glass,
                uiStyle = if (glass) "LiquidGlass" else "Material3",
                fontSize = listOf(13f, 14f, 15f, 16f).random(),
                listSize = listOf("Standard", "Compact", "Large", "LargeCards", "SmallCards").random(),
                epgProgressStyle = listOf("Wavy", "Linear", "Pill").random(),
                badgeShape = listOf("Cookie", "Circle", "Squircle", "Rounded").random(),
                badgeColor = listOf("Purple", "Blue", "Green", "Red", "Orange", "Pink", "Cyan").random(),
                cardBadgeStyle = listOf("Floating Pill", "Compact").random(),
                playerGlassTint = listOf("Dark Glass", "Accent Tint").random(),
                expressiveGlow = Random.nextBoolean(),
                motionBlur = Random.nextFloat() < 0.35f,
                ambientCanvas = Random.nextFloat() < 0.80f,
                iconRotationEnabled = Random.nextFloat() < 0.25f,
                dynamicCategoryIcons = true,
                showClock = true,
                topBarPosition = listOf("Top", "Top", "Top", "Bottom", "Left").random(),
                springScale = listOf(1.04f, 1.06f, 1.08f, 1.10f).random(),
                waveAmplitude = listOf(0.05f, 0.08f, 0.12f).random(),
                waveSpeed = listOf(0.8f, 1.0f, 1.3f).random()
            )
        }

        private fun hslToHex(h: Float, s: Float, l: Float): String {
            val c = (1f - abs(2f * l - 1f)) * s
            val x = c * (1f - abs((h / 60f) % 2f - 1f))
            val m = l - c / 2f
            val (r1, g1, b1) = when {
                h < 60f -> Triple(c, x, 0f)
                h < 120f -> Triple(x, c, 0f)
                h < 180f -> Triple(0f, c, x)
                h < 240f -> Triple(0f, x, c)
                h < 300f -> Triple(x, 0f, c)
                else -> Triple(c, 0f, x)
            }
            val r = ((r1 + m) * 255f).toInt().coerceIn(0, 255)
            val g = ((g1 + m) * 255f).toInt().coerceIn(0, 255)
            val b = ((b1 + m) * 255f).toInt().coerceIn(0, 255)
            return String.format(Locale.US, "#%02X%02X%02X", r, g, b)
        }
    }
}
