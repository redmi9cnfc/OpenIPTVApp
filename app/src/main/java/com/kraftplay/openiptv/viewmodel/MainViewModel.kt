package com.kraftplay.openiptv.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kraftplay.openiptv.OpenIptvApplication
import com.kraftplay.openiptv.data.PlaylistRepository
import com.kraftplay.openiptv.domain.usecase.BackupTransferUseCase
import com.kraftplay.openiptv.domain.usecase.EpgIndexUseCase
import com.kraftplay.openiptv.model.CustomThemeConfig
import com.kraftplay.openiptv.model.EpgProgram
import com.kraftplay.openiptv.model.EpgSource
import com.kraftplay.openiptv.model.IptvChannel
import com.kraftplay.openiptv.model.Playlist
import com.kraftplay.openiptv.model.buildXtreamM3uUrl
import com.kraftplay.openiptv.ui.tr
import com.kraftplay.openiptv.util.AppLocaleHelper
import com.kraftplay.openiptv.util.AppLogger
import com.kraftplay.openiptv.util.EpgMatcher
import com.kraftplay.openiptv.util.PinHashUtil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlin.coroutines.coroutineContext
import java.util.Calendar
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val container = OpenIptvApplication.container(application)
    private val settingsRepo = container.settingsRepository
    private val epgRepo = container.epgRepository
    private val playlistRepo = container.playlistRepository
    private val channelRepo = container.channelRepository
    private val filterChannelsUseCase = container.filterChannelsUseCase
    private val epgIndexUseCase = EpgIndexUseCase()
    private val backupTransferUseCase = BackupTransferUseCase(application, settingsRepo)

    private val _playlists = MutableStateFlow<List<Playlist>>(emptyList())
    val playlists: StateFlow<List<Playlist>> = _playlists

    private val _rawChannels = MutableStateFlow<List<IptvChannel>>(emptyList())

    private val _playlistError = MutableStateFlow<String?>(null)
    val playlistError: StateFlow<String?> = _playlistError

    private val _favorites = MutableStateFlow<Set<String>>(emptySet())
    private val _pinnedUrls = MutableStateFlow<Set<String>>(emptySet())
    private val _lockedChannels = MutableStateFlow<Map<String, String>>(emptyMap())
    private val _epgChannelIcons = MutableStateFlow<Map<String, String>>(emptyMap())

    val allChannels: StateFlow<List<IptvChannel>> =
        combine(_rawChannels, _favorites, _pinnedUrls, _lockedChannels, _epgChannelIcons) { channels, favs, pinned, locked, epgIcons ->
            val cleanIcons = if (epgIcons.isEmpty()) emptyMap() else buildMap<String, String> {
                epgIcons.forEach { (k, v) ->
                    val cleaned = com.kraftplay.openiptv.util.EpgMatcher.cleanName(k)
                    if (cleaned.isNotEmpty() && !containsKey(cleaned)) put(cleaned, v)
                }
            }
            channels.map { channel ->
                val resolvedLogo = if (!channel.logoUrl.isNullOrBlank()) {
                    channel.logoUrl
                } else {
                    resolveEpgIcon(channel, epgIcons, cleanIcons)
                }
                channel.copy(
                    logoUrl = resolvedLogo,
                    isFavorite = favs.contains(channel.url),
                    isPinned = pinned.contains(channel.url),
                    isLocked = locked.containsKey(channel.url)
                )
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _selectedCategory = MutableStateFlow("All")
    val selectedCategory: StateFlow<String> = _selectedCategory

    val categoryDisplayMode = MutableStateFlow(settingsRepo.getString("category_display_mode", "Folders"))
    val selectedFolder = MutableStateFlow<String?>(null)
    val customThemeJson = MutableStateFlow(settingsRepo.getString("custom_theme_json", ""))

    private val themeJsonParser = Json { ignoreUnknownKeys = true; isLenient = true }

    val parsedCustomTheme: StateFlow<CustomThemeConfig> = customThemeJson.map { json ->
        if (json.isBlank()) CustomThemeConfig.DEFAULT
        else runCatching { themeJsonParser.decodeFromString<CustomThemeConfig>(json) }.getOrDefault(CustomThemeConfig.DEFAULT)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, CustomThemeConfig.DEFAULT)

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery

    private val _hiddenCategories = MutableStateFlow<Set<String>>(emptySet())
    val hiddenCategories: StateFlow<Set<String>> = _hiddenCategories
    private val _hiddenChannels = MutableStateFlow<Set<String>>(emptySet())
    val hiddenChannels: StateFlow<Set<String>> = _hiddenChannels
    val channelManagementList: StateFlow<List<IptvChannel>> = _rawChannels

    private val _epgSources = MutableStateFlow<List<EpgSource>>(emptyList())
    val epgSources: StateFlow<List<EpgSource>> = _epgSources

    @Volatile
    private var epgIndex = EpgIndexUseCase.EpgIndex()
    private var epgRefreshJob: Job? = null
    private val epgOperationMutex = Mutex()
    private val xmlTvChannelNamesMap = ConcurrentHashMap<String, List<String>>()
    private val xmlTvChannelIconsMap = ConcurrentHashMap<String, String>()

    private val _epgPrograms = MutableStateFlow<List<EpgProgram>>(emptyList())
    val epgPrograms: StateFlow<List<EpgProgram>> = _epgPrograms

    private val _currentPrograms = MutableStateFlow<Map<String, EpgProgram>>(emptyMap())
    val currentPrograms: StateFlow<Map<String, EpgProgram>> = _currentPrograms

    private val _nextPrograms = MutableStateFlow<Map<String, EpgProgram>>(emptyMap())
    val nextPrograms: StateFlow<Map<String, EpgProgram>> = _nextPrograms

    private val _isEpgLoading = MutableStateFlow(false)
    val isEpgLoading: StateFlow<Boolean> = _isEpgLoading

    private val _epgStatus = MutableStateFlow("")
    val epgStatus: StateFlow<String> = _epgStatus

    private val _channelViewingTimes = MutableStateFlow<Map<String, Long>>(emptyMap())
    val channelViewingTimes: StateFlow<Map<String, Long>> = _channelViewingTimes

    private val _recentChannels = MutableStateFlow<List<IptvChannel>>(emptyList())
    val recentChannels: StateFlow<List<IptvChannel>> = _recentChannels

    val parentalPin = MutableStateFlow(settingsRepo.getString("parental_pin", ""))
    val isParentalUnlocked = MutableStateFlow(false)
    val needsCountrySelection = MutableStateFlow(!settingsRepo.getBoolean("onboarding_country_selected", false))

    data class CountryOption(
        val code: String,
        val flag: String,
        val nameRu: String,
        val nameEn: String,
        val playlistUrl: String
    )

    val availableCountries: List<CountryOption> = listOf(
        CountryOption("ru", "🇷🇺", "Россия", "Russia", "https://ngrch.github.io/iptv/ru.m3u"),
        CountryOption("ua", "🇺🇦", "Украина", "Ukraine", "https://iptv-org.github.io/iptv/countries/ua.m3u"),
        CountryOption("by", "🇧🇾", "Беларусь", "Belarus", "https://iptv-org.github.io/iptv/countries/by.m3u"),
        CountryOption("kz", "🇰🇿", "Казахстан", "Kazakhstan", "https://iptv-org.github.io/iptv/countries/kz.m3u"),
        CountryOption("us", "🇺🇸", "США", "USA", "https://iptv-org.github.io/iptv/countries/us.m3u"),
        CountryOption("gb", "🇬🇧", "Великобритания", "United Kingdom", "https://iptv-org.github.io/iptv/countries/gb.m3u"),
        CountryOption("de", "🇩🇪", "Германия", "Germany", "https://iptv-org.github.io/iptv/countries/de.m3u"),
        CountryOption("fr", "🇫🇷", "Франция", "France", "https://iptv-org.github.io/iptv/countries/fr.m3u"),
        CountryOption("tr", "🇹🇷", "Турция", "Turkey", "https://iptv-org.github.io/iptv/countries/tr.m3u"),
        CountryOption("es", "🇪🇸", "Испания", "Spain", "https://iptv-org.github.io/iptv/countries/es.m3u"),
        CountryOption("it", "🇮🇹", "Италия", "Italy", "https://iptv-org.github.io/iptv/countries/it.m3u"),
        CountryOption("pl", "🇵🇱", "Польша", "Poland", "https://iptv-org.github.io/iptv/countries/pl.m3u"),
        CountryOption("intl", "🌍", "Международный", "International", "https://iptv-org.github.io/iptv/index.m3u")
    )

    fun selectOnboardingCountry(country: CountryOption) {
        settingsRepo.putBoolean("onboarding_country_selected", true)
        settingsRepo.putString("selected_country_code", country.code)
        needsCountrySelection.value = false

        if (country.code == "ru") {
            val kit = _playlists.value.find { it.id == "kittv-default" || it.url == country.playlistUrl }
            if (kit != null) {
                selectPlaylist(kit.id)
                return
            }
        }

        val existing = _playlists.value.find { it.url == country.playlistUrl || it.id == "country-${country.code}" }
        val updatedList = if (existing != null) {
            _playlists.value.map { it.copy(isSelected = it.id == existing.id) }
        } else {
            val newPlaylist = Playlist(
                id = "country-${country.code}",
                name = "${country.flag} ${country.nameRu}",
                url = country.playlistUrl,
                isSelected = true,
                autoUpdateInterval = "On launch"
            )
            _playlists.value.map { it.copy(isSelected = false) } + newPlaylist
        }
        _playlists.value = updatedList
        playlistRepo.savePlaylists(updatedList)
        loadPlaylist(country.playlistUrl)
    }

    fun dismissOnboardingCountry() {
        settingsRepo.putBoolean("onboarding_country_selected", true)
        needsCountrySelection.value = false
    }

    val fontSize = MutableStateFlow(settingsRepo.getFloat("font_size", 14f))
    val showClock = MutableStateFlow(settingsRepo.getBoolean("show_clock", true))
    val clockTransparentBg = MutableStateFlow(settingsRepo.getBoolean("clock_transparent_bg", false))
    val clockShowSeconds = MutableStateFlow(settingsRepo.getBoolean("clock_show_seconds", false))
    val internetBgEnabled = MutableStateFlow(settingsRepo.getBoolean("internet_bg_enabled", false))
    val internetBgIntervalSec = MutableStateFlow(settingsRepo.getInt("internet_bg_interval_sec", 30))
    val internetBgDimEnabled = MutableStateFlow(settingsRepo.getBoolean("internet_bg_dim_enabled", true))
    val internetBgDimPercent = MutableStateFlow(settingsRepo.getInt("internet_bg_dim_percent", 35))
    val clockPosition = MutableStateFlow(settingsRepo.getString("clock_position", "Top right"))
    val topBarPosition = MutableStateFlow(settingsRepo.getString("top_bar_position", "Top"))
    val language = MutableStateFlow(
        settingsRepo.getString("language", if (Locale.getDefault().language == "ru") "ru" else "en")
    )
    val hidePlaylistUrl = MutableStateFlow(settingsRepo.getBoolean("hide_playlist_url", true))
    val lastSettingsPage = MutableStateFlow(settingsRepo.getString("last_settings_page", ""))
    val listSize = MutableStateFlow(settingsRepo.getString("list_size", "Standard"))
    val themeMode = MutableStateFlow(settingsRepo.getString("theme_mode", "Dark"))
    val accentColor = MutableStateFlow(settingsRepo.getString("accent_color", "Blue"))
    val groupSortOrder = MutableStateFlow(settingsRepo.getString("group_sort_order", "Provider"))
    val uiStyle = MutableStateFlow(settingsRepo.getString("ui_style", "Material3"))
    val liquidGlassType = MutableStateFlow(settingsRepo.getString("liquid_glass_type", "Soft"))
    val liquidGlassEdgeMode = MutableStateFlow(settingsRepo.getString("liquid_glass_edge_mode", "Shine"))

    val showSource = MutableStateFlow(settingsRepo.getBoolean("show_source", false))
    val showResolution = MutableStateFlow(settingsRepo.getBoolean("show_resolution", false))
    val showFps = MutableStateFlow(settingsRepo.getBoolean("show_fps", false))
    val showCodecs = MutableStateFlow(settingsRepo.getBoolean("show_codecs", false))
    val showBitrate = MutableStateFlow(settingsRepo.getBoolean("show_bitrate", false))
    val resolutionFormat = MutableStateFlow(settingsRepo.getString("resolution_format", "Dimensions"))
    val badgeShape = MutableStateFlow(settingsRepo.getString("badge_shape", "Cookie"))
    val badgeColor = MutableStateFlow(settingsRepo.getString("badge_color", "Purple"))
    val panelColor = MutableStateFlow(settingsRepo.getString("panel_color", "Auto"))

    val expressiveGlow = MutableStateFlow(settingsRepo.getBoolean("expressive_glow", true))
    val motionBlur = MutableStateFlow(settingsRepo.getBoolean("motion_blur", false))
    val waveAmplitude = MutableStateFlow(settingsRepo.getFloat("wave_amplitude", 0.08f))
    val waveSpeed = MutableStateFlow(settingsRepo.getFloat("wave_speed", 1.0f))
    val cardCornerRadius = MutableStateFlow(settingsRepo.getInt("card_corner_radius", 22))
    val springScale = MutableStateFlow(settingsRepo.getFloat("spring_scale", 1.08f))
    val ambientCanvas = MutableStateFlow(settingsRepo.getBoolean("ambient_canvas", true))
    val epgProgressStyle = MutableStateFlow(settingsRepo.getString("epg_progress_style", "Wavy"))
    val playerGlassTint = MutableStateFlow(settingsRepo.getString("player_glass_tint", "Dark Glass"))
    val cardBadgeStyle = MutableStateFlow(settingsRepo.getString("card_badge_style", "Floating Pill"))

    val autoStartLast = MutableStateFlow(settingsRepo.getBoolean("auto_start_last", false))
    val autoFallbackStreams = MutableStateFlow(settingsRepo.getBoolean("auto_fallback_streams", false))
    val lastChannelUrl = MutableStateFlow(settingsRepo.getString("last_channel_url", ""))
    val forceLandscape = MutableStateFlow(settingsRepo.getBoolean("force_landscape", false))
    val backgroundPlayback = MutableStateFlow(settingsRepo.getBoolean("background_playback", false))
    val carFullscreenMode = MutableStateFlow(settingsRepo.getBoolean("car_fullscreen_mode", true))
    val aaUseRoot = MutableStateFlow(settingsRepo.getBoolean("aa_use_root", false))
    val autoHideTimeout = MutableStateFlow(settingsRepo.getInt("auto_hide_timeout", 3))
    val bufferingLevel = MutableStateFlow(settingsRepo.getString("buffering_level", "Standard"))
    val backBehavior = MutableStateFlow(settingsRepo.getString("back_behavior", "Back to list"))
    val sleepTimer = MutableStateFlow(0)
    val reloadStreamOnToggle = MutableStateFlow(settingsRepo.getBoolean("reload_stream_toggle", false))
    val fullScreenByDefault = MutableStateFlow(settingsRepo.getBoolean("full_screen_default", true))
    val aspectRatioMode = MutableStateFlow(settingsRepo.getString("aspect_ratio_mode", "16:9"))
    val catchupMode = MutableStateFlow(settingsRepo.getString("catchup_mode", "Auto"))
    val hardwareDecoder = MutableStateFlow(settingsRepo.getString("hardware_decoder", "Auto"))
    val showChannelNumbers = MutableStateFlow(settingsRepo.getBoolean("show_channel_numbers", true))
    val volumeGestureEnabled = MutableStateFlow(settingsRepo.getBoolean("volume_gesture_enabled", true))
    val epgUpdateInterval = MutableStateFlow(settingsRepo.getString("epg_update_interval", "On launch"))
    val epgTimeOffsetHours = MutableStateFlow(settingsRepo.getInt("epg_time_offset_hours", 0))
    val useDefaultUserAgent = MutableStateFlow(settingsRepo.getBoolean("use_default_user_agent", true))
    val customUserAgent = MutableStateFlow(settingsRepo.getString("custom_user_agent", ""))
    val enableChannelPreview = MutableStateFlow(settingsRepo.getBoolean("enable_channel_preview", false))
    val enablePreviewAudio = MutableStateFlow(settingsRepo.getBoolean("enable_preview_audio", false))
    val audioMiniPlayerEnabled = MutableStateFlow(settingsRepo.getBoolean("audio_mini_player_enabled", false))
    val showPlayerTracksButton = MutableStateFlow(settingsRepo.getBoolean("show_player_tracks_button", true))
    val showPlayerSpeedButton = MutableStateFlow(settingsRepo.getBoolean("show_player_speed_button", true))
    val showPlayerPipButton = MutableStateFlow(settingsRepo.getBoolean("show_player_pip_button", true))
    val showPlayerAspectButton = MutableStateFlow(settingsRepo.getBoolean("show_player_aspect_button", true))
    val showPlayerPinButton = MutableStateFlow(settingsRepo.getBoolean("show_player_pin_button", true))
    val showPlayerFavoriteButton = MutableStateFlow(settingsRepo.getBoolean("show_player_favorite_button", true))
    val showPlayerPrevNextButtons = MutableStateFlow(settingsRepo.getBoolean("show_player_prev_next_buttons", true))
    val showPlayerArchiveButton = MutableStateFlow(settingsRepo.getBoolean("show_player_archive_button", true))
    val showPlayerBackButton = MutableStateFlow(settingsRepo.getBoolean("show_player_back_button", true))
    val showPlayerRecentChannels = MutableStateFlow(settingsRepo.getBoolean("show_player_recent_channels", true))

    val playbackSpeed = MutableStateFlow(1.0f)
    val audioVolumeBoost = MutableStateFlow(1.0f)

    val msxStartUrl = MutableStateFlow(
        settingsRepo.getStringOrNull("msx_start_url")?.takeIf { it.isNotBlank() } ?: "http://msx.benzac.de"
    )
    val iconRotationEnabled = MutableStateFlow(settingsRepo.getBoolean("icon_rotation_enabled", false))
    val dynamicCategoryIcons = MutableStateFlow(settingsRepo.getBoolean("dynamic_category_icons", true))
    val showFolderHeaderAndBack = MutableStateFlow(settingsRepo.getBoolean("show_folder_header_and_back", true))

    val appearanceState: StateFlow<AppearanceUiState> = combine(
        combine(themeMode, accentColor, uiStyle, fontSize, listSize) { t, a, u, f, l ->
            AppearanceUiState(themeMode = t, accentColor = a, uiStyle = u, fontSize = f, listSize = l)
        },
        combine(showClock, clockPosition, topBarPosition, panelColor, expressiveGlow) { sc, cp, tbp, pc, eg ->
            listOf(sc, cp, tbp, pc, eg)
        },
        combine(motionBlur, waveAmplitude, waveSpeed, cardCornerRadius, springScale) { mb, wa, ws, ccr, ss ->
            listOf(mb, wa, ws, ccr, ss)
        },
        combine(ambientCanvas, epgProgressStyle, playerGlassTint, cardBadgeStyle) { ac, eps, pgt, cbs ->
            listOf(ac, eps, pgt, cbs)
        }
    ) { base, g2, g3, g4 ->
        base.copy(
            showClock = g2[0] as Boolean,
            clockPosition = g2[1] as String,
            topBarPosition = g2[2] as String,
            panelColor = g2[3] as String,
            expressiveGlow = g2[4] as Boolean,
            motionBlur = g3[0] as Boolean,
            waveAmplitude = g3[1] as Float,
            waveSpeed = g3[2] as Float,
            cardCornerRadius = g3[3] as Int,
            springScale = g3[4] as Float,
            ambientCanvas = g4[0] as Boolean,
            epgProgressStyle = g4[1] as String,
            playerGlassTint = g4[2] as String,
            cardBadgeStyle = g4[3] as String
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppearanceUiState())

    val playerPrefsState: StateFlow<PlayerPrefsUiState> = combine(
        combine(autoStartLast, autoFallbackStreams, forceLandscape, backgroundPlayback, carFullscreenMode) { asl, afs, fl, bp, cfm ->
            PlayerPrefsUiState(
                autoStartLast = asl,
                autoFallbackStreams = afs,
                forceLandscape = fl,
                backgroundPlayback = bp,
                carFullscreenMode = cfm
            )
        },
        combine(autoHideTimeout, bufferingLevel, backBehavior, sleepTimer, reloadStreamOnToggle) { aht, bl, bb, st, rst ->
            listOf(aht, bl, bb, st, rst)
        },
        combine(fullScreenByDefault, aspectRatioMode, catchupMode, hardwareDecoder) { fs, ar, cm, hd ->
            listOf(fs, ar, cm, hd)
        }
    ) { base, g2, g3 ->
        base.copy(
            autoHideTimeout = g2[0] as Int,
            bufferingLevel = g2[1] as String,
            backBehavior = g2[2] as String,
            sleepTimerMinutes = g2[3] as Int,
            reloadStreamOnToggle = g2[4] as Boolean,
            fullScreenByDefault = g3[0] as Boolean,
            aspectRatioMode = g3[1] as String,
            catchupMode = g3[2] as String,
            hardwareDecoder = g3[3] as String
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlayerPrefsUiState())

    val badgesState: StateFlow<ChannelBadgesUiState> = combine(
        combine(showSource, showResolution, showFps, showCodecs, showBitrate) { ss, sr, sf, sc, sb ->
            ChannelBadgesUiState(showSource = ss, showResolution = sr, showFps = sf, showCodecs = sc, showBitrate = sb)
        },
        combine(resolutionFormat, badgeShape, badgeColor) { rf, bs, bc ->
            Triple(rf, bs, bc)
        }
    ) { base, g2 ->
        base.copy(resolutionFormat = g2.first, badgeShape = g2.second, badgeColor = g2.third)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ChannelBadgesUiState())
    val wheelNextAction = MutableStateFlow(settingsRepo.getString("wheel_next_action", "NextChannel"))
    val wheelPrevAction = MutableStateFlow(settingsRepo.getString("wheel_prev_action", "PrevChannel"))
    val wheelChannelUpAction = MutableStateFlow(settingsRepo.getString("wheel_channel_up_action", "NextChannel"))
    val wheelChannelDownAction = MutableStateFlow(settingsRepo.getString("wheel_channel_down_action", "PrevChannel"))
    val wheelPlayPauseAction = MutableStateFlow(settingsRepo.getString("wheel_play_pause_action", "PlayPause"))
    val carAutostartEnabled = MutableStateFlow(settingsRepo.getBoolean("car_autostart_enabled", false))

    val lockedFolders = MutableStateFlow<Map<String, String>>(emptyMap())
    val customCategoryOrder = MutableStateFlow<List<String>>(emptyList())
    val customChannelOrder = MutableStateFlow<List<String>>(emptyList())

    val categories: StateFlow<List<String>> =
        combine(_rawChannels, groupSortOrder, _hiddenCategories, customCategoryOrder) { channels, sortOrder, _, customOrder ->
            val cats = channels.mapNotNull { it.category }
                .filter { it.isNotEmpty() && !it.equals("MSX", true) && !it.equals("Prisma", true) }
                .distinct()
            val orderMap = customOrder.withIndex().associate { it.value to it.index }
            val sortedCats = if (sortOrder == "Alphabetical") cats.sorted() else cats.sortedBy { orderMap[it] ?: Int.MAX_VALUE }
            listOf("All", "Favorites", "Recent", "MSX") + sortedCats
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), listOf("All", "Favorites", "Recent", "MSX"))

    val categoryChannelCounts: StateFlow<Map<String, Int>> =
        combine(_rawChannels, _favorites, _recentChannels) { channels, favs, recents ->
            val counts = mutableMapOf<String, Int>()
            counts["All"] = channels.size
            counts["Favorites"] = channels.count { favs.contains(it.url) }
            counts["Recent"] = recents.size
            counts["MSX"] = 1
            channels.forEach { channel ->
                val cat = channel.category
                if (!cat.isNullOrEmpty()) {
                    counts[cat] = (counts[cat] ?: 0) + 1
                }
            }
            counts
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    @OptIn(FlowPreview::class)
    private val debouncedSearchQuery: Flow<String> = _searchQuery.debounce(200L).onStart { emit(_searchQuery.value) }

    val filteredChannels: StateFlow<List<IptvChannel>> = combine(
        allChannels, _selectedCategory, debouncedSearchQuery, _recentChannels,
        selectedFolder, categoryDisplayMode, _hiddenChannels, customChannelOrder
    ) { array ->
        @Suppress("UNCHECKED_CAST")
        val channels = array[0] as List<IptvChannel>
        val category = array[1] as String
        val query = array[2] as String
        @Suppress("UNCHECKED_CAST")
        val recents = array[3] as List<IptvChannel>
        val folder = array[4] as? String
        val mode = array[5] as String
        @Suppress("UNCHECKED_CAST")
        val hidden = array[6] as Set<String>
        @Suppress("UNCHECKED_CAST")
        val channelOrder = array[7] as List<String>

        val activeCategory = if (mode == "Folders" && folder != null) folder else category
        filterChannelsUseCase(
            allChannels = channels,
            activeCategory = activeCategory,
            searchQuery = query,
            recentChannels = recents,
            hiddenChannels = hidden,
            customChannelOrder = channelOrder
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    val epgDbSize = MutableStateFlow(0.0)

    init {
        applySeasonalThemeIfNeeded()
        bootstrapAsync()

        viewModelScope.launch {
            _rawChannels.collect { channels ->
                if (channels.isNotEmpty()) {
                    updateCurrentPrograms()
                }
            }
        }

        viewModelScope.launch {
            while (true) {
                delay(60_000)
                updateCurrentPrograms()
                checkAutoUpdates()
                if (sleepTimer.value > 0) sleepTimer.value -= 1
            }
        }
    }

    private fun applySeasonalThemeIfNeeded() {
        val today = Calendar.getInstance()
        val seasonalTheme = when {
            today.get(Calendar.MONTH) == Calendar.OCTOBER && today.get(Calendar.DAY_OF_MONTH) == 31 -> "Halloween"
            today.get(Calendar.MONTH) == Calendar.DECEMBER && today.get(Calendar.DAY_OF_MONTH) == 31 -> "Winter"
            else -> null
        }
        if (seasonalTheme != null) {
            themeMode.value = seasonalTheme
            settingsRepo.putString("theme_mode", seasonalTheme)
        }
    }

    /** Loads all persisted lists, caches, and EPG off the main thread during startup. */
    private fun bootstrapAsync() {
        viewModelScope.launch(Dispatchers.IO) {
            val loadedPlaylists = playlistRepo.loadInitialPlaylists()
            val loadedEpgSources = playlistRepo.loadInitialEpgSources()
            val favs = channelRepo.loadFavorites()
            val pinned = channelRepo.loadPinned()
            val locked = channelRepo.loadLockedChannels()
            val lockedFold = channelRepo.loadLockedFolders()
            val hiddenCh = channelRepo.loadHiddenChannels()
            val hiddenCat = channelRepo.loadHiddenCategories()
            val recents = channelRepo.loadRecentChannels()
            val times = channelRepo.loadChannelViewingTimes()
            val catOrder = channelRepo.loadCustomCategoryOrder()
            val chOrder = channelRepo.loadCustomChannelOrder()

            _playlists.value = loadedPlaylists
            _epgSources.value = loadedEpgSources
            _favorites.value = favs
            _pinnedUrls.value = pinned
            _lockedChannels.value = locked
            lockedFolders.value = lockedFold
            _hiddenChannels.value = hiddenCh
            _hiddenCategories.value = hiddenCat
            _recentChannels.value = recents
            _channelViewingTimes.value = times
            customCategoryOrder.value = catOrder
            customChannelOrder.value = chOrder

            val selectedPlaylist = loadedPlaylists.find { it.isSelected }
            if (selectedPlaylist != null) {
                val cached = channelRepo.loadCachedChannels()
                if (cached.isNotEmpty()) {
                    _rawChannels.value = cached
                }
                if (shouldUpdatePlaylist(selectedPlaylist, isAppLaunch = true) || cached.isEmpty()) {
                    loadPlaylist(selectedPlaylist.url)
                }
            } else {
                _rawChannels.value = emptyList()
                channelRepo.clearChannelCache()
            }

            loadEpgFromDatabase()
            refreshAllEpg(force = false, isAppLaunch = true)
            updateEpgDbSize()
        }
    }

    fun updateEpgDbSize() {
        viewModelScope.launch(Dispatchers.IO) {
            val mb = epgRepo.getDatabaseSizeMb()
            withContext(Dispatchers.Main) {
                epgDbSize.value = mb
            }
        }
    }

    private fun shouldUpdatePlaylist(playlist: Playlist, isAppLaunch: Boolean = false): Boolean =
        PlaylistRepository.shouldUpdate(playlist.enabled, playlist.lastUpdatedTime, playlist.autoUpdateInterval, isAppLaunch)

    private fun shouldUpdateEpgSource(source: EpgSource, isAppLaunch: Boolean = false): Boolean =
        PlaylistRepository.shouldUpdate(source.enabled, source.lastUpdatedTime, source.autoUpdateInterval, isAppLaunch)

    fun importPlaylistFile(uri: Uri, fileName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            _isLoading.value = true
            _playlistError.value = null
            try {
                val imported = playlistRepo.importLocalPlaylistFile(uri, fileName)
                val parsed = imported.parseResult.channels
                mergeDiscoveredEpgUrls(imported.parseResult.epgUrls)

                channelRepo.saveCachedChannels(parsed)
                withContext(Dispatchers.Main) {
                    _playlistError.value = null
                    _rawChannels.value = parsed
                    _selectedCategory.value = "All"
                    selectedFolder.value = null
                    _searchQuery.value = ""
                    val newPlaylist = Playlist(
                        UUID.randomUUID().toString(),
                        fileName.ifBlank { "playlist.m3u" },
                        imported.localFile.absolutePath,
                        isSelected = true,
                        channelCount = parsed.size
                    )
                    _playlists.value = _playlists.value.map { it.copy(isSelected = false) } + newPlaylist
                    playlistRepo.savePlaylists(_playlists.value)
                }
                updateCurrentPrograms()
            } catch (e: Exception) {
                AppLogger.e("MainViewModel", "Failed to import playlist file: $fileName", e)
                withContext(Dispatchers.Main) {
                    _playlistError.value = "File read error: ${e.localizedMessage ?: "unknown error"}"
                }
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun updateCustomTheme(jsonString: String): Boolean {
        return try {
            if (jsonString.isBlank()) {
                resetCustomTheme()
                true
            } else {
                val parsed = themeJsonParser.decodeFromString<CustomThemeConfig>(jsonString)
                customThemeJson.value = jsonString
                settingsRepo.putString("custom_theme_json", jsonString)
                applyExtendedThemeSettings(parsed)
                true
            }
        } catch (e: Exception) {
            AppLogger.w("MainViewModel", "Invalid custom theme JSON", e)
            false
        }
    }

    fun resetCustomTheme() {
        customThemeJson.value = ""
        settingsRepo.remove("custom_theme_json")
    }

    private fun applyExtendedThemeSettings(cfg: CustomThemeConfig) {
        if (!cfg.enabled) return
        val resolvedStyle = cfg.uiStyle ?: if (cfg.glassEffect) "LiquidGlass" else null
        resolvedStyle?.let { updateSetting("ui_style", it) }
        cfg.fontSize?.let { updateSetting("font_size", it) }
        cfg.listSize?.let { updateSetting("list_size", it) }
        cfg.epgProgressStyle?.let { updateSetting("epg_progress_style", it) }
        cfg.badgeShape?.let { updateSetting("badge_shape", it) }
        cfg.badgeColor?.let { updateSetting("badge_color", it) }
        cfg.cardBadgeStyle?.let { updateSetting("card_badge_style", it) }
        cfg.playerGlassTint?.let { updateSetting("player_glass_tint", it) }
        cfg.expressiveGlow?.let { updateSetting("expressive_glow", it) }
        cfg.motionBlur?.let { updateSetting("motion_blur", it) }
        cfg.ambientCanvas?.let { updateSetting("ambient_canvas", it) }
        cfg.iconRotationEnabled?.let { updateSetting("icon_rotation_enabled", it) }
        cfg.dynamicCategoryIcons?.let { updateSetting("dynamic_category_icons", it) }
        cfg.showClock?.let { updateSetting("show_clock", it) }
        cfg.topBarPosition?.let { updateSetting("top_bar_position", it) }
        cfg.springScale?.let { updateSetting("spring_scale", it) }
        cfg.waveAmplitude?.let { updateSetting("wave_amplitude", it) }
        cfg.waveSpeed?.let { updateSetting("wave_speed", it) }
        updateSetting("card_corner_radius", cfg.cardCornerRadiusDp)
    }

    fun selectFolder(folderName: String?) {
        selectedFolder.value = folderName
    }

    fun setCategoryDisplayMode(mode: String) {
        categoryDisplayMode.value = mode
        selectedFolder.value = null
        settingsRepo.putString("category_display_mode", mode)
    }

    private fun saveXmlTvChannelNamesToPrefs() {
        settingsRepo.putObject("xmltv_channel_names_json", xmlTvChannelNamesMap.toMap())
    }

    private fun loadXmlTvChannelNamesFromPrefs() {
        val map: Map<String, List<String>> = settingsRepo.getObject("xmltv_channel_names_json", emptyMap())
        if (map.isNotEmpty()) xmlTvChannelNamesMap.putAll(map)
        val icons: Map<String, String> = settingsRepo.getObject("xmltv_channel_icons_json", emptyMap())
        if (icons.isNotEmpty()) {
            xmlTvChannelIconsMap.putAll(icons)
            _epgChannelIcons.value = xmlTvChannelIconsMap.toMap()
        }
    }

    private fun saveXmlTvChannelIconsToPrefs() {
        settingsRepo.putObject("xmltv_channel_icons_json", xmlTvChannelIconsMap.toMap())
    }

    private fun resolveEpgIcon(
        channel: IptvChannel,
        exactIcons: Map<String, String>,
        cleanIcons: Map<String, String>
    ): String? {
        if (exactIcons.isEmpty()) return null
        val candidates = listOfNotNull(
            channel.epgId?.trim()?.takeIf { it.isNotEmpty() },
            channel.tvgName?.trim()?.takeIf { it.isNotEmpty() },
            channel.name.trim().takeIf { it.isNotEmpty() }
        )
        for (raw in candidates) {
            val lower = raw.lowercase(Locale.ROOT)
            exactIcons[lower]?.let { return it }
            val clean = com.kraftplay.openiptv.util.EpgMatcher.cleanName(lower)
            if (clean.isNotEmpty()) {
                cleanIcons[clean]?.let { return it }
            }
        }
        return null
    }

    private suspend fun loadEpgFromDatabase() = withContext(Dispatchers.IO) {
        try {
            loadXmlTvChannelNamesFromPrefs()
            val cached = epgRepo.getCachedPrograms()
            if (cached.isNotEmpty()) {
                processLoadedEpg(cached)
            }
        } catch (e: Exception) {
            AppLogger.e("MainViewModel", "Failed to load EPG from database", e)
        }
    }

    private suspend fun processLoadedEpg(programs: List<EpgProgram>) = withContext(Dispatchers.Default) {
        val channels = _rawChannels.value
        val allowedKeys = if (channels.isNotEmpty()) {
            val keys = HashSet<String>(channels.size * 4)
            channels.forEach { ch ->
                ch.epgId?.lowercase(Locale.ROOT)?.trim()?.takeIf { it.isNotEmpty() }?.let { raw ->
                    keys.add(raw)
                    val c = EpgMatcher.cleanName(raw)
                    if (c.isNotEmpty()) {
                        keys.add(c)
                        val t = EpgMatcher.transliterate(c)
                        if (t.isNotEmpty()) keys.add(t)
                    }
                }
                ch.tvgName?.lowercase(Locale.ROOT)?.trim()?.takeIf { it.isNotEmpty() }?.let { raw ->
                    keys.add(raw)
                    val c = EpgMatcher.cleanName(raw)
                    if (c.isNotEmpty()) {
                        keys.add(c)
                        val t = EpgMatcher.transliterate(c)
                        if (t.isNotEmpty()) keys.add(t)
                    }
                }
                val rawName = ch.name.lowercase(Locale.ROOT).trim()
                if (rawName.isNotEmpty()) {
                    keys.add(rawName)
                    val c = EpgMatcher.cleanName(rawName)
                    if (c.isNotEmpty()) {
                        keys.add(c)
                        val t = EpgMatcher.transliterate(c)
                        if (t.isNotEmpty()) keys.add(t)
                    }
                }
            }
            keys
        } else {
            null
        }
        epgIndex = epgIndexUseCase.buildIndex(programs, xmlTvChannelNamesMap.toMap(), allowedKeys)
        withContext(Dispatchers.Main) {
            _epgPrograms.value = programs
        }
        updateCurrentPrograms()
    }

    private suspend fun updateCurrentPrograms() = withContext(Dispatchers.Default) {
        val matched = epgIndexUseCase.matchCurrentAndNext(_rawChannels.value, epgIndex)
        withContext(Dispatchers.Main) {
            _currentPrograms.value = matched.current
            _nextPrograms.value = matched.next
        }
    }

    fun togglePinChannel(url: String) {
        val currentPinned = _pinnedUrls.value.toMutableSet()
        if (!currentPinned.add(url)) currentPinned.remove(url)
        _pinnedUrls.value = currentPinned
        channelRepo.savePinned(currentPinned)
    }

    fun toggleHideChannel(url: String) {
        val updated = _hiddenChannels.value.toMutableSet()
        if (!updated.add(url)) updated.remove(url)
        _hiddenChannels.value = updated
        channelRepo.saveHiddenChannels(updated)
    }

    fun toggleHideCategory(category: String) {
        val currentHidden = _hiddenCategories.value.toMutableSet()
        if (!currentHidden.add(category)) currentHidden.remove(category)
        _hiddenCategories.value = currentHidden
        channelRepo.saveHiddenCategories(currentHidden)
    }

    fun setParentalPin(pin: String) {
        val stored = if (pin.isBlank()) "" else PinHashUtil.hash(pin)
        parentalPin.value = stored
        settingsRepo.putString("parental_pin", stored)
    }

    fun unlockParentalPin(pin: String): Boolean {
        val stored = parentalPin.value
        if (stored.isEmpty()) {
            isParentalUnlocked.value = true
            return true
        }
        if (PinHashUtil.verify(pin, stored)) {
            if (!PinHashUtil.isHashed(stored)) {
                val upgraded = PinHashUtil.hash(pin)
                parentalPin.value = upgraded
                settingsRepo.putString("parental_pin", upgraded)
            }
            isParentalUnlocked.value = true
            return true
        }
        return false
    }

    fun addToRecent(channel: IptvChannel) {
        val newList = (listOf(channel) + _recentChannels.value.filter { it.url != channel.url }).take(15)
        _recentChannels.value = newList
        channelRepo.saveRecentChannels(newList)
    }

    fun updateChannelViewingTime(url: String, seconds: Long) {
        val currentMap = _channelViewingTimes.value.toMutableMap()
        currentMap[url] = (currentMap[url] ?: 0L) + seconds
        _channelViewingTimes.value = currentMap
        channelRepo.saveChannelViewingTimes(currentMap)
    }

    fun loadPlaylist(url: String) {
        val source = url.trim().removePrefix("\uFEFF")
        if (source.isBlank()) {
            _playlistError.value = "Enter a playlist URL"
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            _isLoading.value = true
            _playlistError.value = null
            try {
                val parseResult = playlistRepo.fetchAndParsePlaylist(source)
                val parsed = parseResult.channels
                mergeDiscoveredEpgUrls(parseResult.epgUrls)

                channelRepo.saveCachedChannels(parsed)
                withContext(Dispatchers.Main) {
                    _playlistError.value = null
                    _rawChannels.value = parsed
                    _playlists.value = _playlists.value.map {
                        if (it.url.trim() == source) it.copy(channelCount = parsed.size, lastUpdatedTime = System.currentTimeMillis()) else it
                    }
                    playlistRepo.savePlaylists(_playlists.value)
                }
                updateCurrentPrograms()
            } catch (e: Exception) {
                AppLogger.e("MainViewModel", "Failed to load playlist: $source", e)
                withContext(Dispatchers.Main) {
                    _playlistError.value = e.message?.takeIf { it.isNotBlank() }
                        ?: "Could not load playlist. Check the URL and your internet connection."
                }
            } finally {
                _isLoading.value = false
            }
        }
    }

    private fun mergeDiscoveredEpgUrls(epgUrls: List<String>) {
        if (epgUrls.isEmpty()) return
        val deletedUrls = settingsRepo.getStringSet("deleted_epg_urls")
        val currentSources = _epgSources.value.toMutableList()
        var addedAny = false
        epgUrls.forEach { epgUrl ->
            val normalized = epgUrl.trim().lowercase(Locale.ROOT)
            if (normalized !in deletedUrls && currentSources.none { it.url.trim().equals(epgUrl.trim(), ignoreCase = true) }) {
                currentSources.add(EpgSource(UUID.randomUUID().toString(), tr("Плейлист EPG"), epgUrl, enabled = true))
                addedAny = true
            }
        }
        if (addedAny) {
            _epgSources.value = currentSources
            playlistRepo.saveEpgSources(currentSources)
            refreshAllEpg()
        }
    }

    fun toggleFavorite(url: String) {
        val newFavs = _favorites.value.toMutableSet()
        if (!newFavs.add(url)) newFavs.remove(url)
        _favorites.value = newFavs
        channelRepo.saveFavorites(newFavs)
    }

    fun lockChannel(url: String, password: String) {
        val newLocked = _lockedChannels.value.toMutableMap()
        newLocked[url] = password
        _lockedChannels.value = newLocked
        channelRepo.saveLockedChannels(newLocked)
    }

    fun unlockChannel(url: String, password: String): Boolean {
        val currentPwd = _lockedChannels.value[url]
        if (currentPwd == password) {
            val newLocked = _lockedChannels.value.toMutableMap()
            newLocked.remove(url)
            _lockedChannels.value = newLocked
            channelRepo.saveLockedChannels(newLocked)
            return true
        }
        return false
    }

    fun changeChannelPassword(url: String, oldPwd: String, newPwd: String): Boolean {
        if (_lockedChannels.value[url] == oldPwd) {
            lockChannel(url, newPwd)
            return true
        }
        return false
    }

    fun getChannelPassword(url: String): String? = _lockedChannels.value[url]

    fun refreshAllEpg(force: Boolean = false, isAppLaunch: Boolean = false) {
        if (_isEpgLoading.value && !force) return
        val enabledSources = _epgSources.value.filter { source ->
            if (force) source.enabled else shouldUpdateEpgSource(source, isAppLaunch)
        }
        if (enabledSources.isEmpty()) {
            _isEpgLoading.value = false
            return
        }

        val previousJob = if (force) epgRefreshJob else null
        if (force) {
            previousJob?.cancel()
        }
        _isEpgLoading.value = true
        _epgStatus.value = "LOADING"

        val newJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                if (force) {
                    runCatching { previousJob?.join() }
                }
                coroutineContext.ensureActive()
                epgOperationMutex.withLock {
                    coroutineContext.ensureActive()
                    val epgNow = System.currentTimeMillis()
                    val cutoffTime = epgNow - 24L * 60L * 60L * 1000L
                    val futureLimit = epgNow + 7L * 24L * 60L * 60L * 1000L

                    val allEnabledUrls = _epgSources.value.filter { it.enabled }.map { it.url }
                    epgRepo.deleteOrphanedSources(allEnabledUrls)
                    epgRepo.pruneAndCompact(cutoffTime, futureLimit)

                    // OTT Navigator-style: only parse & store EPG for channels actually present in playlists
                    val allowedChannelKeys = _rawChannels.value.flatMap { ch ->
                        buildList {
                            ch.epgId?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() }?.let(::add)
                            ch.tvgName?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() }?.let(::add)
                            ch.name.trim().lowercase(Locale.ROOT).takeIf { it.isNotEmpty() }?.let(::add)
                        }
                    }.toSet().takeIf { it.isNotEmpty() }

                    var anyFetched = false
                    for (source in enabledSources) {
                        coroutineContext.ensureActive()
                        var lastProgressMs = 0L
                        val success = epgRepo.fetchAndStoreEpg(
                            source = source,
                            cutoffTime = cutoffTime,
                            futureLimit = futureLimit,
                            allowedChannelKeys = allowedChannelKeys,
                            onHttpError = { code ->
                                withContext(Dispatchers.Main) {
                                    _epgStatus.value = "HTTP $code: ${source.name}"
                                }
                            },
                            onChannelNamesParsed = { namesMap ->
                                xmlTvChannelNamesMap.putAll(namesMap)
                                saveXmlTvChannelNamesToPrefs()
                            },
                            onChannelIconsParsed = { iconsMap ->
                                xmlTvChannelIconsMap.putAll(iconsMap)
                                saveXmlTvChannelIconsToPrefs()
                                _epgChannelIcons.value = xmlTvChannelIconsMap.toMap()
                            },
                            onBatchStored = { parsedCount ->
                                _epgStatus.value = "${source.name}: $parsedCount EPG"
                            },
                            onProgress = { current, total ->
                                val now = System.currentTimeMillis()
                                if (now - lastProgressMs >= 250 || (total > 0L && current >= total)) {
                                    lastProgressMs = now
                                    val currentMB = current / (1024.0 * 1024.0)
                                    _epgStatus.value = if (total > 0L) {
                                        val totalMB = total / (1024.0 * 1024.0)
                                        val percent = (current * 100 / total).toInt().coerceIn(0, 99)
                                        String.format(Locale.US, "%s: %.1f/%.1f MB (%d%%)", source.name, currentMB, totalMB, percent)
                                    } else {
                                        String.format(Locale.US, "%s: %.1f MB", source.name, currentMB)
                                    }
                                }
                            }
                        )
                        if (success) {
                            anyFetched = true
                        }
                    }

                    coroutineContext.ensureActive()
                    val now = System.currentTimeMillis()
                    val updatedSources = _epgSources.value.map { source ->
                        if (enabledSources.any { it.id == source.id }) source.copy(lastUpdatedTime = now) else source
                    }
                    _epgSources.value = updatedSources
                    playlistRepo.saveEpgSources(updatedSources)

                    // Immediately load and display fresh EPG on all channels BEFORE slow SQLite VACUUM
                    val validPrograms = epgRepo.getCachedPrograms(
                        windowPastMs = 6L * 3600L * 1000L,
                        windowFutureMs = 24L * 3600L * 1000L
                    )
                    processLoadedEpg(validPrograms)
                    updateEpgDbSize()

                    withContext(Dispatchers.Main) {
                        _epgStatus.value = if (validPrograms.isNotEmpty()) "LOADED:${validPrograms.size}:100%" else "EPG_UPDATED"
                    }

                    // Prune/compact legacy SQLite rows after UI is already updated (keep 14 days back & ahead for archive/guide)
                    runCatching {
                        epgRepo.pruneAndCompact(now - 14L * 24L * 60L * 60L * 1000L, now + 14L * 24L * 60L * 60L * 1000L, compact = anyFetched)
                        updateEpgDbSize()
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                AppLogger.e("MainViewModel", "Error refreshing EPG", t)
            } finally {
                val selfJob = coroutineContext[Job]
                withContext(NonCancellable + Dispatchers.Main) {
                    if (epgRefreshJob == selfJob) {
                        _isEpgLoading.value = false
                    }
                }
            }
        }
        epgRefreshJob = newJob
    }

    fun clearAllEpg() {
        val activeJob = epgRefreshJob
        epgRefreshJob = null
        activeJob?.cancel()
        val clearJob = viewModelScope.launch(Dispatchers.Main) {
            _isEpgLoading.value = true
            _epgStatus.value = "CLEARING"
            try {
                withContext(Dispatchers.IO) {
                    runCatching { activeJob?.join() }
                    epgOperationMutex.withLock {
                        epgRepo.clearAll()
                        epgIndex = EpgIndexUseCase.EpgIndex()
                        xmlTvChannelNamesMap.clear()
                        xmlTvChannelIconsMap.clear()
                        settingsRepo.remove("xmltv_channel_names_json")
                        settingsRepo.remove("xmltv_channel_icons_json")
                    }
                }
                _epgChannelIcons.value = emptyMap()
                _epgPrograms.value = emptyList()
                _currentPrograms.value = emptyMap()
                _nextPrograms.value = emptyMap()
                _epgStatus.value = "CLEARED"
                updateEpgDbSize()
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                AppLogger.e("MainViewModel", "Failed to clear EPG", t)
            } finally {
                withContext(NonCancellable + Dispatchers.Main) {
                    _isEpgLoading.value = false
                }
            }
        }
        epgRefreshJob = clearJob
    }

    fun searchEpgPrograms(query: String): Flow<List<EpgProgram>> = flow {
        emit(epgRepo.searchPrograms(query))
    }.flowOn(Dispatchers.IO)

    fun exportDiagnosticLogs(): String = AppLogger.exportLogs()
    fun clearDiagnosticLogs() = AppLogger.clearLogs()

    /** Export only shareable media-list data; never include channel-lock passwords in Wi-Fi transfers. */
    fun exportWifiTransferJson(): String = backupTransferUseCase.exportFullJson(
        BackupTransferUseCase.BackupSnapshot(
            playlists = _playlists.value,
            epgSources = _epgSources.value,
            favorites = _favorites.value,
            pinned = _pinnedUrls.value,
            locked = _lockedChannels.value,
            lockedFolders = lockedFolders.value,
            hiddenChannels = _hiddenChannels.value,
            hiddenCategories = _hiddenCategories.value,
            customCategoryOrder = customCategoryOrder.value,
            customChannelOrder = customChannelOrder.value
        )
    )

    fun exportBackupJson(): String = exportWifiTransferJson()

    /** Compact shareable JSON tailored specifically for QR code size limits (< 2KB) */
    fun exportQrTransferJson(): String =
        backupTransferUseCase.exportCompactQrJson(_playlists.value, _epgSources.value)

    fun importBackupJson(jsonString: String): Boolean {
        return try {
            val jsonParser = Json { ignoreUnknownKeys = true; isLenient = true }
            if (jsonString.contains("\"playlists\"") || jsonString.contains("\"epgSources\"") || jsonString.contains("\"appSettings\"")) {
                val map: Map<String, String> = jsonParser.decodeFromString(jsonString)
                map["playlists"]?.let { pJson ->
                    val merged = backupTransferUseCase.decodeImportedPlaylists(pJson, _playlists.value)
                    _playlists.value = merged
                    playlistRepo.savePlaylists(merged)
                }

                map["epgSources"]?.let { eJson ->
                    val imported: List<EpgSource> = jsonParser.decodeFromString(eJson)
                    val current = _epgSources.value.toMutableList()
                    imported.forEach { newE ->
                        if (current.none { it.url == newE.url }) current.add(newE)
                    }
                    _epgSources.value = current
                    playlistRepo.saveEpgSources(current)
                }

                map["favorites"]?.let { _favorites.value = jsonParser.decodeFromString(it); channelRepo.saveFavorites(_favorites.value) }
                map["pinned"]?.let { _pinnedUrls.value = jsonParser.decodeFromString(it); channelRepo.savePinned(_pinnedUrls.value) }
                map["locked"]?.let { _lockedChannels.value = jsonParser.decodeFromString(it); channelRepo.saveLockedChannels(_lockedChannels.value) }
                map["lockedFolders"]?.let { lockedFolders.value = jsonParser.decodeFromString(it); channelRepo.saveLockedFolders(lockedFolders.value) }
                map["hiddenChannels"]?.let { _hiddenChannels.value = jsonParser.decodeFromString(it); channelRepo.saveHiddenChannels(_hiddenChannels.value) }
                map["hiddenCategories"]?.let { _hiddenCategories.value = jsonParser.decodeFromString(it); channelRepo.saveHiddenCategories(_hiddenCategories.value) }
                map["customCategoryOrder"]?.let { customCategoryOrder.value = jsonParser.decodeFromString(it); channelRepo.saveCustomCategoryOrder(customCategoryOrder.value) }
                map["customChannelOrder"]?.let { customChannelOrder.value = jsonParser.decodeFromString(it); channelRepo.saveCustomChannelOrder(customChannelOrder.value) }
                map["appSettings"]?.let { settingsJson ->
                    runCatching {
                        val settingsMap: Map<String, String> = jsonParser.decodeFromString(settingsJson)
                        settingsRepo.applyImportedSettings(settingsMap)
                        settingsMap["theme_mode"]?.let { themeMode.value = it }
                        settingsMap["accent_color"]?.let { accentColor.value = it }
                        settingsMap["panel_color"]?.let { panelColor.value = it }
                        settingsMap["ui_style"]?.let { uiStyle.value = it }
                        settingsMap["custom_theme_json"]?.let { customThemeJson.value = it }
                        settingsMap["badge_shape"]?.let { badgeShape.value = it }
                        settingsMap["badge_color"]?.let { badgeColor.value = it }
                        settingsMap["auto_fallback_streams"]?.let { autoFallbackStreams.value = it.toBoolean() }
                        settingsMap["car_fullscreen_mode"]?.let { carFullscreenMode.value = it.toBoolean() }
                        settingsMap["aa_use_root"]?.let { aaUseRoot.value = it.toBoolean() }
                        settingsMap["car_autostart_enabled"]?.let { carAutostartEnabled.value = it.toBoolean() }
                        settingsMap["wheel_next_action"]?.let { wheelNextAction.value = it }
                        settingsMap["wheel_prev_action"]?.let { wheelPrevAction.value = it }
                        settingsMap["wheel_channel_up_action"]?.let { wheelChannelUpAction.value = it }
                        settingsMap["wheel_channel_down_action"]?.let { wheelChannelDownAction.value = it }
                        settingsMap["wheel_play_pause_action"]?.let { wheelPlayPauseAction.value = it }
                        settingsMap["msx_start_url"]?.let { msxStartUrl.value = it }
                    }
                }
                _playlists.value.firstOrNull { it.isSelected && it.enabled }?.let { selected -> loadPlaylist(selected.url) }
                refreshAllEpg(force = true)
                return true
            }

            runCatching {
                val list: List<Playlist> = jsonParser.decodeFromString(jsonString)
                if (list.isNotEmpty()) {
                    list.forEach { addPlaylist(it.name, it.url) }
                    return true
                }
            }
            runCatching {
                val list: List<EpgSource> = jsonParser.decodeFromString(jsonString)
                if (list.isNotEmpty()) {
                    list.forEach { addEpgSource(it.name, it.url) }
                    return true
                }
            }
            runCatching {
                val p: Playlist = jsonParser.decodeFromString(jsonString)
                if (p.url.isNotBlank()) {
                    addPlaylist(p.name, p.url)
                    return true
                }
            }
            runCatching {
                val e: EpgSource = jsonParser.decodeFromString(jsonString)
                if (e.url.isNotBlank()) {
                    addEpgSource(e.name, e.url)
                    return true
                }
            }
            false
        } catch (e: Exception) {
            AppLogger.e("MainViewModel", "Failed to import backup JSON", e)
            false
        }
    }

    fun updateSetting(key: String, value: Any) {
        when (value) {
            is Boolean -> {
                settingsRepo.putBoolean(key, value)
                when (key) {
                    "enable_channel_preview" -> enableChannelPreview.value = value
                    "enable_preview_audio" -> enablePreviewAudio.value = value
                    "audio_mini_player_enabled" -> audioMiniPlayerEnabled.value = value
                    "use_default_user_agent" -> useDefaultUserAgent.value = value
                    "show_clock" -> showClock.value = value
                    "clock_transparent_bg" -> clockTransparentBg.value = value
                    "clock_show_seconds" -> clockShowSeconds.value = value
                    "internet_bg_enabled" -> internetBgEnabled.value = value
                    "internet_bg_dim_enabled" -> internetBgDimEnabled.value = value
                    "hide_playlist_url" -> hidePlaylistUrl.value = value
                    "auto_start_last" -> autoStartLast.value = value
                    "auto_fallback_streams" -> autoFallbackStreams.value = value
                    "full_screen_default" -> fullScreenByDefault.value = value
                    "reload_stream_toggle" -> reloadStreamOnToggle.value = value
                    "force_landscape" -> forceLandscape.value = value
                    "background_playback" -> backgroundPlayback.value = value
                    "car_fullscreen_mode" -> carFullscreenMode.value = value
                    "aa_use_root" -> aaUseRoot.value = value
                    "car_autostart_enabled" -> carAutostartEnabled.value = value
                    "show_source" -> showSource.value = value
                    "show_resolution" -> showResolution.value = value
                    "show_fps" -> showFps.value = value
                    "show_codecs" -> showCodecs.value = value
                    "show_bitrate" -> showBitrate.value = value
                    "show_channel_numbers" -> showChannelNumbers.value = value
                    "volume_gesture_enabled" -> volumeGestureEnabled.value = value
                    "expressive_glow" -> expressiveGlow.value = value
                    "motion_blur" -> motionBlur.value = value
                    "ambient_canvas" -> ambientCanvas.value = value
                    "icon_rotation_enabled" -> iconRotationEnabled.value = value
                    "dynamic_category_icons" -> dynamicCategoryIcons.value = value
                    "show_folder_header_and_back" -> showFolderHeaderAndBack.value = value
                    "show_player_tracks_button" -> showPlayerTracksButton.value = value
                    "show_player_speed_button" -> showPlayerSpeedButton.value = value
                    "show_player_pip_button" -> showPlayerPipButton.value = value
                    "show_player_aspect_button" -> showPlayerAspectButton.value = value
                    "show_player_pin_button" -> showPlayerPinButton.value = value
                    "show_player_favorite_button" -> showPlayerFavoriteButton.value = value
                    "show_player_prev_next_buttons" -> showPlayerPrevNextButtons.value = value
                    "show_player_archive_button" -> showPlayerArchiveButton.value = value
                    "show_player_back_button" -> showPlayerBackButton.value = value
                    "show_player_recent_channels" -> showPlayerRecentChannels.value = value
                }
            }
            is Float -> {
                settingsRepo.putFloat(key, value)
                when (key) {
                    "font_size" -> fontSize.value = value
                    "playback_speed" -> playbackSpeed.value = value
                    "audio_volume_boost" -> audioVolumeBoost.value = value
                    "wave_amplitude" -> waveAmplitude.value = value
                    "wave_speed" -> waveSpeed.value = value
                    "spring_scale" -> springScale.value = value
                }
            }
            is Int -> {
                settingsRepo.putInt(key, value)
                when (key) {
                    "auto_hide_timeout" -> autoHideTimeout.value = value
                    "internet_bg_interval_sec" -> internetBgIntervalSec.value = value
                    "internet_bg_dim_percent" -> internetBgDimPercent.value = value.coerceIn(0, 90)
                    "card_corner_radius" -> cardCornerRadius.value = value
                    "epg_time_offset_hours" -> {
                        epgTimeOffsetHours.value = value
                        viewModelScope.launch { updateCurrentPrograms() }
                    }
                }
            }
            is String -> {
                settingsRepo.putString(key, value)
                when (key) {
                    "language" -> {
                        language.value = value
                        AppLocaleHelper.applyLanguage(value)
                    }
                    "custom_user_agent" -> customUserAgent.value = value
                    "list_size" -> listSize.value = value
                    "theme_mode" -> themeMode.value = value
                    "accent_color" -> accentColor.value = value
                    "last_channel_url" -> lastChannelUrl.value = value
                    "back_behavior" -> backBehavior.value = value
                    "clock_position" -> clockPosition.value = value
                    "top_bar_position" -> topBarPosition.value = value
                    "buffering_level" -> bufferingLevel.value = value
                    "group_sort_order" -> groupSortOrder.value = value
                    "resolution_format" -> resolutionFormat.value = value
                    "badge_shape" -> badgeShape.value = value
                    "badge_color" -> badgeColor.value = value
                    "panel_color" -> panelColor.value = value
                    "ui_style" -> uiStyle.value = value
                    "liquid_glass_type" -> liquidGlassType.value = value
                    "liquid_glass_edge_mode" -> liquidGlassEdgeMode.value = value
                    "last_settings_page" -> lastSettingsPage.value = value
                    "category_display_mode" -> categoryDisplayMode.value = value
                    "catchup_mode" -> catchupMode.value = value
                    "aspect_ratio_mode" -> aspectRatioMode.value = value
                    "hardware_decoder" -> hardwareDecoder.value = value
                    "epg_update_interval" -> epgUpdateInterval.value = value
                    "epg_progress_style" -> epgProgressStyle.value = value
                    "player_glass_tint" -> playerGlassTint.value = value
                    "card_badge_style" -> cardBadgeStyle.value = value
                    "wheel_next_action" -> wheelNextAction.value = value
                    "wheel_prev_action" -> wheelPrevAction.value = value
                    "wheel_channel_up_action" -> wheelChannelUpAction.value = value
                    "wheel_channel_down_action" -> wheelChannelDownAction.value = value
                    "wheel_play_pause_action" -> wheelPlayPauseAction.value = value
                    "msx_start_url" -> msxStartUrl.value = value
                }
            }
        }
    }

    fun addPlaylist(name: String, url: String) {
        _selectedCategory.value = "All"
        selectedFolder.value = null
        _searchQuery.value = ""
        val finalName = name.ifBlank { "Playlist ${_playlists.value.size + 1}" }
        val newPlaylists = _playlists.value.map { it.copy(isSelected = false) }
        val newPlaylist = Playlist(UUID.randomUUID().toString(), finalName, url, isSelected = true)
        _playlists.value = newPlaylists + newPlaylist
        playlistRepo.savePlaylists(_playlists.value)
        loadPlaylist(url)
    }

    fun addXtreamPlaylist(
        name: String,
        server: String,
        username: String,
        pass: String,
        output: String = "ts"
    ) {
        _selectedCategory.value = "All"
        selectedFolder.value = null
        _searchQuery.value = ""
        val safeName = name.ifBlank { "Xtream (${server.take(20)})" }
        val m3uUrl = buildXtreamM3uUrl(server, username, pass, output)
        val newPlaylist = Playlist(
            id = UUID.randomUUID().toString(),
            name = safeName,
            url = m3uUrl,
            isSelected = true,
            playlistType = "XTREAM",
            xtreamServer = server,
            xtreamUsername = username,
            xtreamPassword = pass,
            xtreamOutput = output
        )
        _playlists.value = _playlists.value.map { it.copy(isSelected = false) } + newPlaylist
        playlistRepo.savePlaylists(_playlists.value)
        loadPlaylist(m3uUrl)
    }

    fun deletePlaylist(id: String) {
        val updated = _playlists.value.filter { it.id != id }
        _playlists.value = updated
        playlistRepo.savePlaylists(updated)
        if (updated.isEmpty()) {
            _rawChannels.value = emptyList()
            viewModelScope.launch(Dispatchers.IO) { channelRepo.clearChannelCache() }
        } else if (updated.none { it.isSelected }) {
            selectPlaylist(updated.first().id)
        }
    }

    fun updatePlaylist(updatedPlaylist: Playlist) {
        val previousSelected = _playlists.value.any { it.id == updatedPlaylist.id && it.isSelected }
        var list = _playlists.value.map { current ->
            if (current.id == updatedPlaylist.id) updatedPlaylist else current
        }
        if (!updatedPlaylist.enabled && previousSelected) {
            val fallback = list.firstOrNull { it.enabled && it.id != updatedPlaylist.id }
            list = list.map { it.copy(isSelected = fallback?.id == it.id) }
            _playlists.value = list
            playlistRepo.savePlaylists(list)
            if (fallback != null) {
                loadPlaylist(fallback.url)
            } else {
                _rawChannels.value = emptyList()
                viewModelScope.launch(Dispatchers.IO) { channelRepo.clearChannelCache() }
            }
            return
        }
        if (updatedPlaylist.enabled && updatedPlaylist.isSelected) {
            list = list.map { it.copy(isSelected = it.id == updatedPlaylist.id) }
        }
        _playlists.value = list
        playlistRepo.savePlaylists(list)
        if (updatedPlaylist.isSelected && updatedPlaylist.enabled) loadPlaylist(updatedPlaylist.url)
    }

    fun updateEpgSource(updatedEpgSource: EpgSource) {
        val list = _epgSources.value.map { if (it.id == updatedEpgSource.id) updatedEpgSource else it }
        _epgSources.value = list
        playlistRepo.saveEpgSources(list)
        if (updatedEpgSource.enabled) refreshAllEpg(force = true)
    }

    private fun checkAutoUpdates() {
        _playlists.value.filter { it.isSelected && it.enabled }.forEach { playlist ->
            if (shouldUpdatePlaylist(playlist, isAppLaunch = false)) {
                loadPlaylist(playlist.url)
            }
        }
        if (!_isEpgLoading.value) {
            val epgNeedsUpdate = _epgSources.value.filter { it.enabled }.any { source ->
                shouldUpdateEpgSource(source, isAppLaunch = false)
            }
            if (epgNeedsUpdate) refreshAllEpg()
        }
    }

    fun selectPlaylist(id: String) {
        val target = _playlists.value.find { it.id == id } ?: return
        if (!target.enabled) return
        _selectedCategory.value = "All"
        selectedFolder.value = null
        _searchQuery.value = ""
        _playlists.value = _playlists.value.map { it.copy(isSelected = it.id == id) }
        playlistRepo.savePlaylists(_playlists.value)
        loadPlaylist(target.url)
    }

    fun addEpgSource(name: String, url: String) {
        val cleanUrl = url.trim()
        if (cleanUrl.isBlank()) return
        val cleanName = name.trim().ifBlank { tr("EPG источник") }
        val normalized = cleanUrl.lowercase(Locale.ROOT)
        runCatching {
            val deleted = settingsRepo.getStringSet("deleted_epg_urls").toMutableSet()
            if (deleted.remove(normalized)) {
                settingsRepo.putStringSet("deleted_epg_urls", deleted)
            }
        }.onFailure { AppLogger.e("MainViewModel", "Failed to update deleted EPG set", it) }
        val newSource = EpgSource(UUID.randomUUID().toString(), cleanName, cleanUrl)
        val updatedList = _epgSources.value + newSource
        _epgSources.value = updatedList
        runCatching { playlistRepo.saveEpgSources(updatedList) }
            .onFailure { AppLogger.e("MainViewModel", "Failed to persist new EPG source", it) }
        refreshAllEpg(force = true)
    }

    fun deleteEpgSource(id: String) {
        val target = _epgSources.value.find { it.id == id }
        val remaining = _epgSources.value.filter { it.id != id }
        _epgSources.value = remaining
        runCatching {
            if (target != null) {
                val deleted = settingsRepo.getStringSet("deleted_epg_urls").toMutableSet()
                deleted.add(target.url.trim().lowercase(Locale.ROOT))
                settingsRepo.putStringSet("deleted_epg_urls", deleted)
            }
            playlistRepo.saveEpgSources(remaining)
        }.onFailure { AppLogger.e("MainViewModel", "Failed to persist EPG source removal", it) }

        val activeJob = epgRefreshJob
        epgRefreshJob = null
        activeJob?.cancel()

        val deleteJob = viewModelScope.launch(Dispatchers.Main) {
            try {
                withContext(Dispatchers.IO) {
                    runCatching { activeJob?.join() }
                    epgOperationMutex.withLock {
                        if (target != null) {
                            runCatching { epgRepo.deleteBySourceUrl(target.url) }
                                .onFailure { AppLogger.e("MainViewModel", "Failed to delete EPG rows for ${target.url}", it) }
                        }
                        if (remaining.isEmpty()) {
                            epgRepo.clearAll()
                            epgIndex = EpgIndexUseCase.EpgIndex()
                            xmlTvChannelNamesMap.clear()
                            xmlTvChannelIconsMap.clear()
                            settingsRepo.remove("xmltv_channel_names_json")
                            settingsRepo.remove("xmltv_channel_icons_json")
                        } else {
                            val validPrograms = epgRepo.getCachedPrograms()
                            processLoadedEpg(validPrograms)
                        }
                    }
                }
                if (remaining.isEmpty()) {
                    _epgChannelIcons.value = emptyMap()
                    _epgPrograms.value = emptyList()
                    _currentPrograms.value = emptyMap()
                    _nextPrograms.value = emptyMap()
                    _epgStatus.value = "CLEARED"
                }
                updateEpgDbSize()
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                AppLogger.e("MainViewModel", "Failed to delete EPG source ${target?.url}", t)
            }
        }
        epgRefreshJob = deleteJob
    }

    fun clearData() {
        settingsRepo.clearAll()
        _playlists.value = emptyList()
        _epgSources.value = emptyList()
        _rawChannels.value = emptyList()
        _epgPrograms.value = emptyList()
        epgIndex = EpgIndexUseCase.EpgIndex()
        _currentPrograms.value = emptyMap()
        _nextPrograms.value = emptyMap()
        _favorites.value = emptySet()
        _pinnedUrls.value = emptySet()
        _channelViewingTimes.value = emptyMap()
        _lockedChannels.value = emptyMap()
        _recentChannels.value = emptyList()
        viewModelScope.launch(Dispatchers.IO) {
            epgRepo.clearAll()
            channelRepo.clearChannelCache()
        }
    }

    fun lockFolder(folder: String, pass: String) {
        val map = lockedFolders.value.toMutableMap()
        map[folder] = pass
        lockedFolders.value = map
        channelRepo.saveLockedFolders(map)
    }

    fun unlockFolder(folder: String) {
        val map = lockedFolders.value.toMutableMap()
        map.remove(folder)
        lockedFolders.value = map
        channelRepo.saveLockedFolders(map)
    }

    fun isFolderLocked(folder: String): Boolean = lockedFolders.value.containsKey(folder)
    fun getFolderPassword(folder: String): String? = lockedFolders.value[folder]

    fun moveCategory(folder: String, targetPosition: Int) {
        val current = categories.value.filterNot { it in listOf("All", "Favorites", "Recent") }.toMutableList()
        current.remove(folder)
        val clamped = targetPosition.coerceIn(0, current.size)
        current.add(clamped, folder)
        customCategoryOrder.value = current
        channelRepo.saveCustomCategoryOrder(current)
    }

    fun moveChannel(channelUrl: String, targetPosition: Int) {
        val currentChannels = filteredChannels.value.map { it.url }.toMutableList()
        currentChannels.remove(channelUrl)
        val clamped = targetPosition.coerceIn(0, currentChannels.size)
        currentChannels.add(clamped, channelUrl)
        customChannelOrder.value = currentChannels
        channelRepo.saveCustomChannelOrder(currentChannels)
    }

    fun selectCategory(category: String) { _selectedCategory.value = category }
    fun updateSearchQuery(query: String) { _searchQuery.value = query }

    fun getChannelArchivePrograms(channel: IptvChannel?): List<EpgProgram> =
        epgIndexUseCase.getArchivePrograms(channel, epgIndex)

    /**
     * Loads a wide EPG window (14 days back, 7 days ahead) directly from disk for a single channel
     * so archive/guide dialogs show multi-day history and schedule without bloating startup RAM.
     */
    suspend fun loadChannelFullGuide(
        channel: IptvChannel?,
        windowPastMs: Long = 14L * 24L * 3600L * 1000L,
        windowFutureMs: Long = 7L * 24L * 3600L * 1000L
    ): List<EpgProgram> = withContext(Dispatchers.IO) {
        if (channel == null) return@withContext emptyList()
        val ids = buildSet {
            channel.epgId?.lowercase(Locale.ROOT)?.trim()?.takeIf { it.isNotEmpty() }?.let(::add)
            channel.tvgName?.lowercase(Locale.ROOT)?.trim()?.takeIf { it.isNotEmpty() }?.let(::add)
            channel.name.lowercase(Locale.ROOT).trim().takeIf { it.isNotEmpty() }?.let(::add)
            // Also include XMLTV channel IDs whose display names match this channel
            val targets = toList().toSet()
            if (targets.isNotEmpty()) {
                for ((xmlId, names) in xmlTvChannelNamesMap) {
                    if (names.any { it.lowercase(Locale.ROOT).trim() in targets }) {
                        add(xmlId.lowercase(Locale.ROOT).trim())
                    }
                }
            }
        }
        epgRepo.getProgramsForChannelIds(ids, windowPastMs, windowFutureMs)
    }

    fun getChannelSchedule(url: String): Flow<List<EpgProgram>> = flow {
        val channel = allChannels.value.find { it.url == url }
        emit(epgIndexUseCase.getUpcomingSchedule(channel, epgIndex))
    }
}
