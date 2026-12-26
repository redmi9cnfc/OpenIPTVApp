package com.kraftplay.openiptv.viewmodel

/**
 * Grouped immutable UI state snapshots derived from [MainViewModel] preference flows.
 */
data class AppearanceUiState(
    val themeMode: String = "Dark",
    val accentColor: String = "Blue",
    val uiStyle: String = "Material3",
    val fontSize: Float = 14f,
    val listSize: String = "Standard",
    val showClock: Boolean = true,
    val clockPosition: String = "Top right",
    val topBarPosition: String = "Top",
    val panelColor: String = "Auto",
    val expressiveGlow: Boolean = true,
    val motionBlur: Boolean = false,
    val waveAmplitude: Float = 0.08f,
    val waveSpeed: Float = 1.0f,
    val cardCornerRadius: Int = 22,
    val springScale: Float = 1.08f,
    val ambientCanvas: Boolean = true,
    val epgProgressStyle: String = "Wavy",
    val playerGlassTint: String = "Dark Glass",
    val cardBadgeStyle: String = "Floating Pill"
)

data class PlayerPrefsUiState(
    val autoStartLast: Boolean = false,
    val autoFallbackStreams: Boolean = false,
    val forceLandscape: Boolean = false,
    val backgroundPlayback: Boolean = false,
    val carFullscreenMode: Boolean = true,
    val autoHideTimeout: Int = 3,
    val bufferingLevel: String = "Standard",
    val backBehavior: String = "Back to list",
    val sleepTimerMinutes: Int = 0,
    val reloadStreamOnToggle: Boolean = false,
    val fullScreenByDefault: Boolean = true,
    val aspectRatioMode: String = "16:9",
    val catchupMode: String = "Auto",
    val hardwareDecoder: String = "Auto"
)

data class ChannelBadgesUiState(
    val showSource: Boolean = false,
    val showResolution: Boolean = false,
    val showFps: Boolean = false,
    val showCodecs: Boolean = false,
    val showBitrate: Boolean = false,
    val resolutionFormat: String = "Dimensions",
    val badgeShape: String = "Cookie",
    val badgeColor: String = "Purple"
)
