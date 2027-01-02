package com.kraftplay.openiptv.ui

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kraftplay.openiptv.R
import com.kraftplay.openiptv.lsposed.LSPosedStatus
import com.kraftplay.openiptv.model.CustomThemeConfig
import com.kraftplay.openiptv.model.EpgSource
import com.kraftplay.openiptv.model.Playlist
import com.kraftplay.openiptv.ui.settings.UpdateAvailableDialog
import com.kraftplay.openiptv.viewmodel.MainViewModel
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL

enum class SettingsPage(
    val title: String,
    val subtitle: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    PLAYLISTS("Плейлисты и EPG", "Управление плейлистами M3U, источниками EPG и синхронизация", Icons.Rounded.ListAlt),
    APPEARANCE("Внешний вид и тема", "Цветовые темы, Material You 3, стили интерфейса, формы значков, шрифты и размер списка", Icons.Rounded.Palette),
    PLAYER("Плеер и воспроизведение", "Соотношение сторон, декодирование, буферизация, фоновый режим и таймер сна", Icons.Rounded.PlayCircle),
    WHEEL("Настройки Android Auto", "Модуль LSPosed, кнопки на руле, параметры воспроизведения и зеркалирования в авто", Icons.Rounded.DirectionsCar),
    CATEGORIES("Категории и каналы", "Режим отображения, сортировка групп, скрытие категорий и каналов", Icons.Rounded.Category),
    NAVIGATION("Навигация и управление", "Поведение кнопки Назад, жесты управления и отображение ссылок", Icons.Rounded.Navigation),
    BACKUP("Резервное копирование и сеть", "Экспорт и импорт настроек и передача по Wi-Fi", Icons.Rounded.Backup),
    ABOUT("О приложении и сообщество", "Обновления приложения, Telegram, GitHub и сброс данных", Icons.Rounded.Info)
}

data class SearchSettingItem(
    val title: String,
    val subtitle: String,
    val pageName: String,
    val targetPage: SettingsPage,
    val keywords: String = ""
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboardManager = LocalClipboardManager.current

    val playlists by viewModel.playlists.collectAsState()
    val epgSources by viewModel.epgSources.collectAsState()
    val fontSize by viewModel.fontSize.collectAsState()
    val showClock by viewModel.showClock.collectAsState()
    val clockTransparentBg by viewModel.clockTransparentBg.collectAsState()
    val clockShowSeconds by viewModel.clockShowSeconds.collectAsState()
    val internetBgEnabled by viewModel.internetBgEnabled.collectAsState()
    val internetBgIntervalSec by viewModel.internetBgIntervalSec.collectAsState()
    val internetBgDimEnabled by viewModel.internetBgDimEnabled.collectAsState()
    val internetBgDimPercent by viewModel.internetBgDimPercent.collectAsState()
    val clockPosition by viewModel.clockPosition.collectAsState()
    val topBarPosition by viewModel.topBarPosition.collectAsState()
    val dynamicCategoryIcons by viewModel.dynamicCategoryIcons.collectAsState()
    val showFolderHeaderAndBack by viewModel.showFolderHeaderAndBack.collectAsState()
    val language by viewModel.language.collectAsState()
    val hidePlaylistUrl by viewModel.hidePlaylistUrl.collectAsState()
    val listSize by viewModel.listSize.collectAsState()
    val themeMode by viewModel.themeMode.collectAsState()
    val accentColor by viewModel.accentColor.collectAsState()
    val uiStyle by viewModel.uiStyle.collectAsState()
    val liquidGlassType by viewModel.liquidGlassType.collectAsState()
    val liquidGlassEdgeMode by viewModel.liquidGlassEdgeMode.collectAsState()
    val catDisplayMode by viewModel.categoryDisplayMode.collectAsState()
    val customThemeJson by viewModel.customThemeJson.collectAsState()
    val aspectRatioMode by viewModel.aspectRatioMode.collectAsState()

    val showSource by viewModel.showSource.collectAsState()
    val showResolution by viewModel.showResolution.collectAsState()
    val showFps by viewModel.showFps.collectAsState()
    val showCodecs by viewModel.showCodecs.collectAsState()
    val showBitrate by viewModel.showBitrate.collectAsState()
    val resFormat by viewModel.resolutionFormat.collectAsState()

    val autoStartLast by viewModel.autoStartLast.collectAsState()
    val forceLandscape by viewModel.forceLandscape.collectAsState()
    val backgroundPlayback by viewModel.backgroundPlayback.collectAsState()
    val autoFallbackStreams by viewModel.autoFallbackStreams.collectAsState()
    val carFullscreenMode by viewModel.carFullscreenMode.collectAsState()
    val carFsCollapseSidebar by viewModel.carFsCollapseSidebar.collectAsState()
    val opensmartBackend by viewModel.opensmartBackend.collectAsState()
    val autoHideTimeout by viewModel.autoHideTimeout.collectAsState()
    val bufferingLevel by viewModel.bufferingLevel.collectAsState()
    val backBehavior by viewModel.backBehavior.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val hiddenCategories by viewModel.hiddenCategories.collectAsState()
    val catchupMode by viewModel.catchupMode.collectAsState()
    val sleepMinutes by viewModel.sleepTimer.collectAsState()
    val groupSortOrder by viewModel.groupSortOrder.collectAsState()

    val hardwareDecoder by viewModel.hardwareDecoder.collectAsState()
    val showChannelNumbers by viewModel.showChannelNumbers.collectAsState()
    val volumeGestureEnabled by viewModel.volumeGestureEnabled.collectAsState()
    val epgUpdateInterval by viewModel.epgUpdateInterval.collectAsState()
    val badgeShape by viewModel.badgeShape.collectAsState()
    val badgeColor by viewModel.badgeColor.collectAsState()
    val panelColor by viewModel.panelColor.collectAsState()

    val expressiveGlow by viewModel.expressiveGlow.collectAsState()
    val motionBlur by viewModel.motionBlur.collectAsState()
    val waveAmplitude by viewModel.waveAmplitude.collectAsState()
    val waveSpeed by viewModel.waveSpeed.collectAsState()
    val cardCornerRadius by viewModel.cardCornerRadius.collectAsState()
    val springScale by viewModel.springScale.collectAsState()
    val ambientCanvas by viewModel.ambientCanvas.collectAsState()
    val epgProgressStyle by viewModel.epgProgressStyle.collectAsState()
    val playerGlassTint by viewModel.playerGlassTint.collectAsState()
    val cardBadgeStyle by viewModel.cardBadgeStyle.collectAsState()
    val iconRotationEnabled by viewModel.iconRotationEnabled.collectAsState()
    val showPlayerTracksButton by viewModel.showPlayerTracksButton.collectAsState()
    val showPlayerSpeedButton by viewModel.showPlayerSpeedButton.collectAsState()
    val showPlayerPipButton by viewModel.showPlayerPipButton.collectAsState()
    val showPlayerAspectButton by viewModel.showPlayerAspectButton.collectAsState()
    val showPlayerPinButton by viewModel.showPlayerPinButton.collectAsState()
    val showPlayerFavoriteButton by viewModel.showPlayerFavoriteButton.collectAsState()
    val showPlayerPrevNextButtons by viewModel.showPlayerPrevNextButtons.collectAsState()
    val showPlayerArchiveButton by viewModel.showPlayerArchiveButton.collectAsState()
    val showPlayerBackButton by viewModel.showPlayerBackButton.collectAsState()
    val showPlayerRecentChannels by viewModel.showPlayerRecentChannels.collectAsState()

    val wheelNextAction by viewModel.wheelNextAction.collectAsState()
    val wheelPrevAction by viewModel.wheelPrevAction.collectAsState()
    val wheelChannelUpAction by viewModel.wheelChannelUpAction.collectAsState()
    val wheelChannelDownAction by viewModel.wheelChannelDownAction.collectAsState()
    val wheelPlayPauseAction by viewModel.wheelPlayPauseAction.collectAsState()
    val carAutostartEnabled by viewModel.carAutostartEnabled.collectAsState()
    val aaUseRoot by viewModel.aaUseRoot.collectAsState()

    val isEpgLoading by viewModel.isEpgLoading.collectAsState()
    val epgStatus by viewModel.epgStatus.collectAsState()
    val epgDbSize by viewModel.epgDbSize.collectAsState()

    LaunchedEffect(language) {
        I18n.apply(language)
    }

    val savedPageName by viewModel.lastSettingsPage.collectAsState()
    val initialPage = remember {
        SettingsPage.entries.find { it.name == savedPageName }
    }
    var activePage by remember { mutableStateOf<SettingsPage?>(initialPage) }
    var searchQuery by remember { mutableStateOf("") }
    var showSearch by remember { mutableStateOf(false) }
    val mainListState = rememberLazyListState()

    LaunchedEffect(activePage) {
        if (activePage == null && savedPageName.isNotBlank()) {
            val pageIndex = SettingsPage.entries.indexOfFirst { it.name == savedPageName }
            if (pageIndex >= 0) {
                mainListState.animateScrollToItem((pageIndex + 2).coerceAtMost(SettingsPage.entries.size))
            }
        }
    }

    BackHandler(enabled = true) {
        if (searchQuery.isNotEmpty() || showSearch) {
            searchQuery = ""
            showSearch = false
        } else if (activePage != null) {
            activePage = null
            viewModel.updateSetting("last_settings_page", "")
        } else {
            onBack()
        }
    }

    var activeUpdateDownloadId by remember { mutableStateOf<Long?>(null) }
    DisposableEffect(context, activeUpdateDownloadId) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                if (intent.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
                val completedId = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
                if (completedId != activeUpdateDownloadId) return
                val manager = ctx.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                val query = DownloadManager.Query().setFilterById(completedId)
                manager.query(query).use { cursor ->
                    if (!cursor.moveToFirst()) return
                    val status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                    if (status != DownloadManager.STATUS_SUCCESSFUL) {
                        Toast.makeText(ctx, tr("Ошибка загрузки обновления. Попробуйте скачать через браузер."), Toast.LENGTH_LONG).show()
                        return
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !ctx.packageManager.canRequestPackageInstalls()) {
                    Toast.makeText(ctx, tr("Разрешите установку из неизвестных источников и повторите"), Toast.LENGTH_LONG).show()
                    val permIntent = Intent(
                        android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${ctx.packageName}")
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { ctx.startActivity(permIntent) }
                    return
                }
                val apkUri = manager.getUriForDownloadedFile(completedId) ?: return
                val installIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(apkUri, "application/vnd.android.package-archive")
                    clipData = ClipData.newUri(ctx.contentResolver, "KitTV update APK", apkUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                runCatching { ctx.startActivity(installIntent) }.onFailure {
                    Toast.makeText(ctx, tr("Не удалось открыть установщик APK"), Toast.LENGTH_LONG).show()
                }
            }
        }
        val filter = IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
        if (Build.VERSION.SDK_INT >= 33) {
            androidx.core.content.ContextCompat.registerReceiver(context, receiver, filter, androidx.core.content.ContextCompat.RECEIVER_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            context.registerReceiver(receiver, filter)
        }
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }

    var showAddPlaylistDialog by remember { mutableStateOf(false) }
    var showWifiDeviceTransfer by remember { mutableStateOf(false) }
    var showQrScannerDialog by remember { mutableStateOf(false) }
    var qrScannerTitle by remember { mutableStateOf("") }
    var showQrExportDialog by remember { mutableStateOf(false) }
    var showReceiveQrDialog by remember { mutableStateOf(false) }
    var showAddEpgDialog by remember { mutableStateOf(false) }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var showChannelDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showClearCacheDialog by remember { mutableStateOf(false) }
    var showCustomUiDialog by remember { mutableStateOf(false) }
    var showUserAgentDialog by remember { mutableStateOf(false) }
    var showAddXtreamDialog by remember { mutableStateOf(false) }
    var xtreamName by remember { mutableStateOf("") }
    var xtreamServer by remember { mutableStateOf("") }
    var xtreamUser by remember { mutableStateOf("") }
    var xtreamPass by remember { mutableStateOf("") }
    var xtreamOutput by remember { mutableStateOf("ts") }
    var customJsonText by remember { mutableStateOf(customThemeJson) }

    var editingPlaylist by remember { mutableStateOf<Playlist?>(null) }
    var editingEpgSource by remember { mutableStateOf<EpgSource?>(null) }
    var showPasswordPrompt by remember { mutableStateOf<Playlist?>(null) }
    var inputPass by remember { mutableStateOf("") }
    var passError by remember { mutableStateOf(false) }
    var importJsonText by remember { mutableStateOf("") }
    var tempName by remember { mutableStateOf("") }
    var tempUrl by remember { mutableStateOf("") }
    var checkingUpdate by remember { mutableStateOf(false) }
    var pendingUpdate by remember { mutableStateOf<Triple<String, String, String>?>(null) }

    val activityResultRegistryOwner = LocalActivityResultRegistryOwner.current
    val playlistFilePicker = if (activityResultRegistryOwner != null) {
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument()
        ) { uri: Uri? ->
            if (uri != null) {
                runCatching {
                    val fileName = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                        ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null } ?: "playlist.m3u"
                    viewModel.importPlaylistFile(uri, fileName)
                    Toast.makeText(context, tr("Импорт плейлиста: {0}", fileName), Toast.LENGTH_SHORT).show()
                }
            }
        }
    } else null

    val settingsBarHorizontal: @Composable () -> Unit = {
        val barInsetsModifier = when (topBarPosition) {
            "Top" -> Modifier.statusBarsPadding()
            "Bottom" -> Modifier.navigationBarsPadding()
            else -> Modifier
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(barInsetsModifier)
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            val isGlass = LocalUiStyle.current == "LiquidGlass"
            val glassType = LocalLiquidGlassType.current
            Surface(
                shape = RoundedCornerShape(if (isGlass) 24.dp else 16.dp),
                color = if (isGlass) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f),
                tonalElevation = if (isGlass) 0.dp else 4.dp,
                shadowElevation = if (isGlass) 0.dp else 6.dp,
                border = if (isGlass) null else BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (isGlass) Modifier.liquidGlass(RoundedCornerShape(24.dp), glassType, 24.dp)
                        else Modifier
                    )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    IconButton(
                        onClick = {
                            if (searchQuery.isNotEmpty() || showSearch) {
                                searchQuery = ""
                                showSearch = false
                            } else if (activePage != null) activePage = null
                            else onBack()
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = tr("Назад"),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = if (activePage != null) tr(activePage!!.title) else tr("Настройки"),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            if (showSearch) {
                                searchQuery = ""
                                showSearch = false
                            } else {
                                showSearch = true
                            }
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            if (showSearch) Icons.Rounded.Close else Icons.Rounded.Search,
                            contentDescription = tr("Поиск настроек"),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }

    val settingsBarVertical: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 4.dp, vertical = 8.dp)
        ) {
            val isGlass = LocalUiStyle.current == "LiquidGlass"
            val glassType = LocalLiquidGlassType.current
            Surface(
                shape = RoundedCornerShape(if (isGlass) 24.dp else 16.dp),
                color = if (isGlass) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
                tonalElevation = if (isGlass) 0.dp else 6.dp,
                shadowElevation = if (isGlass) 0.dp else 8.dp,
                border = if (isGlass) null else BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                ),
                modifier = Modifier
                    .fillMaxHeight()
                    .width(64.dp)
                    .then(
                        if (isGlass) Modifier.liquidGlass(RoundedCornerShape(24.dp), glassType, 24.dp)
                        else Modifier
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(vertical = 8.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    IconButton(
                        onClick = {
                            if (searchQuery.isNotEmpty() || showSearch) {
                                searchQuery = ""
                                showSearch = false
                            } else if (activePage != null) activePage = null
                            else onBack()
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = tr("Назад"),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(Modifier.height(6.dp))

                    IconButton(
                        onClick = {
                            if (showSearch) {
                                searchQuery = ""
                                showSearch = false
                            } else {
                                showSearch = true
                            }
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            if (showSearch) Icons.Rounded.Close else Icons.Rounded.Search,
                            contentDescription = tr("Поиск настроек"),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    Text(
                        text = if (activePage != null) tr(activePage!!.title) else tr("Настройки"),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }

    CompositionLocalProvider(
        LocalUiStyle provides uiStyle,
        LocalInternetBgEnabled provides internetBgEnabled,
        LocalInternetBgIntervalSec provides internetBgIntervalSec,
        LocalInternetBgDimEnabled provides internetBgDimEnabled,
        LocalInternetBgDimPercent provides internetBgDimPercent
    ) {
        StyledBackground(uiStyle = uiStyle) {
            Scaffold(
                containerColor = Color.Transparent,
                topBar = {
                    if (topBarPosition == "Top") {
                        settingsBarHorizontal()
                    }
                },
                bottomBar = {
                    if (topBarPosition == "Bottom") {
                        settingsBarHorizontal()
                    }
                }
            ) { paddingValues ->
                Box(modifier = Modifier.padding(paddingValues).fillMaxSize()) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        if (topBarPosition == "Left") {
                            settingsBarVertical()
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(horizontal = 16.dp)
                        ) {
                            if (showSearch || searchQuery.isNotBlank()) {
                                SettingsSearch(
                                    query = searchQuery,
                                    onQueryChange = { searchQuery = it }
                                )
                            }

                            if (searchQuery.isNotBlank()) {
                                val q = searchQuery.trim().lowercase()
                                val allSearchItems = remember {
                                    listOf(
                                        SearchSettingItem("Плейлисты", "Управление списком IPTV провайдеров, M3U, Xtream", "Плейлисты", SettingsPage.PLAYLISTS, "playlist m3u xtream provider list url"),
                                        SearchSettingItem("Источники EPG (Телепрограмма)", "Синхронизация и добавление источников телепрограммы", "Плейлисты", SettingsPage.PLAYLISTS, "epg xmltv телепрограмма программа передач"),
                                        SearchSettingItem("Автообновление EPG", "Периодичность проверки телепрограммы", "Плейлисты", SettingsPage.PLAYLISTS, "epg update interval auto refresh автообновление"),
                                        SearchSettingItem("Смещение времени EPG (Часы)", "Корректировка времени телепрограммы (+/- часы)", "Плейлисты", SettingsPage.PLAYLISTS, "epg time offset shift timezone часы смещение"),
                                        SearchSettingItem("Очистить EPG кэш", "Удалить кэш телепрограммы", "Плейлисты", SettingsPage.PLAYLISTS, "epg clear delete cache очистить удалить кэш"),

                                        SearchSettingItem("Язык приложения", "Выберите язык отображения интерфейса (Русский / English)", "Внешний вид", SettingsPage.APPEARANCE, "language lang русский english"),
                                        SearchSettingItem("Стиль UI", "Material You 3 / Liquid Glass оформление поверхностей и карточек", "Внешний вид", SettingsPage.APPEARANCE, "style ui theme liquid glass material"),
                                        SearchSettingItem("Форма значков Material You 3", "Печенька, Клевер, Вспышка, Волна, Звезда, Ромб...", "Внешний вид", SettingsPage.APPEARANCE, "badge shape icon форма значков"),
                                        SearchSettingItem("Тема", "Светлая, Тёмная, AMOLED, Хеллоуин, Зима", "Внешний вид", SettingsPage.APPEARANCE, "theme color dark light amoled тема"),
                                        SearchSettingItem("Цвет акцента", "Синий, Зеленый, Красный, Фиолетовый, Оранжевый, Розовый, Бирюзовый", "Внешний вид", SettingsPage.APPEARANCE, "accent color цвет акцента"),
                                        SearchSettingItem("Цвет панелей и карточек", "Фоновый оттенок панелей: Авто, Синий, Графит, Фиолетовый, Полуночный, Изумрудный", "Внешний вид", SettingsPage.APPEARANCE, "panel color background панели карточки"),
                                        SearchSettingItem("Цвет бейджиков", "Оттенок значков и иконок разделов", "Внешний вид", SettingsPage.APPEARANCE, "badge color icon бейджик"),
                                        SearchSettingItem("Анимация поворота значков", "Вращение геометрических значков при фокусе/нажатии", "Внешний вид", SettingsPage.APPEARANCE, "rotation animation icon поворот анимация"),
                                        SearchSettingItem("Подсветка фокуса карточек", "Выразительное свечение и светящийся контур при фокусе", "Внешний вид", SettingsPage.APPEARANCE, "glow expressive focus подсветка свечение"),
                                        SearchSettingItem("Анимированный фоновый свет", "Плавающие мягкие градиентные фигуры на фоне", "Внешний вид", SettingsPage.APPEARANCE, "ambient canvas bg фон градиент"),
                                        SearchSettingItem("Разный фон из интернета", "Показывать картинки из интернета вместо кружочков на фоне", "Внешний вид", SettingsPage.APPEARANCE, "internet background wallpaper картинки фон интернет"),
                                        SearchSettingItem("Интервал смены фона", "Как часто менять фоновую картинку", "Внешний вид", SettingsPage.APPEARANCE, "interval background timer интервал смена фона"),
                                        SearchSettingItem("Прозрачный фон часов", "Убрать подложку у часов поверх видео в плеере", "Внешний вид", SettingsPage.APPEARANCE, "clock transparent background прозрачный фон часы"),
                                        SearchSettingItem("Показывать секунды в часах", "Отображать время с секундами (ЧЧ:ММ:СС) везде", "Внешний вид", SettingsPage.APPEARANCE, "clock seconds секунды часы время"),
                                        SearchSettingItem("Закругление карточек", "Радиус углов карточек каналов", "Внешний вид", SettingsPage.APPEARANCE, "corner radius round закругление углы"),
                                        SearchSettingItem("Сила отклика нажатия (Scale)", "Масштаб увеличения карточки при фокусе", "Внешний вид", SettingsPage.APPEARANCE, "spring scale animation отклик масштаб"),
                                        SearchSettingItem("Стиль прогресса EPG", "Внешний вид полосы текущей передачи (волна/линия)", "Внешний вид", SettingsPage.APPEARANCE, "epg progress bar wavy стиль прогресс"),
                                        SearchSettingItem("Стиль стекла плеера", "Оформление инфопанели при просмотре", "Внешний вид", SettingsPage.APPEARANCE, "player glass tint стекло плеера"),
                                        SearchSettingItem("Размер элементов списка", "Компактный, стандартный, плитка, сетка", "Внешний вид", SettingsPage.APPEARANCE, "list size grid card стиль списка"),
                                        SearchSettingItem("Размер шрифта", "Размер текста каналов и меню", "Внешний вид", SettingsPage.APPEARANCE, "font size text шрифт"),
                                        SearchSettingItem("Показывать номера каналов", "Отображать порядковые номера рядом с названием", "Внешний вид", SettingsPage.APPEARANCE, "channel numbers number номера"),
                                        SearchSettingItem("Показывать часы", "Отображать часы на экране и панели плеера", "Внешний вид", SettingsPage.APPEARANCE, "clock time show часы время"),
                                        SearchSettingItem("Положение часов", "Сверху слева, Сверху справа, Снизу слева, Снизу справа, Спрятать", "Внешний вид", SettingsPage.APPEARANCE, "clock position place hide положение часов"),
                                        SearchSettingItem("Расположение панели управления", "Положение панели с названием, плейлистами и кнопками", "Внешний вид", SettingsPage.APPEARANCE, "top bar position панель верх низ лево"),
                                        SearchSettingItem("Своя тема (JSON)", "Настройка пользовательской темы JSON", "Внешний вид", SettingsPage.APPEARANCE, "custom theme json своя тема"),

                                        SearchSettingItem("Соотношение сторон", "По умолчанию, Заполнить, Растянуть, 16:9, 4:3", "Плеер", SettingsPage.PLAYER, "aspect ratio player 16:9 4:3 соотношение"),
                                        SearchSettingItem("Аппаратный декодер", "Auto, Hardware, Software декодер видеопотока", "Плеер", SettingsPage.PLAYER, "hardware decoder software exoplayer декодер"),
                                        SearchSettingItem("Автопереключение на резервные зеркала", "При сбое видеопотока искать рабочее зеркало", "Плеер", SettingsPage.PLAYER, "fallback mirror резерв зеркало автопереключение"),
                                        SearchSettingItem("Буферизация", "Низкий, Средний, Высокий сетевой буфер", "Плеер", SettingsPage.PLAYER, "buffer stream network буфер"),
                                        SearchSettingItem("Предпросмотр канала при наведении фокуса", "Мини-плеер и телепрограмма справа", "Плеер", SettingsPage.PLAYER, "preview mini player предпросмотр"),
                                        SearchSettingItem("Звук в предпросмотре", "Воспроизводить звук при предпросмотре канала", "Плеер", SettingsPage.PLAYER, "preview audio sound звук предпросмотр"),
                                        SearchSettingItem("Таймер сна", "Автоотключение плеера по таймеру", "Плеер", SettingsPage.PLAYER, "sleep timer auto off таймер сна"),
                                        SearchSettingItem("Показывать источник", "Имя плейлиста или сервера в строке информации", "Плеер", SettingsPage.PLAYER, "info source источник"),
                                        SearchSettingItem("Показывать разрешение", "Разрешение видеопотока", "Плеер", SettingsPage.PLAYER, "info resolution разрешение"),
                                        SearchSettingItem("Показывать FPS", "Частота кадров в секунду", "Плеер", SettingsPage.PLAYER, "info fps кадры"),
                                        SearchSettingItem("Показывать кодеки", "Тип видео и аудио кодека в плеере", "Плеер", SettingsPage.PLAYER, "info codec кодеки"),
                                        SearchSettingItem("Показывать битрейт", "Битрейт потока в килобитах", "Плеер", SettingsPage.PLAYER, "info bitrate битрейт"),
                                        SearchSettingItem("Формат разрешения", "Отображение качества в пикселях или метках", "Плеер", SettingsPage.PLAYER, "resolution format пиксели метки"),
                                        SearchSettingItem("Автозапуск последнего канала", "Включать эфир при входе в приложение", "Плеер", SettingsPage.PLAYER, "autostart last channel автозапуск"),
                                        SearchSettingItem("Принудительный ландшафт", "Фиксирует альбомный режим в плеере", "Плеер", SettingsPage.PLAYER, "landscape orientation альбомный поворот"),
                                        SearchSettingItem("Фоновое воспроизведение", "Продолжать воспроизведение при сворачивании (PiP)", "Плеер", SettingsPage.PLAYER, "background pip картинка в картинке фон"),
                                        SearchSettingItem("Кнопка аудиодорожек и субтитров", "Показывать кнопки аудиодорожек и субтитров в плеере", "Плеер", SettingsPage.PLAYER, "audio tracks subtitles аудиодорожки субтитры кнопки плеер"),
                                        SearchSettingItem("Кнопка скорости", "Показывать кнопку выбора скорости воспроизведения", "Плеер", SettingsPage.PLAYER, "speed скорость кнопки плеер"),
                                        SearchSettingItem("Кнопка «В окне» (PiP)", "Показывать кнопку режима картинка-в-картинке", "Плеер", SettingsPage.PLAYER, "pip window окне картинка кнопки плеер"),
                                        SearchSettingItem("Кнопка изменения картинки", "Показывать кнопку смены соотношения сторон", "Плеер", SettingsPage.PLAYER, "aspect ratio resize картинка соотношение кнопки плеер"),
                                        SearchSettingItem("Кнопка «Закрепить»", "Показывать кнопку закрепления канала", "Плеер", SettingsPage.PLAYER, "pin закрепить кнопки плеер"),
                                        SearchSettingItem("Кнопка «Избранное»", "Показывать кнопку лайка / избранного", "Плеер", SettingsPage.PLAYER, "favorite like лайк избранное кнопки плеер"),
                                        SearchSettingItem("Кнопки пред./след. канал", "Показывать кнопки переключения на предыдущий и следующий канал", "Плеер", SettingsPage.PLAYER, "previous next предыдущий следующий канал кнопки плеер"),
                                        SearchSettingItem("Кнопка «Архив передач»", "Показывать кнопку открытия архива и программы передач", "Плеер", SettingsPage.PLAYER, "archive epg архив передач кнопки плеер"),
                                        SearchSettingItem("Кнопка «Назад»", "Показывать кнопку возврата из плеера", "Плеер", SettingsPage.PLAYER, "back назад кнопки плеер"),
                                        SearchSettingItem("Недавние каналы сверху", "Показывать ленту ранее просмотренных каналов вверху плеера", "Плеер", SettingsPage.PLAYER, "recent history предыдущие каналы сверху плеер"),

                                        SearchSettingItem("Автозапуск в авто", "Автоматически включать последний канал при подключении к авто", "Авто", SettingsPage.WHEEL, "android auto car autostart авто"),
                                        SearchSettingItem("Фоновый звук в авто", "Продолжать звук при сворачивании плеера на магнитоле", "Авто", SettingsPage.WHEEL, "android auto background audio звук магнитола"),
                                        SearchSettingItem("Сворачивать панель AA в OpenFS", "Скрывать боковую панель Android Auto при запуске в полноэкранном режиме (через LSPosed)", "Авто", SettingsPage.WHEEL, "android auto sidebar rail панель openfs полноэкранный fermata"),

                                        SearchSettingItem("Сортировка групп", "Порядок категорий в списке (По умолчанию / Алфавит)", "Категории", SettingsPage.CATEGORIES, "group category sort order сортировка"),
                                        SearchSettingItem("Режим архива (Catchup)", "Auto, Flussonic, Shift, Append", "Категории", SettingsPage.CATEGORIES, "catchup archive epg архив"),
                                        SearchSettingItem("Управление категориями", "Скрытие и показ групп каналов", "Категории", SettingsPage.CATEGORIES, "hide show categories управление категориями"),
                                        SearchSettingItem("Управление каналами", "Скрытие отдельных каналов из списка", "Категории", SettingsPage.CATEGORIES, "hide show channels управление каналами"),
                                        SearchSettingItem("Иконки категорий по названию", "Тематические иконки и флаги вместо папок", "Категории", SettingsPage.CATEGORIES, "dynamic category icons folder flags иконки"),
                                        SearchSettingItem("Заголовок категорий и кнопка Назад", "Показывать сверху название и возврат к папкам", "Категории", SettingsPage.CATEGORIES, "category header back folders"),

                                        SearchSettingItem("Действие кнопки Назад", "Поведение при нажатии Назад на главном экране", "Навигация", SettingsPage.NAVIGATION, "back button exit behavior назад выход"),
                                        SearchSettingItem("Жесты управления", "Жесты свайпа для громкости и яркости", "Навигация", SettingsPage.NAVIGATION, "volume gesture swipe жесты"),
                                        SearchSettingItem("Скрывать URL плейлиста", "Скрывать прямые ссылки на плейлист в интерфейсе", "Навигация", SettingsPage.NAVIGATION, "hide url playlist link ссылка"),

                                        SearchSettingItem("Экспорт настроек (Текст)", "Скопировать резервную копию в буфер обмена", "Резервное копирование", SettingsPage.BACKUP, "backup export json экспорт"),
                                        SearchSettingItem("Импорт настроек (Текст)", "Восстановить настройки из текста JSON", "Резервное копирование", SettingsPage.BACKUP, "backup import json импорт"),
                                        SearchSettingItem("Передача по WIFI и QR-коду", "Передача настроек, плейлистов и EPG по локальной сети или QR", "Резервное копирование", SettingsPage.BACKUP, "wifi transfer qr backup sync передача"),
                                        SearchSettingItem("Очистить кэш", "Освободить временные файлы без удаления плейлистов и настроек", "Резервное копирование", SettingsPage.BACKUP, "clear cache кэш временные"),

                                        SearchSettingItem("Telegram", "Официальный канал и чат поддержки", "О приложении", SettingsPage.ABOUT, "telegram support канал чат"),
                                        SearchSettingItem("GitHub", "Исходный код проекта OpenIPTV", "О приложении", SettingsPage.ABOUT, "github source код"),
                                        SearchSettingItem("Проверить обновления", "Загрузка и установка свежих выпусков KitTV", "О приложении", SettingsPage.ABOUT, "update check github version release обновления"),
                                        SearchSettingItem("Очистить данные приложения", "Сброс всех сохраненных плейлистов и EPG", "О приложении", SettingsPage.ABOUT, "reset clear data сброс удалить данные")
                                    )
                                }

                                val matchedItems = remember(q) {
                                    allSearchItems.filter { item ->
                                        item.title.lowercase().contains(q) ||
                                                item.subtitle.lowercase().contains(q) ||
                                                item.keywords.lowercase().contains(q) ||
                                                item.pageName.lowercase().contains(q)
                                    }
                                }

                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    item {
                                        Text(
                                            tr("Найдено результатов ({0}) для «{1}»", matchedItems.size, searchQuery),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(vertical = 4.dp)
                                        )
                                    }

                                    if (matchedItems.isEmpty()) {
                                        item {
                                            Text(
                                                tr("Ничего не найдено по вашему запросу."),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(vertical = 12.dp)
                                            )
                                        }
                                    } else {
                                        items(matchedItems, key = { it.title }) { item ->
                                            ActionItem(
                                                icon = when (item.targetPage) {
                                                    SettingsPage.PLAYLISTS -> Icons.Rounded.ListAlt
                                                    SettingsPage.APPEARANCE -> Icons.Rounded.Palette
                                                    SettingsPage.PLAYER -> Icons.Rounded.PlayCircle
                                                    SettingsPage.WHEEL -> Icons.Rounded.DirectionsCar
                                                    SettingsPage.CATEGORIES -> Icons.Rounded.Category
                                                    SettingsPage.NAVIGATION -> Icons.Rounded.Navigation
                                                    SettingsPage.BACKUP -> Icons.Rounded.Backup
                                                    SettingsPage.ABOUT -> Icons.Rounded.Info
                                                },
                                                title = tr(item.title),
                                                subtitle = "${tr(item.subtitle)} • ${tr(item.pageName)}",
                                                onClick = {
                                                    activePage = item.targetPage
                                                    viewModel.updateSetting("last_settings_page", item.targetPage.name)
                                                    searchQuery = ""
                                                    showSearch = false
                                                },
                                                shapeName = badgeShape,
                                                badgeColorName = badgeColor,
                                                rotationEnabled = iconRotationEnabled
                                            )
                                        }
                                    }
                                }
                            } else if (activePage == null) {
                                LazyColumn(
                                    state = mainListState,
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    item {
                                        val ready = playlists.any { it.enabled }
                                        HeroCard(
                                            ready = ready,
                                            title = if (ready) "Всё готово" else "Почти готово",
                                            subtitle = if (ready) "Отличная работа! Все службы настроены и готовы к работе."
                                            else "Настройте плейлисты или EPG для полноценной работы.",
                                            stats = listOf(
                                                "Плейлисты" to "${playlists.count { it.enabled }}",
                                                "EPG" to "${epgSources.count { it.enabled }}",
                                                tr("Версия") to "6.7",
                                                "Тема" to themeMode
                                            ),
                                            badgeShape = badgeShape,
                                            badgeColorName = badgeColor,
                                            rotationEnabled = iconRotationEnabled,
                                            uiStyle = uiStyle
                                        )
                                    }

                                    item {
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            tr("Категории настроек"),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 4.dp)
                                        )
                                    }

                                    items(SettingsPage.entries.toTypedArray()) { page ->
                                        CategoryTile(
                                            icon = page.icon,
                                            title = tr(page.title),
                                            subtitle = tr(page.subtitle),
                                            badgeCount = when (page) {
                                                SettingsPage.PLAYLISTS -> playlists.size
                                                SettingsPage.CATEGORIES -> categories.size
                                                else -> 0
                                            },
                                            onClick = {
                                                activePage = page
                                                viewModel.updateSetting("last_settings_page", page.name)
                                            },
                                            shapeName = badgeShape,
                                            badgeColorName = badgeColor,
                                            rotationEnabled = iconRotationEnabled,
                                            uiStyle = uiStyle
                                        )
                                    }
                                }
                            } else {
                                val page = activePage
                                if (page != null) {
                                    LazyColumn(
                                        modifier = Modifier.fillMaxSize(),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        when (page) {
                                            SettingsPage.PLAYLISTS -> {
                                                item {
                                                    SettingsSection(
                                                        title = "Плейлисты",
                                                        subtitle = "Управление списком IPTV провайдеров"
                                                    ) {
                                                        playlists.forEach { playlist ->
                                                            val displayUrl = if (hidePlaylistUrl || com.kraftplay.openiptv.model.isKitTvPlaylist(playlist.name, playlist.url, playlist.id)) "" else playlist.url
                                                            PlaylistCard(
                                                                name = playlist.name,
                                                                url = displayUrl,
                                                                selected = playlist.isSelected,
                                                                channelCount = playlist.channelCount,
                                                                enabled = playlist.enabled,
                                                                hasPassword = !playlist.password.isNullOrBlank(),
                                                                onSelect = {
                                                                    if (!playlist.enabled) {
                                                                        Toast.makeText(context, context.getString(R.string.playlist_disabled), Toast.LENGTH_SHORT).show()
                                                                    } else if (!playlist.password.isNullOrBlank()) {
                                                                        showPasswordPrompt = playlist
                                                                        inputPass = ""
                                                                        passError = false
                                                                    } else {
                                                                        viewModel.selectPlaylist(playlist.id)
                                                                    }
                                                                },
                                                                onRefresh = {
                                                                    viewModel.loadPlaylist(playlist.url)
                                                                    Toast.makeText(context, tr("Обновление плейлиста..."), Toast.LENGTH_SHORT).show()
                                                                },
                                                                onSettings = { editingPlaylist = playlist },
                                                                onDelete = { viewModel.deletePlaylist(playlist.id) },
                                                                badgeShape = badgeShape,
                                                                badgeColor = badgeColor,
                                                                iconRotationEnabled = iconRotationEnabled
                                                            )
                                                        }

                                                        Spacer(Modifier.height(4.dp))
                                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                            Button(
                                                                onClick = { showAddPlaylistDialog = true; tempName = ""; tempUrl = "" },
                                                                modifier = Modifier.weight(1f),
                                                                shape = RoundedCornerShape(20.dp)
                                                            ) {
                                                                Icon(Icons.Default.Add, contentDescription = null)
                                                                Spacer(Modifier.width(6.dp))
                                                                Text(tr("Добавить M3U"))
                                                            }
                                                            Button(
                                                                onClick = { showAddXtreamDialog = true; xtreamName = ""; xtreamServer = ""; xtreamUser = ""; xtreamPass = ""; xtreamOutput = "ts" },
                                                                modifier = Modifier.weight(1f),
                                                                shape = RoundedCornerShape(20.dp),
                                                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer)
                                                            ) {
                                                                Icon(Icons.Default.Dns, contentDescription = null)
                                                                Spacer(Modifier.width(6.dp))
                                                                Text(tr("Добавить Xtream"))
                                                            }
                                                            OutlinedButton(
                                                                onClick = { playlists.firstOrNull { it.isSelected && it.enabled }?.let { viewModel.loadPlaylist(it.url) } },
                                                                shape = RoundedCornerShape(20.dp)
                                                            ) {
                                                                Icon(Icons.Default.Refresh, contentDescription = null)
                                                            }
                                                        }

                                                        Spacer(Modifier.height(4.dp))
                                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                            OutlinedButton(
                                                                onClick = { showWifiDeviceTransfer = true },
                                                                modifier = Modifier.weight(1f),
                                                                shape = RoundedCornerShape(20.dp)
                                                            ) {
                                                                Icon(Icons.Default.Wifi, contentDescription = null)
                                                                Spacer(Modifier.width(6.dp))
                                                                Text(tr("Передача по Wi-Fi"))
                                                            }
                                                            OutlinedButton(
                                                                onClick = {
                                                                    if (playlistFilePicker != null) {
                                                                        runCatching { playlistFilePicker.launch(arrayOf("*/*")) }
                                                                    }
                                                                },
                                                                modifier = Modifier.weight(1f),
                                                                shape = RoundedCornerShape(20.dp)
                                                            ) {
                                                                Icon(Icons.Default.Upload, contentDescription = null)
                                                                Spacer(Modifier.width(6.dp))
                                                                Text(tr("Импорт из файла"))
                                                            }
                                                        }
                                                    }
                                                }

                                                item {
                                                    val formattedEpgStatus = when {
                                                        epgStatus == "LOADING" -> context.getString(R.string.epg_loading_status)
                                                        epgStatus == "CLEARING" -> context.getString(R.string.epg_clearing)
                                                        epgStatus == "CLEARED" -> context.getString(R.string.epg_cleared)
                                                        epgStatus == "EPG_UPDATED" -> context.getString(R.string.epg_updated)
                                                        epgStatus.startsWith("LOADED:") -> {
                                                            val parts = epgStatus.split(":")
                                                            val count = parts.getOrNull(1)?.toIntOrNull() ?: 0
                                                            val pct = parts.getOrNull(2) ?: "100%"
                                                            context.getString(R.string.epg_programs_loaded, count, pct)
                                                        }
                                                        else -> epgStatus
                                                    }

                                                    SettingsSection(
                                                        title = "Источники EPG (Телепрограмма)",
                                                        subtitle = formattedEpgStatus.ifBlank { "Синхронизация программ телепередач" }
                                                    ) {
                                                        epgSources.forEach { source ->
                                                            EpgCard(
                                                                name = source.name,
                                                                url = source.url,
                                                                enabled = source.enabled,
                                                                hasPassword = !source.password.isNullOrBlank(),
                                                                onRefresh = {
                                                                    viewModel.refreshAllEpg(force = true)
                                                                    Toast.makeText(context, tr("Обновление EPG..."), Toast.LENGTH_SHORT).show()
                                                                },
                                                                onSettings = { editingEpgSource = source },
                                                                onDelete = { viewModel.deleteEpgSource(source.id) },
                                                                badgeShape = badgeShape,
                                                                badgeColor = badgeColor,
                                                                iconRotationEnabled = iconRotationEnabled
                                                            )
                                                        }

                                                        ChoiceItem(
                                                            icon = Icons.Rounded.Update,
                                                            title = "Автообновление EPG",
                                                            subtitle = "Периодичность проверки телепрограммы",
                                                            options = listOf(
                                                                "On launch" to "При запуске",
                                                                "12 hours" to "Каждые 12 часов",
                                                                "24 hours" to "Каждые 24 часа",
                                                                "2 days" to "Каждые 2 дня",
                                                                "3 days" to "Каждые 3 дня",
                                                                "Off" to "Выключено"
                                                            ),
                                                            selected = epgUpdateInterval,
                                                            onSelect = { viewModel.updateSetting("epg_update_interval", it) },
                                                            shapeName = badgeShape,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        val epgOffsetVal by viewModel.epgTimeOffsetHours.collectAsState()
                                                        ChoiceItem(
                                                            icon = Icons.Rounded.Schedule,
                                                            title = "Смещение времени EPG (Часы)",
                                                            subtitle = "Корректировка времени телепрограммы (+/- часы)",
                                                            options = listOf(
                                                                "-6" to "-6 ч",
                                                                "-3" to "-3 ч",
                                                                "-2" to "-2 ч",
                                                                "-1" to "-1 ч",
                                                                "0" to "0 ч (Авто)",
                                                                "1" to "+1 ч",
                                                                "2" to "+2 ч",
                                                                "3" to "+3 ч",
                                                                "6" to "+6 ч"
                                                            ),
                                                            selected = epgOffsetVal.toString(),
                                                            onSelect = { viewModel.updateSetting("epg_time_offset_hours", it.toIntOrNull() ?: 0) },
                                                            shapeName = badgeShape,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        Spacer(Modifier.height(4.dp))
                                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                            Button(
                                                                onClick = { showAddEpgDialog = true; tempName = ""; tempUrl = "" },
                                                                modifier = Modifier.weight(1f),
                                                                shape = RoundedCornerShape(20.dp)
                                                            ) {
                                                                Icon(Icons.Default.Add, contentDescription = null)
                                                                Spacer(Modifier.width(6.dp))
                                                                Text(tr("Добавить EPG"))
                                                            }
                                                            OutlinedButton(
                                                                onClick = { viewModel.refreshAllEpg(force = true) },
                                                                shape = RoundedCornerShape(20.dp),
                                                                enabled = !isEpgLoading
                                                            ) {
                                                                Icon(Icons.Default.Refresh, contentDescription = null)
                                                            }
                                                        }

                                                        Spacer(Modifier.height(4.dp))
                                                        val sizeText = String.format(java.util.Locale.US, "%.1f MB", epgDbSize)
                                                        OutlinedButton(
                                                            onClick = { viewModel.clearAllEpg() },
                                                            modifier = Modifier.fillMaxWidth(),
                                                            shape = RoundedCornerShape(20.dp),
                                                            colors = ButtonDefaults.outlinedButtonColors(
                                                                contentColor = MaterialTheme.colorScheme.error
                                                            )
                                                        ) {
                                                            Icon(Icons.Default.Delete, contentDescription = null)
                                                            Spacer(Modifier.width(6.dp))
                                                            Text(tr("Очистить EPG кэш ({0})", sizeText))
                                                        }
                                                    }
                                                }
                                            }

                                            SettingsPage.APPEARANCE -> {
                                                item {
                                                    SettingsSection(title = "Язык и дизайн") {
                                                        ChoiceItem(
                                                            icon = Icons.Rounded.Language,
                                                            title = "Язык приложения",
                                                            subtitle = "Выберите язык отображения интерфейса",
                                                            options = listOf(
                                                                "system" to "Как в системе",
                                                                "ru" to "Русский",
                                                                "en" to "English"
                                                            ),
                                                            selected = language,
                                                            onSelect = { viewModel.updateSetting("language", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled,
                                                            uiStyle = uiStyle
                                                        )

                                                        ChoiceItem(
                                                            icon = Icons.Rounded.Style,
                                                            title = "Стиль UI",
                                                            subtitle = "Оформление поверхностей и карточек",
                                                            options = listOf(
                                                                "Material3" to "Material You 3",
                                                                "LiquidGlass" to "Liquid Glass"
                                                            ),
                                                            selected = uiStyle,
                                                            onSelect = { viewModel.updateSetting("ui_style", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled,
                                                            uiStyle = uiStyle
                                                        )

                                                        if (uiStyle == "LiquidGlass") {
                                                            ChoiceItem(
                                                                icon = Icons.Rounded.BlurOn,
                                                                title = tr("Тип жидкого стекла"),
                                                                subtitle = tr("Профиль преломления и кромки стекла"),
                                                                options = listOf(
                                                                    "Soft" to tr("Мягкое"),
                                                                    "Round" to tr("Круглое"),
                                                                    "Drop" to tr("Капля"),
                                                                    "Lip" to tr("Бортик")
                                                                ),
                                                                selected = liquidGlassType,
                                                                onSelect = { viewModel.updateSetting("liquid_glass_type", it) },
                                                                shapeName = badgeShape,
                                                                badgeColorName = badgeColor,
                                                                rotationEnabled = iconRotationEnabled,
                                                                uiStyle = uiStyle
                                                            )
                                                            ChoiceItem(
                                                                icon = Icons.Rounded.AutoAwesome,
                                                                title = tr("Края жидкого стекла"),
                                                                subtitle = tr("Эффект кромки: блеск скраю или вывернутые края"),
                                                                options = listOf(
                                                                    "Shine" to tr("Блеск скраю"),
                                                                    "Curved" to tr("Края выворачиваются")
                                                                ),
                                                                selected = liquidGlassEdgeMode,
                                                                onSelect = { viewModel.updateSetting("liquid_glass_edge_mode", it) },
                                                                shapeName = badgeShape,
                                                                badgeColorName = badgeColor,
                                                                rotationEnabled = iconRotationEnabled,
                                                                uiStyle = uiStyle
                                                            )
                                                        }

                                                        ChoiceItem(
                                                            icon = Icons.Rounded.Category,
                                                            title = "Форма значков Material You 3",
                                                            subtitle = "Форма фонового геометрического значка рядом с названием",
                                                            options = listOf(
                                                                "Cookie" to "Печенька",
                                                                "Clover" to "Клевер",
                                                                "Burst" to "Вспышка",
                                                                "Scallop" to "Волна",
                                                                "Sunny" to "Солнце",
                                                                "Star" to "Звезда",
                                                                "Pill" to "Капсула",
                                                                "Teardrop" to "Капля",
                                                                "Pentagon" to "Пятиугольник",
                                                                "Hexagon" to "Шестиугольник",
                                                                "Octagon" to "Восьмиугольник",
                                                                "Circle" to "Круг",
                                                                "Square" to "Квадрат",
                                                                "Diamond" to "Ромб"
                                                            ),
                                                            selected = badgeShape,
                                                            onSelect = { viewModel.updateSetting("badge_shape", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ChoiceItem(
                                                            icon = Icons.Rounded.Palette,
                                                            title = "Тема",
                                                            subtitle = "Цветовая палитра приложения",
                                                            options = listOf(
                                                                "Light" to "Светлая",
                                                                "Dark" to "Тёмная",
                                                                "AMOLED" to "AMOLED",
                                                                "Halloween" to "Хеллоуин",
                                                                "Winter" to "Зима"
                                                            ),
                                                            selected = themeMode,
                                                            onSelect = { viewModel.updateSetting("theme_mode", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ChoiceItem(
                                                            icon = Icons.Rounded.ColorLens,
                                                            title = "Цвет акцента",
                                                            subtitle = "Основной акцентный цвет кнопок и переключателей",
                                                            options = listOf(
                                                                "Blue" to "Синий",
                                                                "Green" to "Зеленый",
                                                                "Red" to "Красный",
                                                                "Purple" to "Фиолетовый",
                                                                "Orange" to "Оранжевый",
                                                                "Pink" to "Розовый",
                                                                "Cyan" to "Бирюзовый"
                                                            ),
                                                            selected = accentColor,
                                                            onSelect = { viewModel.updateSetting("accent_color", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ChoiceItem(
                                                            icon = Icons.Rounded.Palette,
                                                            title = "Цвет панелей и карточек",
                                                            subtitle = "Фоновый оттенок информационных карточек и диалогов",
                                                            options = listOf(
                                                                "Auto" to "Авто",
                                                                "Dark Blue" to "Синий",
                                                                "Graphite" to "Графит",
                                                                "Deep Purple" to "Фиолетовый",
                                                                "Midnight" to "Полуночный",
                                                                "Emerald" to "Изумрудный"
                                                            ),
                                                            selected = panelColor,
                                                            onSelect = { viewModel.updateSetting("panel_color", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ChoiceItem(
                                                            icon = Icons.Rounded.Badge,
                                                            title = "Цвет бейджиков",
                                                            subtitle = "Оттенок крутящихся значков и иконок разделов",
                                                            options = listOf(
                                                                "Purple" to "Фиолетовый",
                                                                "Cyan" to "Бирюзовый",
                                                                "Gold" to "Золотой",
                                                                "Lime" to "Лаймовый",
                                                                "Orange" to "Оранжевый",
                                                                "Pink" to "Розовый",
                                                                "Red" to "Красный",
                                                                "Blue" to "Синий",
                                                                "Green" to "Зеленый"
                                                            ),
                                                            selected = badgeColor,
                                                            onSelect = { viewModel.updateSetting("badge_color", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )
                                                    }
                                                }

                                                item {
                                                    SettingsSection(title = "Анимация и эффекты Material You 3") {
                                                        ToggleItem(
                                                            icon = Icons.Rounded.ChangeCircle,
                                                            title = "Анимация поворота значков",
                                                            subtitle = "Красивое вращение геометрических значков при нажатии",
                                                            checked = iconRotationEnabled,
                                                            onCheckedChange = { viewModel.updateSetting("icon_rotation_enabled", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ToggleItem(
                                                            icon = Icons.Rounded.AutoAwesome,
                                                            title = "Подсветка фокуса карточек",
                                                            subtitle = "Светящийся контур при нажатии или фокусе",
                                                            checked = expressiveGlow,
                                                            onCheckedChange = { viewModel.updateSetting("expressive_glow", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ToggleItem(
                                                            icon = Icons.Rounded.BlurOn,
                                                            title = tr("Размытие при движении (Motion Blur)"),
                                                            subtitle = tr("Кинематографичный эффект размытия элементов при динамичной прокрутке"),
                                                            checked = motionBlur,
                                                            onCheckedChange = { viewModel.updateSetting("motion_blur", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ToggleItem(
                                                            icon = Icons.Rounded.BlurOn,
                                                            title = "Анимированный фоновый свет",
                                                            subtitle = "Плавающие мягкие градиентные фигуры на фоне",
                                                            checked = ambientCanvas,
                                                            onCheckedChange = { viewModel.updateSetting("ambient_canvas", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ToggleItem(
                                                            icon = Icons.Rounded.Wallpaper,
                                                            title = "Разный фон из интернета",
                                                            subtitle = "Показывать картинки из интернета вместо кружочков на фоне",
                                                            checked = internetBgEnabled,
                                                            onCheckedChange = { viewModel.updateSetting("internet_bg_enabled", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        if (internetBgEnabled) {
                                                            ChoiceItem(
                                                                icon = Icons.Rounded.Timer,
                                                                title = "Интервал смены фона",
                                                                subtitle = "Как часто менять фоновую картинку",
                                                                options = listOf(
                                                                    "0" to "Не менять",
                                                                    "10" to "10 сек",
                                                                    "30" to "30 сек",
                                                                    "60" to "1 мин",
                                                                    "300" to "5 мин"
                                                                ),
                                                                selected = internetBgIntervalSec.toString(),
                                                                onSelect = { viewModel.updateSetting("internet_bg_interval_sec", it.toIntOrNull() ?: 30) },
                                                                shapeName = badgeShape,
                                                                badgeColorName = badgeColor,
                                                                rotationEnabled = iconRotationEnabled
                                                            )

                                                            ToggleItem(
                                                                icon = Icons.Rounded.DarkMode,
                                                                title = "Затемнять задний фон",
                                                                subtitle = "Накладывать тёмную вуаль поверх фоновой картинки",
                                                                checked = internetBgDimEnabled,
                                                                onCheckedChange = { viewModel.updateSetting("internet_bg_dim_enabled", it) },
                                                                shapeName = badgeShape,
                                                                badgeColorName = badgeColor,
                                                                rotationEnabled = iconRotationEnabled
                                                            )

                                                            if (internetBgDimEnabled) {
                                                                SliderItem(
                                                                    icon = Icons.Rounded.Brightness6,
                                                                    title = "Степень затемнения",
                                                                    value = internetBgDimPercent.toFloat(),
                                                                    range = 10f..85f,
                                                                    format = { "${it.toInt()}%" },
                                                                    onCommit = { viewModel.updateSetting("internet_bg_dim_percent", it.toInt()) },
                                                                    shapeName = badgeShape,
                                                                    badgeColorName = badgeColor,
                                                                    rotationEnabled = iconRotationEnabled
                                                                )
                                                            }
                                                        }

                                                        SliderItem(
                                                            icon = Icons.Rounded.RoundedCorner,
                                                            title = "Закругление карточек",
                                                            value = cardCornerRadius.toFloat(),
                                                            range = 0f..32f,
                                                            format = { "${it.toInt()} dp" },
                                                            onCommit = { viewModel.updateSetting("card_corner_radius", it.toInt()) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        SliderItem(
                                                            icon = Icons.Rounded.TouchApp,
                                                            title = "Сила отклика нажатия (Scale)",
                                                            value = springScale,
                                                            range = 1.00f..1.15f,
                                                            format = { String.format(Locale.US, "%.2fx", it) },
                                                            onCommit = { viewModel.updateSetting("spring_scale", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ChoiceItem(
                                                            icon = Icons.Rounded.LinearScale,
                                                            title = "Стиль прогресса EPG",
                                                            subtitle = "Внешний вид полосы текущей передачи",
                                                            options = listOf(
                                                                "Wavy" to "Волнистый",
                                                                "Glow" to "Светящийся",
                                                                "Solid" to "Сплошной"
                                                            ),
                                                            selected = epgProgressStyle,
                                                            onSelect = { viewModel.updateSetting("epg_progress_style", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ChoiceItem(
                                                            icon = Icons.Rounded.Layers,
                                                            title = "Стиль стекла плеера",
                                                            subtitle = "Оформление инфопанели при просмотре",
                                                            options = listOf(
                                                                "Dark Glass" to "Тёмное стекло",
                                                                "OLED Black" to "AMOLED Черный",
                                                                "Transparent" to "Прозрачный"
                                                            ),
                                                            selected = playerGlassTint,
                                                            onSelect = { viewModel.updateSetting("player_glass_tint", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )
                                                    }
                                                }

                                                item {
                                                    SettingsSection(title = "Списки и шрифты") {
                                                        ChoiceItem(
                                                            icon = Icons.Rounded.GridView,
                                                            title = "Размер элементов списка",
                                                            subtitle = "Вариант отображения карточек каналов",
                                                            options = listOf(
                                                                "Standard" to tr("По умолчанию"),
                                                                "SimpleList" to "Простой список",
                                                                "CompactList" to "Компактный",
                                                                "SideBySide" to "Рядом",
                                                                "LargeCards" to "Большие карточки",
                                                                "Medium4" to tr("Небольшие (4 в ряд)"),
                                                                "Small5" to tr("Маленькие (5 в ряд)"),
                                                                "Tiny6" to tr("Очень маленькие (6 в ряд)")
                                                            ),
                                                            selected = listSize,
                                                            onSelect = { viewModel.updateSetting("list_size", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        SliderItem(
                                                            icon = Icons.Rounded.FormatSize,
                                                            title = "Размер шрифта",
                                                            value = fontSize,
                                                            range = 10f..24f,
                                                            format = { "${it.toInt()} sp" },
                                                            onCommit = { viewModel.updateSetting("font_size", it.toInt()) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ToggleItem(
                                                            icon = Icons.Rounded.FormatListNumbered,
                                                            title = "Показывать номера каналов",
                                                            subtitle = "Отображать порядковые номера каналов в списке",
                                                            checked = showChannelNumbers,
                                                            onCheckedChange = { viewModel.updateSetting("show_channel_numbers", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ToggleItem(
                                                            icon = Icons.Rounded.Schedule,
                                                            title = "Показывать часы поверх видео",
                                                            subtitle = "Постоянные часы поверх плеера (не влияет на остальные часы)",
                                                            checked = showClock,
                                                            onCheckedChange = { viewModel.updateSetting("show_clock", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ToggleItem(
                                                            icon = Icons.Rounded.Timer,
                                                            title = "Показывать секунды в часах",
                                                            subtitle = "Отображать время с секундами (ЧЧ:ММ:СС) везде",
                                                            checked = clockShowSeconds,
                                                            onCheckedChange = { viewModel.updateSetting("clock_show_seconds", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        if (showClock) {
                                                            ToggleItem(
                                                                icon = Icons.Rounded.Opacity,
                                                                title = "Прозрачный фон часов",
                                                                subtitle = "Убрать подложку у часов поверх видео в плеере",
                                                                checked = clockTransparentBg,
                                                                onCheckedChange = { viewModel.updateSetting("clock_transparent_bg", it) },
                                                                shapeName = badgeShape,
                                                                badgeColorName = badgeColor,
                                                                rotationEnabled = iconRotationEnabled
                                                            )

                                                            ChoiceItem(
                                                                icon = Icons.Rounded.Place,
                                                                title = "Положение часов",
                                                                subtitle = "Угол экрана для индикатора времени",
                                                                options = listOf(
                                                                    "Top left" to "Сверху слева",
                                                                    "Top right" to "Сверху справа",
                                                                    "Bottom left" to "Снизу слева",
                                                                    "Bottom right" to "Снизу справа"
                                                                ),
                                                                selected = clockPosition,
                                                                onSelect = { viewModel.updateSetting("clock_position", it) },
                                                                shapeName = badgeShape,
                                                                badgeColorName = badgeColor,
                                                                rotationEnabled = iconRotationEnabled
                                                            )
                                                        }

                                                        ChoiceItem(
                                                            icon = Icons.Rounded.ViewDay,
                                                            title = "Расположение панели управления",
                                                            subtitle = "Положение панели с названием, плейлистами и кнопками",
                                                            options = listOf(
                                                                "Top" to "Вверху",
                                                                "Bottom" to "Внизу",
                                                                "Left" to "Слева",
                                                                "Right" to "Справа"
                                                            ),
                                                            selected = topBarPosition,
                                                            onSelect = { viewModel.updateSetting("top_bar_position", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ActionItem(
                                                            icon = Icons.Rounded.Code,
                                                            title = "Своя тема (JSON)",
                                                            subtitle = "Настройка пользовательской темы JSON",
                                                            onClick = { customJsonText = customThemeJson; showCustomUiDialog = true },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )
                                                    }
                                                }
                                            }

                                            SettingsPage.PLAYER -> {
                                                item {
                                                    SettingsSection(title = "Воспроизведение и декодирование") {
                                                        ChoiceItem(
                                                            icon = Icons.Rounded.AspectRatio,
                                                            title = "Соотношение сторон",
                                                            subtitle = "Масштабирование видео на экране",
                                                            options = listOf(
                                                                "Fit" to "По размеру",
                                                                "Fill" to "Заполнить",
                                                                "16:9" to "16:9",
                                                                "4:3" to "4:3"
                                                            ),
                                                            selected = aspectRatioMode,
                                                            onSelect = { viewModel.updateSetting("aspect_ratio_mode", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ChoiceItem(
                                                            icon = Icons.Rounded.Hardware,
                                                            title = "Аппаратный декодер",
                                                            subtitle = "Настройка декодирования видеопотока",
                                                            options = listOf(
                                                                "Auto" to "Авто",
                                                                "HW" to "Аппаратный (HW)",
                                                                "SW" to "Программный (SW)"
                                                            ),
                                                            selected = hardwareDecoder,
                                                            onSelect = { viewModel.updateSetting("hardware_decoder", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ToggleItem(
                                                            icon = Icons.Rounded.AltRoute,
                                                            title = "Автопереключение на резервные зеркала",
                                                            subtitle = "При сбое видеопотока автоматически искать рабочее зеркало в других плейлистах",
                                                            checked = autoFallbackStreams,
                                                            onCheckedChange = { viewModel.updateSetting("auto_fallback_streams", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ChoiceItem(
                                                            icon = Icons.Rounded.Speed,
                                                            title = "Буферизация",
                                                            subtitle = "Размер сетевого буфера для стабильности потока",
                                                            options = listOf(
                                                                "Low" to "Низкая",
                                                                "Standard" to "Стандартная",
                                                                "High" to "Высокая"
                                                            ),
                                                            selected = bufferingLevel,
                                                            onSelect = { viewModel.updateSetting("buffering_level", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        val audioMiniPlayerEnabledVal by viewModel.audioMiniPlayerEnabled.collectAsState()
                                                        ToggleItem(
                                                            icon = Icons.Rounded.Radio,
                                                            title = tr("Аудио мини-плеер вверху экрана"),
                                                            subtitle = tr("Компактный плеер для радио и аудио-каналов выше папок без открытия канала"),
                                                            checked = audioMiniPlayerEnabledVal,
                                                            onCheckedChange = { viewModel.updateSetting("audio_mini_player_enabled", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        val enableChannelPreviewVal by viewModel.enableChannelPreview.collectAsState()
                                                        ToggleItem(
                                                            icon = Icons.Rounded.Tv,
                                                            title = "Предпросмотр канала при наведении фокуса",
                                                            subtitle = "Показывать мини-плеер и телепрограмму справа при наведении фокуса на канал",
                                                            checked = enableChannelPreviewVal,
                                                            onCheckedChange = { viewModel.updateSetting("enable_channel_preview", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        if (enableChannelPreviewVal) {
                                                            val enablePreviewAudioVal by viewModel.enablePreviewAudio.collectAsState()
                                                            ToggleItem(
                                                                icon = if (enablePreviewAudioVal) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                                                                title = "Звук в предпросмотре",
                                                                subtitle = "Воспроизводить звук телепередачи при предпросмотре канала",
                                                                checked = enablePreviewAudioVal,
                                                                onCheckedChange = { viewModel.updateSetting("enable_preview_audio", it) },
                                                                shapeName = badgeShape,
                                                                badgeColorName = badgeColor,
                                                                rotationEnabled = iconRotationEnabled
                                                            )
                                                        }

                                                        ChoiceItem(
                                                            icon = Icons.Rounded.Timer,
                                                            title = "Таймер сна",
                                                            subtitle = "Автоматическое выключение плеера по таймеру",
                                                            options = listOf(
                                                                "0" to "Выключено",
                                                                "15" to "15 мин",
                                                                "30" to "30 мин",
                                                                "60" to "60 мин"
                                                            ),
                                                            selected = sleepMinutes.toString(),
                                                            onSelect = { viewModel.sleepTimer.value = it.toIntOrNull() ?: 0 },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )
                                                    }
                                                }

                                                item {
                                                    SettingsSection(title = "Параметры инфопанели") {
                                                        ToggleItem(
                                                            icon = Icons.Rounded.Dns,
                                                            title = "Показывать источник",
                                                            subtitle = "Имя плейлиста или имя сервера в строке информации",
                                                            checked = showSource,
                                                            onCheckedChange = { viewModel.updateSetting("show_source", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ToggleItem(
                                                            icon = Icons.Rounded.HighQuality,
                                                            title = "Показывать разрешение",
                                                            subtitle = "Разрешение видеопотока",
                                                            checked = showResolution,
                                                            onCheckedChange = { viewModel.updateSetting("show_resolution", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ToggleItem(
                                                            icon = Icons.Rounded.SlowMotionVideo,
                                                            title = "Показывать FPS",
                                                            subtitle = "Частота кадров в секунду",
                                                            checked = showFps,
                                                            onCheckedChange = { viewModel.updateSetting("show_fps", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ToggleItem(
                                                            icon = Icons.Rounded.MovieFilter,
                                                            title = "Показывать кодеки",
                                                            subtitle = "Тип видео и аудио кодека в плеере",
                                                            checked = showCodecs,
                                                            onCheckedChange = { viewModel.updateSetting("show_codecs", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ToggleItem(
                                                            icon = Icons.Rounded.GraphicEq,
                                                            title = "Показывать битрейт",
                                                            subtitle = "Битрейт потока в килобитах",
                                                            checked = showBitrate,
                                                            onCheckedChange = { viewModel.updateSetting("show_bitrate", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ChoiceItem(
                                                            icon = Icons.Rounded.DisplaySettings,
                                                            title = "Формат разрешения",
                                                            subtitle = "Отображение качества в пикселях или метках",
                                                            options = listOf(
                                                                "Dimensions" to "Размерность (1920x1080)",
                                                                "Labels" to "Метка (FHD, 4K)"
                                                            ),
                                                            selected = resFormat,
                                                            onSelect = { viewModel.updateSetting("resolution_format", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ToggleItem(
                                                            icon = Icons.Rounded.PlayArrow,
                                                            title = "Автозапуск последнего канала",
                                                            subtitle = "Запускать воспроизведение при открытии приложения",
                                                            checked = autoStartLast,
                                                            onCheckedChange = { viewModel.updateSetting("auto_start_last", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ToggleItem(
                                                            icon = Icons.Rounded.ScreenRotation,
                                                            title = "Принудительный ландшафт",
                                                            subtitle = "Фиксирует альбомный режим в плеере",
                                                            checked = forceLandscape,
                                                            onCheckedChange = { viewModel.updateSetting("force_landscape", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ToggleItem(
                                                            icon = Icons.Rounded.PictureInPicture,
                                                            title = "Фоновое воспроизведение",
                                                            subtitle = "Продолжать воспроизведение при сворачивании (PiP)",
                                                            checked = backgroundPlayback,
                                                            onCheckedChange = { viewModel.updateSetting("background_playback", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )
                                                    }
                                                }

                                                item {
                                                    SettingsSection(title = "Кнопки и элементы в плеере") {
                                                        ToggleItem(
                                                            icon = Icons.Rounded.Audiotrack,
                                                            title = "Кнопка аудиодорожек и субтитров",
                                                            subtitle = "Показывать кнопки аудиодорожек и субтитров в плеере",
                                                            checked = showPlayerTracksButton,
                                                            onCheckedChange = { viewModel.updateSetting("show_player_tracks_button", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ToggleItem(
                                                            icon = Icons.Rounded.Speed,
                                                            title = "Кнопка скорости",
                                                            subtitle = "Показывать кнопку выбора скорости воспроизведения",
                                                            checked = showPlayerSpeedButton,
                                                            onCheckedChange = { viewModel.updateSetting("show_player_speed_button", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ToggleItem(
                                                            icon = Icons.Rounded.PictureInPictureAlt,
                                                            title = "Кнопка «В окне» (PiP)",
                                                            subtitle = "Показывать кнопку режима картинка-в-картинке",
                                                            checked = showPlayerPipButton,
                                                            onCheckedChange = { viewModel.updateSetting("show_player_pip_button", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ToggleItem(
                                                            icon = Icons.Rounded.AspectRatio,
                                                            title = "Кнопка изменения картинки",
                                                            subtitle = "Показывать кнопку смены соотношения сторон",
                                                            checked = showPlayerAspectButton,
                                                            onCheckedChange = { viewModel.updateSetting("show_player_aspect_button", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ToggleItem(
                                                            icon = Icons.Rounded.PushPin,
                                                            title = "Кнопка «Закрепить»",
                                                            subtitle = "Показывать кнопку закрепления канала",
                                                            checked = showPlayerPinButton,
                                                            onCheckedChange = { viewModel.updateSetting("show_player_pin_button", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ToggleItem(
                                                            icon = Icons.Rounded.Favorite,
                                                            title = "Кнопка «Избранное»",
                                                            subtitle = "Показывать кнопку лайка / избранного",
                                                            checked = showPlayerFavoriteButton,
                                                            onCheckedChange = { viewModel.updateSetting("show_player_favorite_button", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ToggleItem(
                                                            icon = Icons.Rounded.SkipNext,
                                                            title = "Кнопки пред./след. канал",
                                                            subtitle = "Показывать кнопки переключения на предыдущий и следующий канал",
                                                            checked = showPlayerPrevNextButtons,
                                                            onCheckedChange = { viewModel.updateSetting("show_player_prev_next_buttons", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ToggleItem(
                                                            icon = Icons.Rounded.History,
                                                            title = "Кнопка «Архив передач»",
                                                            subtitle = "Показывать кнопку открытия архива и программы передач",
                                                            checked = showPlayerArchiveButton,
                                                            onCheckedChange = { viewModel.updateSetting("show_player_archive_button", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ToggleItem(
                                                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                                                            title = "Кнопка «Назад»",
                                                            subtitle = "Показывать кнопку возврата из плеера",
                                                            checked = showPlayerBackButton,
                                                            onCheckedChange = { viewModel.updateSetting("show_player_back_button", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ToggleItem(
                                                            icon = Icons.Rounded.RecentActors,
                                                            title = "Недавние каналы сверху",
                                                            subtitle = "Показывать ленту ранее просмотренных каналов вверху плеера",
                                                            checked = showPlayerRecentChannels,
                                                            onCheckedChange = { viewModel.updateSetting("show_player_recent_channels", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )
                                                    }
                                                }
                                            }

                                            SettingsPage.WHEEL -> {
                                                item {
                                                    val bypassStatus = remember(context) {
                                                        val lsposedActive = LSPosedStatus.isModuleActive()
                                                        val installerPkg = runCatching {
                                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                                                context.packageManager.getInstallSourceInfo(context.packageName).installingPackageName
                                                            } else {
                                                                @Suppress("DEPRECATION")
                                                                context.packageManager.getInstallerPackageName(context.packageName)
                                                            }
                                                        }.getOrNull().orEmpty().lowercase(Locale.ROOT)
                                                        val isKnownAutoInstaller = installerPkg.contains("kinginstaller") ||
                                                            installerPkg.contains("aaad") ||
                                                            installerPkg.contains("aaease") ||
                                                            installerPkg.contains("aastore") ||
                                                            installerPkg.contains("vending")
                                                        when {
                                                            lsposedActive -> Triple(
                                                                tr("Обход Android Auto успешен"),
                                                                tr("Активирован через LSPosed модуль"),
                                                                true
                                                            )
                                                            isKnownAutoInstaller -> Triple(
                                                                tr("Обход Android Auto успешен"),
                                                                tr("Установлено через KingInstaller или совместимый установщик"),
                                                                true
                                                            )
                                                            else -> Triple(
                                                                tr("Обход Android Auto не активен"),
                                                                tr("Включите модуль в LSPosed или установите приложение через KingInstaller"),
                                                                false
                                                            )
                                                        }
                                                    }
                                                    SettingsSection(title = tr("Статус Android Auto")) {
                                                        ActionItem(
                                                            icon = if (bypassStatus.third) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                                                            title = bypassStatus.first,
                                                            subtitle = bypassStatus.second,
                                                            onClick = {},
                                                            shapeName = badgeShape,
                                                            badgeColorName = if (bypassStatus.third) "Green" else "Orange",
                                                            rotationEnabled = iconRotationEnabled
                                                        )
                                                    }
                                                }

                                                item {
                                                    SettingsSection(title = tr("Кнопки управления на руле")) {
                                                        ChoiceItem(
                                                            icon = Icons.Rounded.SkipNext,
                                                            title = tr("Кнопка «Следующий трек»"),
                                                            subtitle = tr("Действие при нажатии кнопки «Следующий» на руле"),
                                                            options = listOf(
                                                                "NextChannel" to tr("Следующий канал"),
                                                                "Skip10" to tr("Вперёд на 10 сек"),
                                                                "Skip30" to tr("Вперёд на 30 сек"),
                                                                "Skip60" to tr("Вперёд на 1 мин")
                                                            ),
                                                            selected = wheelNextAction,
                                                            onSelect = { viewModel.updateSetting("wheel_next_action", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ChoiceItem(
                                                            icon = Icons.Rounded.SkipPrevious,
                                                            title = tr("Кнопка «Предыдущий трек»"),
                                                            subtitle = tr("Действие при нажатии кнопки «Предыдущий» на руле"),
                                                            options = listOf(
                                                                "PrevChannel" to tr("Предыдущий канал"),
                                                                "Rewind10" to tr("Назад на 10 сек"),
                                                                "Rewind30" to tr("Назад на 30 сек"),
                                                                "Rewind60" to tr("Назад на 1 мин")
                                                            ),
                                                            selected = wheelPrevAction,
                                                            onSelect = { viewModel.updateSetting("wheel_prev_action", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ChoiceItem(
                                                            icon = Icons.Rounded.KeyboardArrowUp,
                                                            title = tr("Кнопка «Канал вверх»"),
                                                            subtitle = tr("Действие при переключении каналов вверх на руле"),
                                                            options = listOf(
                                                                "NextChannel" to tr("Следующий канал"),
                                                                "PrevChannel" to tr("Предыдущий канал"),
                                                                "Skip10" to tr("Вперёд на 10 сек")
                                                            ),
                                                            selected = wheelChannelUpAction,
                                                            onSelect = { viewModel.updateSetting("wheel_channel_up_action", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ChoiceItem(
                                                            icon = Icons.Rounded.KeyboardArrowDown,
                                                            title = tr("Кнопка «Канал вниз»"),
                                                            subtitle = tr("Действие при переключении каналов вниз на руле"),
                                                            options = listOf(
                                                                "PrevChannel" to tr("Предыдущий канал"),
                                                                "NextChannel" to tr("Следующий канал"),
                                                                "Rewind10" to tr("Назад на 10 сек")
                                                            ),
                                                            selected = wheelChannelDownAction,
                                                            onSelect = { viewModel.updateSetting("wheel_channel_down_action", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ChoiceItem(
                                                            icon = Icons.Rounded.PlayArrow,
                                                            title = tr("Кнопка «Пауза / Плей»"),
                                                            subtitle = tr("Действие при нажатии кнопки «Пауза / Плей» на руле"),
                                                            options = listOf(
                                                                "PlayPause" to tr("Воспроизведение / Пауза"),
                                                                "Mute" to tr("Вкл / Выкл звук"),
                                                                "Reload" to tr("Перезапустить поток")
                                                            ),
                                                            selected = wheelPlayPauseAction,
                                                            onSelect = { viewModel.updateSetting("wheel_play_pause_action", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )
                                                    }
                                                }

                                                item {
                                                    SettingsSection(title = "Параметры работы в авто") {
                                                        val isCompanionInstalled = remember { com.kraftplay.openiptv.auto.CompanionInstaller.isCompanionInstalled(context) }
                                                        ActionItem(
                                                            icon = Icons.Rounded.GetApp,
                                                            title = tr("Установить OpenCompanion (APK)"),
                                                            subtitle = if (isCompanionInstalled) tr("OpenCompanion установлен (автономное приложение)") else tr("Нажмите, чтобы установить отдельное приложение OpenCompanion для 100% отображения во весь экран без рамок AA"),
                                                            onClick = {
                                                                if (!com.kraftplay.openiptv.auto.CompanionInstaller.canInstallApks(context)) {
                                                                    Toast.makeText(context, tr("Разрешите установку из неизвестных источников"), Toast.LENGTH_LONG).show()
                                                                    com.kraftplay.openiptv.auto.CompanionInstaller.openUnknownSourcesSettings(context)
                                                                } else {
                                                                    Toast.makeText(context, tr("Запуск установки OpenCompanion..."), Toast.LENGTH_SHORT).show()
                                                                    com.kraftplay.openiptv.auto.CompanionInstaller.installCompanionApk(context)
                                                                }
                                                            },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ToggleItem(
                                                            icon = Icons.Rounded.PlayArrow,
                                                            title = "Автозапуск в авто",
                                                            subtitle = "Автоматически воспроизводить последний канал при подключении к автомобилю",
                                                            checked = carAutostartEnabled,
                                                            onCheckedChange = { viewModel.updateSetting("car_autostart_enabled", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ToggleItem(
                                                            icon = Icons.Rounded.PictureInPicture,
                                                            title = "Фоновый звук в авто",
                                                            subtitle = "Продолжать воспроизведение звука при сворачивании плеера на магнитоле",
                                                            checked = backgroundPlayback,
                                                            onCheckedChange = { viewModel.updateSetting("background_playback", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ToggleItem(
                                                            icon = Icons.Rounded.Fullscreen,
                                                            title = tr("Сворачивать боковую панель AA в OpenFS"),
                                                            subtitle = tr("Скрывать боковую панель Android Auto при запуске полноэкранного режима (требуется LSPosed). Также доступно отдельной кнопкой сверху в OpenFS"),
                                                            checked = carFsCollapseSidebar,
                                                            onCheckedChange = { viewModel.updateSetting("car_fs_collapse_sidebar", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ChoiceItem(
                                                            icon = Icons.Rounded.DesktopWindows,
                                                            title = tr("Режим работы OpenSmart"),
                                                            subtitle = tr("Выбор бэкенда для запуска любых приложений на экране Android Auto"),
                                                            options = listOf(
                                                                "auto" to tr("Авто (Shizuku → Root)"),
                                                                "shizuku" to tr("Только Shizuku"),
                                                                "root" to tr("Только Root (su)")
                                                            ),
                                                            selected = opensmartBackend,
                                                            onSelect = { viewModel.updateSetting("opensmart_backend", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )
                                                    }
                                                }

                                                item {
                                                    var rootCheckState by remember { mutableStateOf<Boolean?>(null) }
                                                    var isCheckingRoot by remember { mutableStateOf(false) }

                                                    suspend fun checkRootAccess(): Boolean = withContext(Dispatchers.IO) {
                                                        runCatching {
                                                            val process = ProcessBuilder("su", "-c", "id")
                                                                .redirectErrorStream(true)
                                                                .start()
                                                            val finished = process.waitFor(3, java.util.concurrent.TimeUnit.SECONDS)
                                                            if (!finished) {
                                                                process.destroyForcibly()
                                                                return@runCatching false
                                                            }
                                                            val out = process.inputStream.bufferedReader().readText()
                                                            process.exitValue() == 0 && out.contains("uid=0")
                                                        }.getOrDefault(false)
                                                    }

                                                    LaunchedEffect(Unit) {
                                                        isCheckingRoot = true
                                                        rootCheckState = checkRootAccess()
                                                        isCheckingRoot = false
                                                    }

                                                    SettingsSection(title = tr("Root-права и запуск приложений")) {
                                                        ToggleItem(
                                                            icon = Icons.Rounded.AdminPanelSettings,
                                                            title = tr("Использовать Root-права"),
                                                            subtitle = tr("Использовать Root (su) для трансляции экрана, касаний и запуска приложений в OpenMirror на AA"),
                                                            checked = aaUseRoot,
                                                            onCheckedChange = { enabled ->
                                                                viewModel.updateSetting("aa_use_root", enabled)
                                                                if (enabled) {
                                                                    scope.launch {
                                                                        isCheckingRoot = true
                                                                        rootCheckState = checkRootAccess()
                                                                        isCheckingRoot = false
                                                                    }
                                                                }
                                                            },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ActionItem(
                                                            icon = when {
                                                                isCheckingRoot -> Icons.Rounded.HourglassEmpty
                                                                rootCheckState == true -> Icons.Rounded.VerifiedUser
                                                                else -> Icons.Rounded.Warning
                                                            },
                                                            title = tr("Проверка Root-прав"),
                                                            subtitle = when {
                                                                isCheckingRoot -> tr("Проверка Root-прав...")
                                                                rootCheckState == true -> tr("Root-права выданы (uid=0)")
                                                                else -> tr("Root-права не выданы — нажмите чтобы запросить")
                                                            },
                                                            onClick = {
                                                                scope.launch {
                                                                    isCheckingRoot = true
                                                                    rootCheckState = checkRootAccess()
                                                                    isCheckingRoot = false
                                                                }
                                                            },
                                                            shapeName = badgeShape,
                                                            badgeColorName = when {
                                                                rootCheckState == true -> "Green"
                                                                else -> "Orange"
                                                            },
                                                            rotationEnabled = iconRotationEnabled
                                                        )
                                                    }
                                                }

                                                item {
                                                    SettingsSection(title = tr("Управление касаниями (OpenMirror)")) {
                                                        val lifecycleOwner = LocalLifecycleOwner.current
                                                        var isTouchEnabled by remember {
                                                            mutableStateOf(com.kraftplay.openiptv.auto.TouchInjectionService.isEnabled())
                                                        }
                                                        DisposableEffect(lifecycleOwner) {
                                                            val observer = LifecycleEventObserver { _, event ->
                                                                if (event == Lifecycle.Event.ON_RESUME) {
                                                                    isTouchEnabled = com.kraftplay.openiptv.auto.TouchInjectionService.isEnabled()
                                                                }
                                                            }
                                                            lifecycleOwner.lifecycle.addObserver(observer)
                                                            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                                                        }
                                                        ActionItem(
                                                            icon = if (isTouchEnabled) Icons.Rounded.CheckCircle else Icons.Rounded.TouchApp,
                                                            title = if (isTouchEnabled) tr("Разрешение касаний выдано") else tr("Разрешение касаний не выдано"),
                                                            subtitle = if (isTouchEnabled) {
                                                                tr("Специальные возможности включены — нажатия с экрана авто работают")
                                                            } else {
                                                                tr("Нажмите, чтобы включить OpenIPTV в Специальных возможностях для касаний на AA")
                                                            },
                                                            onClick = {
                                                                runCatching {
                                                                    context.startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                                                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                                    })
                                                                }
                                                            },
                                                            shapeName = badgeShape,
                                                            badgeColorName = if (isTouchEnabled) "Green" else "Orange",
                                                            rotationEnabled = iconRotationEnabled
                                                        )
                                                    }
                                                }
                                            }

                                            SettingsPage.CATEGORIES -> {
                                                item {
                                                    SettingsSection(title = "Отображение категорий") {
                                                        ChoiceItem(
                                                            icon = Icons.Rounded.Folder,
                                                            title = tr("Режим категорий"),
                                                            subtitle = tr("Внешний вид списка категорий на главном экране"),
                                                            options = listOf(
                                                                "Folders" to tr("Папки"),
                                                                "Chips" to tr("Чипы"),
                                                                "Tabs" to tr("Вкладки"),
                                                                "Dropdown" to tr("Выпадающий список"),
                                                                "Sidebar" to tr("Боковая панель")
                                                            ),
                                                            selected = catDisplayMode,
                                                            onSelect = { viewModel.setCategoryDisplayMode(it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ToggleItem(
                                                            icon = Icons.Rounded.AutoAwesome,
                                                            title = tr("Иконки категорий по названию"),
                                                            subtitle = tr("Менять иконку папки (кино, познавательные, флаги и др.) в зависимости от названия"),
                                                            checked = dynamicCategoryIcons,
                                                            onCheckedChange = { viewModel.updateSetting("dynamic_category_icons", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ToggleItem(
                                                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                                                            title = tr("Показывать заголовок категорий и кнопку «Назад к папкам»"),
                                                            subtitle = tr("Отображать название категории сверху и кнопку возврата к папкам"),
                                                            checked = showFolderHeaderAndBack,
                                                            onCheckedChange = { viewModel.updateSetting("show_folder_header_and_back", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ChoiceItem(
                                                            icon = Icons.Rounded.SortByAlpha,
                                                            title = "Сортировка групп",
                                                            subtitle = "Порядок категорий в списке",
                                                            options = listOf(
                                                                "Provider" to "По провайдеру",
                                                                "Alphabetical" to "По алфавиту"
                                                            ),
                                                            selected = groupSortOrder,
                                                            onSelect = { viewModel.updateSetting("group_sort_order", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ChoiceItem(
                                                            icon = Icons.Rounded.History,
                                                            title = "Режим архива (Catchup)",
                                                            subtitle = "Настройки формата ссылок для просмотра архива телепередач",
                                                            options = listOf(
                                                                "Auto" to "Auto",
                                                                "Default" to "Default",
                                                                "Append" to "Append",
                                                                "Shift" to "Shift",
                                                                "Flussonic" to "Flussonic",
                                                                "Xtream" to "Xtream"
                                                            ),
                                                            selected = catchupMode,
                                                            onSelect = { viewModel.updateSetting("catchup_mode", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ActionItem(
                                                            icon = Icons.Rounded.VisibilityOff,
                                                            title = "Управление категориями",
                                                            subtitle = "Скрытие и показ групп каналов",
                                                            onClick = { showCategoryDialog = true },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ActionItem(
                                                            icon = Icons.Rounded.TvOff,
                                                            title = "Управление каналами",
                                                            subtitle = "Скрытие отдельных каналов из списка",
                                                            onClick = { showChannelDialog = true },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )
                                                    }
                                                }
                                            }

                                            SettingsPage.NAVIGATION -> {
                                                item {
                                                    SettingsSection(title = "Управление и ссылки") {
                                                        ChoiceItem(
                                                            icon = Icons.Rounded.ArrowBack,
                                                            title = "Действие кнопки Назад",
                                                            subtitle = "Поведение при нажатии системы Назад на главном экране",
                                                            options = listOf(
                                                                "Exit" to "Выход",
                                                                "Back to list" to "Возврат к списку",
                                                                "Double press to exit" to "Дважды нажать для выхода"
                                                            ),
                                                            selected = backBehavior,
                                                            onSelect = { viewModel.updateSetting("back_behavior", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ToggleItem(
                                                            icon = Icons.Rounded.SwipeVertical,
                                                            title = "Жесты управления",
                                                            subtitle = "Жесты свайпа для громкости и яркости",
                                                            checked = volumeGestureEnabled,
                                                            onCheckedChange = { viewModel.updateSetting("volume_gesture_enabled", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ToggleItem(
                                                            icon = Icons.Rounded.LinkOff,
                                                            title = "Скрывать URL плейлиста",
                                                            subtitle = "Скрывать прямые ссылки на плейлист в интерфейсе",
                                                            checked = hidePlaylistUrl,
                                                            onCheckedChange = { viewModel.updateSetting("hide_playlist_url", it) },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )
                                                    }
                                                }
                                            }

                                            SettingsPage.BACKUP -> {
                                                item {
                                                    SettingsSection(title = tr("Резервная копия, сеть и QR-коды")) {
                                                        ActionItem(
                                                            icon = Icons.Rounded.QrCodeScanner,
                                                            title = tr("Принять настройки по QR-коду (Сканировать)"),
                                                            subtitle = tr("Включить мини-камеру для сканирования и импорта ВСЕХ настроек, плейлистов и EPG"),
                                                            onClick = {
                                                                qrScannerTitle = tr("Принять настройки по QR-коду (Сканировать)")
                                                                showQrScannerDialog = true
                                                            },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ActionItem(
                                                            icon = Icons.Rounded.QrCodeScanner,
                                                            title = tr("Принять настройки по QR-коду (Показать QR)"),
                                                            subtitle = tr("Показать QR-код для получения ВСЕХ настроек, плейлистов и EPG со второго устройства"),
                                                            onClick = { showReceiveQrDialog = true },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ActionItem(
                                                            icon = Icons.Rounded.QrCode,
                                                            title = tr("Отдать настройки по QR-коду (Показать)"),
                                                            subtitle = tr("Сгенерировать QR-код для передачи ВСЕХ настроек, плейлистов и EPG на другое устройство"),
                                                            onClick = { showQrExportDialog = true },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ActionItem(
                                                            icon = Icons.Rounded.QrCodeScanner,
                                                            title = tr("Отдать настройки по QR-коду (Сканировать)"),
                                                            subtitle = tr("Сканировать QR-код второго устройства для автоматической отправки ему ВСЕХ настроек, плейлистов и EPG"),
                                                            onClick = {
                                                                qrScannerTitle = tr("Отдать настройки по QR-коду (Сканировать)")
                                                                showQrScannerDialog = true
                                                            },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ActionItem(
                                                            icon = Icons.Rounded.FileUpload,
                                                            title = "Экспорт настроек (Текст)",
                                                            subtitle = "Скопировать резервную копию в буфер обмена",
                                                            onClick = {
                                                                val json = viewModel.exportBackupJson()
                                                                clipboardManager.setText(AnnotatedString(json))
                                                                Toast.makeText(context, tr("Резервная копия скопирована"), Toast.LENGTH_SHORT).show()
                                                            },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ActionItem(
                                                            icon = Icons.Rounded.FileDownload,
                                                            title = "Импорт настроек (Текст)",
                                                            subtitle = "Восстановить настройки из текста JSON",
                                                            onClick = { showImportDialog = true },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ActionItem(
                                                            icon = Icons.Rounded.Wifi,
                                                            title = "Передача по WIFI и QR-коду",
                                                            subtitle = "Передача настроек между устройствами по локальной сети или QR",
                                                            onClick = { showWifiDeviceTransfer = true },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ActionItem(
                                                            icon = Icons.Rounded.CleaningServices,
                                                            title = "Очистить кэш",
                                                            subtitle = "Освободить временные файлы без удаления плейлистов и настроек",
                                                            onClick = { showClearCacheDialog = true },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )
                                                    }
                                                }
                                            }

                                            SettingsPage.ABOUT -> {
                                                item {
                                                    SettingsSection(title = "Сообщество и обновления") {
                                                        ActionItem(
                                                            icon = Icons.Rounded.Send,
                                                            title = "Telegram",
                                                            subtitle = "Официальный канал и чат поддержки",
                                                            onClick = { openExternalLink(context, "https://t.me/+IB-WMBTo7ZxkNmZi") },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ActionItem(
                                                            icon = Icons.Rounded.Code,
                                                            title = "GitHub",
                                                            subtitle = "Исходный код проекта OpenIPTV",
                                                            onClick = { openExternalLink(context, "https://github.com/redmi9cnfc/OpenIPTVApp") },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ActionItem(
                                                            icon = Icons.Rounded.SystemUpdate,
                                                            title = if (checkingUpdate) "Проверка обновлений..." else "Проверить обновления",
                                                            subtitle = "Загрузка и установка свежих выпусков KitTV",
                                                            onClick = {
                                                                if (!checkingUpdate) {
                                                                    checkingUpdate = true
                                                                    scope.launch(Dispatchers.IO) {
                                                                        val result = runCatching {
                                                                            fun readUrl(url: String): Pair<Int, String> {
                                                                                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                                                                                    connectTimeout = 20000
                                                                                    readTimeout = 25000
                                                                                    requestMethod = "GET"
                                                                                    setRequestProperty("Accept", "application/vnd.github+json, text/html;q=0.9, */*;q=0.8")
                                                                                    setRequestProperty("User-Agent", "OpenIPTVApp-Updater/1.0")
                                                                                    instanceFollowRedirects = true
                                                                                }
                                                                                return try {
                                                                                    conn.responseCode to (conn.inputStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty())
                                                                                } finally { conn.disconnect() }
                                                                            }
                                                                            val api = readUrl("https://api.github.com/repos/redmi9cnfc/OpenIPTVApp/releases/latest")
                                                                            var apk: String? = null
                                                                            var tag = "latest"
                                                                            if (api.first in 200..299) {
                                                                                val obj = org.json.JSONObject(api.second)
                                                                                tag = obj.optString("tag_name", "latest")
                                                                                val body = obj.optString("body", "")
                                                                                val assets = obj.optJSONArray("assets")
                                                                                if (assets != null) {
                                                                                    for (i in 0 until assets.length()) {
                                                                                        val asset = assets.optJSONObject(i) ?: continue
                                                                                        val u = asset.optString("browser_download_url")
                                                                                        if (asset.optString("name").endsWith(".apk", true) && u.startsWith("https://")) {
                                                                                            apk = u; break
                                                                                        }
                                                                                    }
                                                                                }
                                                                                if (apk.isNullOrBlank()) throw IllegalStateException("APK not found")
                                                                                Triple(tag, apk, body)
                                                                            } else throw IllegalStateException("HTTP ${api.first}")
                                                                        }
                                                                        withContext(Dispatchers.Main) {
                                                                            checkingUpdate = false
                                                                            result.onSuccess { pendingUpdate = it }
                                                                                .onFailure { Toast.makeText(context, "Update check: ${it.localizedMessage}", Toast.LENGTH_LONG).show() }
                                                                        }
                                                                    }
                                                                }
                                                            },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ActionItem(
                                                            icon = Icons.Rounded.DeleteForever,
                                                            title = "Очистить данные приложения",
                                                            subtitle = "Сброс всех сохраненных плейлистов и EPG",
                                                            onClick = { viewModel.clearData() },
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )

                                                        ActionItem(
                                                            icon = Icons.Rounded.Info,
                                                            title = tr("Версия {0}", "6.7"),
                                                            subtitle = "OpenIPTV • Material You 3 Expressive",
                                                            onClick = {},
                                                            shapeName = badgeShape,
                                                            badgeColorName = badgeColor,
                                                            rotationEnabled = iconRotationEnabled
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                        }

                        if (topBarPosition == "Right") {
                            settingsBarVertical()
                        }
                    }
                }

                if (editingPlaylist != null) {
                    val target = editingPlaylist!!
                    val isKitTv = com.kraftplay.openiptv.model.isKitTvPlaylist(target.name, target.url, target.id)
                    ItemSettingsDialog(
                        title = tr("Настройки плейлиста"),
                        name = target.name,
                        url = if (isKitTv) "" else target.url,
                        enabled = target.enabled,
                        password = target.password ?: "",
                        autoUpdateInterval = target.autoUpdateInterval,
                        userAgent = target.userAgent ?: "",
                        onDismiss = { editingPlaylist = null },
                        onSave = { name: String, url: String, enabled: Boolean, pass: String, interval: String, userAgent: String ->
                            val finalUrl = if (isKitTv && url.isBlank()) target.url else url
                            viewModel.updatePlaylist(
                                target.copy(
                                    name = name,
                                    url = finalUrl,
                                    enabled = enabled,
                                    password = pass.ifBlank { null },
                                    autoUpdateInterval = interval,
                                    userAgent = userAgent.ifBlank { null }
                                )
                            )
                            editingPlaylist = null
                        }
                    )
                }

                if (editingEpgSource != null) {
                    val target = editingEpgSource!!
                    ItemSettingsDialog(
                        title = tr("Настройки EPG"),
                        name = target.name,
                        url = target.url,
                        enabled = target.enabled,
                        password = target.password ?: "",
                        autoUpdateInterval = target.autoUpdateInterval,
                        userAgent = "",
                        onDismiss = { editingEpgSource = null },
                        onSave = { name: String, url: String, enabled: Boolean, pass: String, interval: String, _: String ->
                            viewModel.updateEpgSource(
                                target.copy(
                                    name = name,
                                    url = url,
                                    enabled = enabled,
                                    password = pass.ifBlank { null },
                                    autoUpdateInterval = interval
                                )
                            )
                            editingEpgSource = null
                        }
                    )
                }

                if (showPasswordPrompt != null) {
                    val target = showPasswordPrompt!!
                    InPageDialog(
                        onDismissRequest = { showPasswordPrompt = null },
                        title = { Text(tr("Введите пароль")) },
                        text = {
                            Column {
                                Text(target.name, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = inputPass,
                                    onValueChange = { inputPass = it },
                                    readOnly = LocalIsAuto.current,
                                    interactionSource = rememberCarKeyboardInteractionSource(
                                        isAuto = LocalIsAuto.current,
                                        currentValue = inputPass,
                                        inputType = "password",
                                        onValueChange = { inputPass = it }
                                    ),
                                    label = { Text(tr("Пароль")) },
                                    isError = passError,
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                                )
                                if (passError) {
                                    Text(tr("Неверный пароль"), color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                                }
                            }
                        },
                        confirmButton = {
                            Button(onClick = {
                                if (inputPass == target.password) {
                                    viewModel.selectPlaylist(target.id)
                                    showPasswordPrompt = null
                                } else {
                                    passError = true
                                }
                            }) { Text("OK") }
                        },
                        dismissButton = {
                            TextButton(onClick = { showPasswordPrompt = null }) { Text(tr("Отмена")) }
                        }
                    )
                }

                if (showCustomUiDialog) {
                    InPageDialog(
                        onDismissRequest = { showCustomUiDialog = false },
                        title = { Text(tr("Редактировать тему JSON")) },
                        text = {
                            Column {
                                OutlinedTextField(
                                    value = customJsonText,
                                    onValueChange = { customJsonText = it },
                                    readOnly = LocalIsAuto.current,
                                    interactionSource = rememberCarKeyboardInteractionSource(
                                        isAuto = LocalIsAuto.current,
                                        currentValue = customJsonText,
                                        inputType = "text",
                                        onValueChange = { customJsonText = it }
                                    ),
                                    placeholder = { Text("Paste Custom Theme JSON...") },
                                    modifier = Modifier.fillMaxWidth().height(180.dp)
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(onClick = { customJsonText = CustomThemeConfig.SAMPLE_CYBERPUNK }, modifier = Modifier.weight(1f)) {
                                        Text(tr("Вставить образец"))
                                    }
                                    TextButton(onClick = {
                                        val randomTheme = CustomThemeConfig.generateRandom()
                                        customJsonText = Json { prettyPrint = true; encodeDefaults = true }.encodeToString(randomTheme)
                                    }, modifier = Modifier.weight(1f)) {
                                        Text(tr("Случайная тема"))
                                    }
                                }
                            }
                        },
                        confirmButton = {
                            Button(onClick = {
                                if (viewModel.updateCustomTheme(customJsonText)) {
                                    Toast.makeText(context, tr("Тема обновлена"), Toast.LENGTH_SHORT).show()
                                    showCustomUiDialog = false
                                } else {
                                    Toast.makeText(context, tr("Некорректный JSON"), Toast.LENGTH_SHORT).show()
                                }
                            }) { Text(tr("Сохранить")) }
                        },
                        dismissButton = {
                            TextButton(onClick = { showCustomUiDialog = false }) { Text(tr("Отмена")) }
                        }
                    )
                }

                if (showCategoryDialog) {
                    InPageDialog(
                        onDismissRequest = { showCategoryDialog = false },
                        title = { Text(tr("Управление категориями")) },
                        text = {
                            LazyColumn(modifier = Modifier.height(280.dp)) {
                                items(categories.filter { it != "All" && it != "Favorites" && it != "Recent" }) { cat ->
                                    val isHidden = hiddenCategories.contains(cat)
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                        Text(
                                            if (isHidden) "$cat (${tr("Отключена")})" else cat,
                                            modifier = Modifier.weight(1f),
                                            color = if (isHidden) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                                        )
                                        Switch(checked = !isHidden, onCheckedChange = { viewModel.toggleHideCategory(cat) })
                                    }
                                }
                            }
                        },
                        confirmButton = { TextButton(onClick = { showCategoryDialog = false }) { Text(tr("Закрыть")) } }
                    )
                }

                if (showChannelDialog) {
                    val manageableChannels by viewModel.channelManagementList.collectAsState()
                    val hiddenChannelUrls by viewModel.hiddenChannels.collectAsState()
                    var channelSearch by remember { mutableStateOf("") }
                    val filteredManageableChannels = remember(manageableChannels, channelSearch) {
                        val query = channelSearch.trim()
                        if (query.isBlank()) manageableChannels
                        else manageableChannels.filter {
                            it.name.orEmpty().contains(query, ignoreCase = true) ||
                                    it.url.orEmpty().contains(query, ignoreCase = true)
                        }
                    }
                    InPageDialog(
                        onDismissRequest = { showChannelDialog = false },
                        title = { Text(tr("Управление каналами")) },
                        text = {
                            Column {
                                OutlinedTextField(
                                    value = channelSearch,
                                    onValueChange = { channelSearch = it },
                                    readOnly = LocalIsAuto.current,
                                    interactionSource = rememberCarKeyboardInteractionSource(
                                        isAuto = LocalIsAuto.current,
                                        currentValue = channelSearch,
                                        inputType = "search",
                                        onValueChange = { channelSearch = it }
                                    ),
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    placeholder = { Text(tr("Поиск каналов")) },
                                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) }
                                )
                                Spacer(Modifier.height(8.dp))
                                LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                                    items(filteredManageableChannels) { channel ->
                                        val isVisible = !hiddenChannelUrls.contains(channel.url)
                                        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text(channel.name.orEmpty(), modifier = Modifier.weight(1f), maxLines = 2)
                                            Switch(checked = isVisible, onCheckedChange = { viewModel.toggleHideChannel(channel.url) })
                                        }
                                    }
                                }
                            }
                        },
                        confirmButton = { TextButton(onClick = { showChannelDialog = false }) { Text(tr("Закрыть")) } }
                    )
                }

                if (showImportDialog) {
                    InPageDialog(
                        onDismissRequest = { showImportDialog = false },
                        title = { Text(tr("Импорт настроек")) },
                        text = {
                            OutlinedTextField(
                                value = importJsonText,
                                onValueChange = { importJsonText = it },
                                readOnly = LocalIsAuto.current,
                                interactionSource = rememberCarKeyboardInteractionSource(
                                    isAuto = LocalIsAuto.current,
                                    currentValue = importJsonText,
                                    inputType = "text",
                                    onValueChange = { importJsonText = it }
                                ),
                                placeholder = { Text("Paste JSON here...") },
                                modifier = Modifier.fillMaxWidth().height(140.dp)
                            )
                        },
                        confirmButton = {
                            Button(onClick = {
                                if (viewModel.importBackupJson(importJsonText)) {
                                    Toast.makeText(context, tr("Настройки успешно импортированы"), Toast.LENGTH_SHORT).show()
                                    showImportDialog = false
                                } else {
                                    Toast.makeText(context, tr("Ошибка импорта настроек"), Toast.LENGTH_SHORT).show()
                                }
                            }) { Text(tr("Импорт настроек")) }
                        },
                        dismissButton = {
                            TextButton(onClick = { showImportDialog = false }) { Text(tr("Отмена")) }
                        }
                    )
                }

                if (showClearCacheDialog) {
                    AlertDialog(
                        onDismissRequest = { showClearCacheDialog = false },
                        title = { Text(androidx.compose.ui.res.stringResource(R.string.clear_cache)) },
                        text = { Text(androidx.compose.ui.res.stringResource(R.string.clear_cache_confirm)) },
                        confirmButton = {
                            TextButton(onClick = {
                                showClearCacheDialog = false
                                scope.launch(Dispatchers.IO) {
                                    val freed = com.kraftplay.openiptv.util.clearCacheFiles(context.cacheDir)
                                    withContext(Dispatchers.Main) {
                                        Toast.makeText(context, context.getString(R.string.cache_cleared_bytes, freed), Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }) {
                                Text(androidx.compose.ui.res.stringResource(R.string.clear_cache))
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showClearCacheDialog = false }) {
                                Text(androidx.compose.ui.res.stringResource(android.R.string.cancel))
                            }
                        }
                    )
                }

                if (showWifiDeviceTransfer) {
                    WifiTransferDialog(viewModel = viewModel, onDismiss = { showWifiDeviceTransfer = false })
                }

                if (showQrScannerDialog) {
                    QrCodeScannerDialog(
                        viewModel = viewModel,
                        title = qrScannerTitle.ifBlank { tr("Принять настройки по QR (Сканер)") },
                        onDismiss = { showQrScannerDialog = false }
                    )
                }

                if (showQrExportDialog) {
                    ShowQrCodeDialog(viewModel = viewModel, onDismiss = { showQrExportDialog = false })
                }

                if (showReceiveQrDialog) {
                    ShowReceiveQrDialog(viewModel = viewModel, onDismiss = { showReceiveQrDialog = false })
                }

                if (showAddPlaylistDialog) {
                    AddDialog(
                        title = tr("Добавить плейлист M3U"),
                        name = tempName,
                        url = tempUrl,
                        onName = { tempName = it },
                        onUrl = { tempUrl = it },
                        onDismiss = { showAddPlaylistDialog = false },
                        onConfirm = { viewModel.addPlaylist(tempName, tempUrl); showAddPlaylistDialog = false }
                    )
                }

                if (showAddXtreamDialog) {
                    InPageDialog(
                        onDismissRequest = { showAddXtreamDialog = false },
                        title = { Text(tr("Добавить Xtream Codes плейлист"), fontWeight = FontWeight.Bold) },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedTextField(
                                    value = xtreamName,
                                    onValueChange = { xtreamName = it },
                                    readOnly = LocalIsAuto.current,
                                    interactionSource = rememberCarKeyboardInteractionSource(
                                        isAuto = LocalIsAuto.current,
                                        currentValue = xtreamName,
                                        inputType = "text",
                                        onValueChange = { xtreamName = it }
                                    ),
                                    label = { Text(tr("Имя")) },
                                    placeholder = { Text("My Xtream IPTV") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = xtreamServer,
                                    onValueChange = { xtreamServer = it },
                                    readOnly = LocalIsAuto.current,
                                    interactionSource = rememberCarKeyboardInteractionSource(
                                        isAuto = LocalIsAuto.current,
                                        currentValue = xtreamServer,
                                        inputType = "url",
                                        onValueChange = { xtreamServer = it }
                                    ),
                                    label = { Text(tr("Адрес сервера (Server URL)")) },
                                    placeholder = { Text("http://provider.tv:8080") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = xtreamUser,
                                    onValueChange = { xtreamUser = it },
                                    readOnly = LocalIsAuto.current,
                                    interactionSource = rememberCarKeyboardInteractionSource(
                                        isAuto = LocalIsAuto.current,
                                        currentValue = xtreamUser,
                                        inputType = "text",
                                        onValueChange = { xtreamUser = it }
                                    ),
                                    label = { Text(tr("Имя пользователя (Username)")) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = xtreamPass,
                                    onValueChange = { xtreamPass = it },
                                    readOnly = LocalIsAuto.current,
                                    interactionSource = rememberCarKeyboardInteractionSource(
                                        isAuto = LocalIsAuto.current,
                                        currentValue = xtreamPass,
                                        inputType = "password",
                                        onValueChange = { xtreamPass = it }
                                    ),
                                    label = { Text(tr("Пароль (Password)")) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(tr("Формат потока:"), style = MaterialTheme.typography.bodyMedium)
                                    FilterChip(
                                        selected = xtreamOutput == "ts",
                                        onClick = { xtreamOutput = "ts" },
                                        label = { Text("MPEG-TS (.ts)") }
                                    )
                                    FilterChip(
                                        selected = xtreamOutput == "m3u8",
                                        onClick = { xtreamOutput = "m3u8" },
                                        label = { Text("HLS (.m3u8)") }
                                    )
                                }
                            }
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    if (xtreamServer.isNotBlank()) {
                                        viewModel.addXtreamPlaylist(xtreamName, xtreamServer, xtreamUser, xtreamPass, xtreamOutput)
                                        showAddXtreamDialog = false
                                    }
                                }
                            ) {
                                Text(tr("Добавить"))
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showAddXtreamDialog = false }) {
                                Text(tr("Отмена"))
                            }
                        }
                    )
                }
                if (showAddEpgDialog) {
                    AddDialog(
                        title = tr("Добавить EPG"),
                        name = tempName,
                        url = tempUrl,
                        onName = { tempName = it },
                        onUrl = { tempUrl = it },
                        onDismiss = { showAddEpgDialog = false },
                        onConfirm = { viewModel.addEpgSource(tempName, tempUrl); showAddEpgDialog = false },
                        confirmText = tr("Добавить EPG")
                    )
                }

                if (showUserAgentDialog) {
                    var agentInput by remember { mutableStateOf(viewModel.customUserAgent.value) }
                    InPageDialog(
                        onDismissRequest = { showUserAgentDialog = false },
                        title = { Text(tr("Пользовательский User-Agent")) },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    tr("User-Agent для сетевых запросов и плеера (например, VLC или TiviMate):"),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                OutlinedTextField(
                                    value = agentInput,
                                    onValueChange = { agentInput = it },
                                    readOnly = LocalIsAuto.current,
                                    interactionSource = rememberCarKeyboardInteractionSource(
                                        isAuto = LocalIsAuto.current,
                                        currentValue = agentInput,
                                        inputType = "text",
                                        onValueChange = { agentInput = it }
                                    ),
                                    placeholder = { Text("VLC/3.0.18 LibVLC/3.0.18") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        },
                        confirmButton = {
                            Button(onClick = {
                                viewModel.updateSetting("custom_user_agent", agentInput.trim())
                                showUserAgentDialog = false
                            }) {
                                Text(tr("Сохранить"))
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showUserAgentDialog = false }) {
                                Text(tr("Отмена"))
                            }
                        }
                    )
                }

                pendingUpdate?.let { update ->
                    UpdateAvailableDialog(
                        version = update.first,
                        downloadUrl = update.second,
                        releaseNotes = update.third,
                        onDismiss = { pendingUpdate = null },
                        onDownloadStarted = { activeUpdateDownloadId = it }
                    )
                }
            }
        }
    }
}
