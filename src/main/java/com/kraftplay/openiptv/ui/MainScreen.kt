package com.kraftplay.openiptv.ui

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.foundation.focusable
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.kraftplay.openiptv.R
import com.kraftplay.openiptv.model.EpgProgram
import com.kraftplay.openiptv.model.IptvChannel
import com.kraftplay.openiptv.service.EpgReminderManager
import com.kraftplay.openiptv.viewmodel.MainViewModel
import com.kraftplay.openiptv.util.CatchupUrlBuilder
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun getCategoryDisplayName(category: String): String {
    return when(category) {
        "All" -> stringResource(R.string.cat_all)
        "Favorites" -> stringResource(R.string.cat_favorites)
        "Recent" -> stringResource(R.string.cat_recent)
        else -> category
    }
}

internal fun topBarTargetSize(isAuto: Boolean): androidx.compose.ui.unit.Dp = ScreenPresets.targetSize(isAuto).dp
internal fun topBarIconSize(isAuto: Boolean): androidx.compose.ui.unit.Dp = ScreenPresets.iconSize(isAuto).dp
internal fun categoryChipLabelFontSize(userFontSize: Float, isAuto: Boolean): Float =
    maxOf(userFontSize - 2f, if (isAuto) 24f else 16f)

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: MainViewModel,
    onChannelClick: (IptvChannel) -> Unit,
    onSettingsClick: () -> Unit,
    isAuto: Boolean = false,
    onYouTubeClick: (() -> Unit)? = null,
    onRuTubeClick: (() -> Unit)? = null,
    onBrowserClick: (() -> Unit)? = null,
    onMsxClick: (() -> Unit)? = null,
    onExitApp: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val channels by viewModel.filteredChannels.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val hiddenCategories by viewModel.hiddenCategories.collectAsState()
    val visibleCategories = categories.filter { it in listOf("All", "Favorites", "Recent") || !hiddenCategories.contains(it) }
    val selectedCategory by viewModel.selectedCategory.collectAsState()
    val categoryDisplayMode by viewModel.categoryDisplayMode.collectAsState()
    val selectedFolder by viewModel.selectedFolder.collectAsState()
    BackHandler(enabled = categoryDisplayMode == "Folders" && selectedFolder != null) { viewModel.selectFolder(null) }
    val categoryCounts by viewModel.categoryChannelCounts.collectAsState()

    val isLoading by viewModel.isLoading.collectAsState()
    val playlistError by viewModel.playlistError.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    var showCarKeyboardDialog by remember { mutableStateOf(false) }
    val fontSize by viewModel.fontSize.collectAsState()
    val showClock by viewModel.showClock.collectAsState()
    val hideUrl by viewModel.hidePlaylistUrl.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    val currentPrograms by viewModel.currentPrograms.collectAsState()
    val nextPrograms by viewModel.nextPrograms.collectAsState()
    val listSize by viewModel.listSize.collectAsState()
    val isEpgLoading by viewModel.isEpgLoading.collectAsState()
    val channelViewingTimes by viewModel.channelViewingTimes.collectAsState()
    val recentChannels by viewModel.recentChannels.collectAsState()
    val uiStyle by viewModel.uiStyle.collectAsState()
    val catchupMode by viewModel.catchupMode.collectAsState()
    val showChannelNumbers by viewModel.showChannelNumbers.collectAsState()
    val cardCornerRadius by viewModel.cardCornerRadius.collectAsState()
    val springScale by viewModel.springScale.collectAsState()
    val badgeShape by viewModel.badgeShape.collectAsState()
    val badgeColor by viewModel.badgeColor.collectAsState()
    val expressiveGlow by viewModel.expressiveGlow.collectAsState()
    val motionBlur by viewModel.motionBlur.collectAsState()
    val ambientCanvas by viewModel.ambientCanvas.collectAsState()
    val epgProgressStyle by viewModel.epgProgressStyle.collectAsState()
    val iconRotationEnabled by viewModel.iconRotationEnabled.collectAsState()
    val enableChannelPreview by viewModel.enableChannelPreview.collectAsState()
    val enablePreviewAudio by viewModel.enablePreviewAudio.collectAsState()
    val bufferingLevel by viewModel.bufferingLevel.collectAsState()
    var focusedPreviewChannel by remember { mutableStateOf<IptvChannel?>(null) }

    LaunchedEffect(enableChannelPreview, channels) {
        if (enableChannelPreview && focusedPreviewChannel == null && channels.isNotEmpty()) {
            focusedPreviewChannel = channels.firstOrNull()
        }
    }

    var currentTime by remember { mutableStateOf(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())) }
    var isSearchExpanded by remember { mutableStateOf(false) }
    var showPlaylistMenu by remember { mutableStateOf(false) }

    val speechIntentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val matches = result.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)
        if (!matches.isNullOrEmpty()) {
            val query = matches[0]
            isSearchExpanded = true
            viewModel.updateSearchQuery(query)
        }
    }

    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            com.kraftplay.openiptv.util.VoiceInputHelper.startSpeechRecognition(
                context = context,
                onResult = { query ->
                    isSearchExpanded = true
                    viewModel.updateSearchQuery(query)
                },
                onFallbackIntent = { intent ->
                    speechIntentLauncher.launch(intent)
                }
            )
        } else {
            Toast.makeText(context, tr("Разрешите доступ к микрофону для голосового поиска"), Toast.LENGTH_LONG).show()
        }
    }

    val startVoiceSearch = {
        if (androidx.core.content.ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.RECORD_AUDIO
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            com.kraftplay.openiptv.util.VoiceInputHelper.startSpeechRecognition(
                context = context,
                onResult = { query ->
                    isSearchExpanded = true
                    viewModel.updateSearchQuery(query)
                },
                onFallbackIntent = { intent ->
                    speechIntentLauncher.launch(intent)
                }
            )
        } else {
            recordAudioPermissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
        }
    }

    var showAddPlaylistDialog by remember { mutableStateOf(false) }
    var showQrScannerDialog by remember { mutableStateOf(false) }
    var showWifiTransfer by remember { mutableStateOf(false) }
    val playlistFilePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let { selected ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(selected, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val name = context.contentResolver.query(selected, null, null, null, null)?.use { cursor ->
                val index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (cursor.moveToFirst() && index >= 0) cursor.getString(index) else "playlist.m3u"
            } ?: "playlist.m3u"
            viewModel.importPlaylistFile(selected, name)
        }
    }
    var tempPlaylistName by remember { mutableStateOf("") }
    var tempPlaylistUrl by remember { mutableStateOf("") }

    var showChannelMenu by remember { mutableStateOf<IptvChannel?>(null) }
    var showPasswordDialog by remember { mutableStateOf<Triple<IptvChannel, String, String>?>(null) }
    var tempPassword1 by remember { mutableStateOf("") }
    var passwordError by remember { mutableStateOf(false) }
    var showEpgSchedule by remember { mutableStateOf<IptvChannel?>(null) }
    var showEpgSearchDialog by remember { mutableStateOf(false) }

    var showFolderMenu by remember { mutableStateOf<String?>(null) }
    var showFolderPasswordPrompt by remember { mutableStateOf<String?>(null) }
    var folderToUnlock by remember { mutableStateOf<String?>(null) }
    var showMoveFolderDialog by remember { mutableStateOf<String?>(null) }
    var showFolderLockDialog by remember { mutableStateOf<String?>(null) }
    var showMoveChannelDialog by remember { mutableStateOf<IptvChannel?>(null) }

    LaunchedEffect(showClock) {
        while (showClock) {
            currentTime = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
            kotlinx.coroutines.delay(1000)
        }
    }

    val effectiveIsAuto = isAuto || LocalIsAuto.current
    val handleExit: () -> Unit = remember(onExitApp, context) {
        onExitApp ?: {
            runCatching {
                val exitAutoIntent = Intent("com.kraftplay.openiptv.ACTION_EXIT_AUTO").apply {
                    setPackage("com.kraftplay.openiptv")
                }
                context.sendBroadcast(exitAutoIntent)
            }
            runCatching {
                (context as? android.app.Activity)?.finish()
            }
            Unit
        }
    }

    val topBarPosition by viewModel.topBarPosition.collectAsState()

    val controlBarHorizontal: @Composable () -> Unit = {
        TopAppBar(
            navigationIcon = {},
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (effectiveIsAuto) {
                        IconButton(
                            onClick = handleExit,
                            modifier = Modifier
                                .padding(end = 6.dp)
                                .size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = tr("Выйти"),
                                tint = Color(0xFFD32F2F),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("OpenIPTV", fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        val currentPlaylist = playlists.find { it.isSelected } ?: playlists.firstOrNull()
                        if (playlists.isNotEmpty()) {
                            val playlistDisplayText = if (hideUrl) {
                                currentPlaylist?.name ?: tr("Выберите плейлист")
                            } else {
                                currentPlaylist?.url?.ifBlank { currentPlaylist?.name } ?: tr("Выберите плейлист")
                            }
                            Surface(
                                onClick = { showPlaylistMenu = true },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                modifier = Modifier.padding(top = 2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        playlistDisplayText,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Icon(
                                        imageVector = Icons.Default.ArrowDropDown,
                                        contentDescription = "Select playlist",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                    if (showClock) Text(currentTime, fontSize = 16.sp, modifier = Modifier.padding(end = 8.dp))
                }
            },
            actions = {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isEpgLoading) ExpressiveLoadingIndicator(size = 28.dp, strokeWidth = 3.dp)
                    IconButton(onClick = {
                        if (isAuto) {
                            showCarKeyboardDialog = true
                        } else {
                            isSearchExpanded = !isSearchExpanded
                        }
                    }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Search, stringResource(R.string.search), modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = {
                        val nextMode = when (categoryDisplayMode) {
                            "Folders" -> "Chips"
                            "Chips" -> "Tabs"
                            "Tabs" -> "Dropdown"
                            "Dropdown" -> "Sidebar"
                            else -> "Folders"
                        }
                        viewModel.setCategoryDisplayMode(nextMode)
                    }) {
                        Icon(
                            imageVector = when (categoryDisplayMode) {
                                "Folders" -> Icons.Default.Folder
                                "Chips" -> Icons.Default.ViewStream
                                "Tabs" -> Icons.Default.Tab
                                "Dropdown" -> Icons.Default.List
                                else -> Icons.Default.ViewSidebar
                            },
                            contentDescription = "Toggle Display Mode"
                        )
                    }
                    IconButton(onClick = { showEpgSearchDialog = true }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.ManageSearch, stringResource(R.string.epg_search), modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = {
                        playlists.find { it.isSelected }?.let { viewModel.loadPlaylist(it.url) }
                        viewModel.refreshAllEpg()
                    }) {
                        Icon(Icons.Default.Refresh, "Refresh", modifier = Modifier.size(20.dp))
                    }
                    if (isAuto && onYouTubeClick != null) {
                        IconButton(onClick = onYouTubeClick, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = androidx.compose.material.icons.Icons.Default.PlayCircle,
                                contentDescription = "YouTube",
                                tint = androidx.compose.ui.graphics.Color(0xFFFF0000),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    if (isAuto && onRuTubeClick != null) {
                        IconButton(onClick = onRuTubeClick, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = androidx.compose.material.icons.Icons.Default.OndemandVideo,
                                contentDescription = "RuTube",
                                tint = androidx.compose.ui.graphics.Color(0xFF00A2E8),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    if (isAuto && onBrowserClick != null) {
                        IconButton(onClick = onBrowserClick, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = androidx.compose.material.icons.Icons.Default.Public,
                                contentDescription = "Browser",
                                tint = androidx.compose.ui.graphics.Color(0xFF4285F4),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    IconButton(onClick = onSettingsClick, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.settings), modifier = Modifier.size(20.dp))
                    }
                }
            }
        )
    }

    val controlBarVertical: @Composable () -> Unit = {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f),
            modifier = Modifier
                .fillMaxHeight()
                .width(80.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (effectiveIsAuto) {
                    IconButton(
                        onClick = handleExit,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = tr("Выйти"),
                            tint = Color(0xFFD32F2F),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Text(
                    text = "OpenIPTV",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val currentPlaylist = playlists.find { it.isSelected } ?: playlists.firstOrNull()
                if (playlists.isNotEmpty()) {
                    val playlistDisplayText = if (hideUrl) {
                        currentPlaylist?.name ?: tr("Выберите плейлист")
                    } else {
                        currentPlaylist?.url?.ifBlank { currentPlaylist?.name } ?: tr("Выберите плейлист")
                    }
                    Surface(
                        onClick = { showPlaylistMenu = true },
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            Text(
                                playlistDisplayText,
                                fontSize = 9.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = "Select playlist",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
                if (showClock) {
                    Text(
                        currentTime,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (isEpgLoading) ExpressiveLoadingIndicator(size = 24.dp, strokeWidth = 2.5.dp)
                    IconButton(onClick = {
                        if (isAuto) {
                            showCarKeyboardDialog = true
                        } else {
                            isSearchExpanded = !isSearchExpanded
                        }
                    }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Search, stringResource(R.string.search), modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = {
                        val nextMode = when (categoryDisplayMode) {
                            "Folders" -> "Chips"
                            "Chips" -> "Tabs"
                            "Tabs" -> "Dropdown"
                            "Dropdown" -> "Sidebar"
                            else -> "Folders"
                        }
                        viewModel.setCategoryDisplayMode(nextMode)
                    }) {
                        Icon(
                            imageVector = when (categoryDisplayMode) {
                                "Folders" -> Icons.Default.Folder
                                "Chips" -> Icons.Default.ViewStream
                                "Tabs" -> Icons.Default.Tab
                                "Dropdown" -> Icons.Default.List
                                else -> Icons.Default.ViewSidebar
                            },
                            contentDescription = "Toggle Display Mode"
                        )
                    }
                    IconButton(onClick = { showEpgSearchDialog = true }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.ManageSearch, stringResource(R.string.epg_search), modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = {
                        playlists.find { it.isSelected }?.let { viewModel.loadPlaylist(it.url) }
                        viewModel.refreshAllEpg()
                    }) {
                        Icon(Icons.Default.Refresh, "Refresh", modifier = Modifier.size(20.dp))
                    }
                    if (isAuto && onYouTubeClick != null) {
                        IconButton(onClick = onYouTubeClick, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = androidx.compose.material.icons.Icons.Default.PlayCircle,
                                contentDescription = "YouTube",
                                tint = androidx.compose.ui.graphics.Color(0xFFFF0000),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    if (isAuto && onRuTubeClick != null) {
                        IconButton(onClick = onRuTubeClick, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = androidx.compose.material.icons.Icons.Default.OndemandVideo,
                                contentDescription = "RuTube",
                                tint = androidx.compose.ui.graphics.Color(0xFF00A2E8),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    if (isAuto && onBrowserClick != null) {
                        IconButton(onClick = onBrowserClick, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = androidx.compose.material.icons.Icons.Default.Public,
                                contentDescription = "Browser",
                                tint = androidx.compose.ui.graphics.Color(0xFF4285F4),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    IconButton(onClick = onSettingsClick, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.settings), modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            if (topBarPosition == "Top") {
                controlBarHorizontal()
            }
        },
        bottomBar = {
            if (topBarPosition == "Bottom") {
                controlBarHorizontal()
            }
        }
    ) { paddingValues ->
        Box(modifier = Modifier.fillMaxSize()) {
            ExpressiveAmbientCanvas(enabled = ambientCanvas)
            Row(
                modifier = Modifier
                    .padding(paddingValues)
                    .fillMaxSize()
            ) {
                if (topBarPosition == "Left") {
                    controlBarVertical()
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                if (!playlistError.isNullOrBlank()) {
                    Text(
                        text = playlistError.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
                if (playlists.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(stringResource(R.string.no_playlists), style = MaterialTheme.typography.headlineSmall)
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(onClick = {
                                tempPlaylistName = ""
                                tempPlaylistUrl = ""
                                showAddPlaylistDialog = true
                            }, modifier = Modifier.fillMaxWidth(0.85f)) {
                                Icon(Icons.Default.Link, null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.add_first_playlist))
                            }
                            OutlinedButton(
                                onClick = { playlistFilePicker.launch(arrayOf("*/*")) },
                                modifier = Modifier.fillMaxWidth(0.85f)
                            ) {
                                Icon(Icons.Default.FileOpen, null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.import_file))
                            }
                            OutlinedButton(
                                onClick = { showWifiTransfer = true },
                                modifier = Modifier.fillMaxWidth(0.85f)
                            ) {
                                Icon(Icons.Default.Wifi, null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.wifi_transfer_title))
                            }
                        }
                    }
                } else {
                    if (isSearchExpanded || searchQuery.isNotEmpty()) {
                        TextField(
                            value = searchQuery,
                            onValueChange = { viewModel.updateSearchQuery(it) },
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                            placeholder = { Text(stringResource(R.string.search)) },
                            leadingIcon = { Icon(Icons.Default.Search, null) },
                            trailingIcon = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { startVoiceSearch() }) {
                                        Icon(
                                            imageVector = Icons.Default.Mic,
                                            contentDescription = "Voice Search",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    IconButton(onClick = {
                                        viewModel.updateSearchQuery("")
                                        isSearchExpanded = false
                                    }) {
                                        Icon(Icons.Default.Close, contentDescription = tr("Спрятать"))
                                    }
                                }
                            },
                            shape = MaterialTheme.shapes.medium,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search)
                        )
                    }

                    when (categoryDisplayMode) {
                        "Chips" -> {
                            LazyRow(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(visibleCategories) { category ->
                                    var isFocused by remember { mutableStateOf(false) }
                                    var isOkKeyDown by remember { mutableStateOf(false) }
                                    var isLongPressHandled by remember { mutableStateOf(false) }
                                    var longPressJob by remember { mutableStateOf<Job?>(null) }
                                    val chipScope = rememberCoroutineScope()
                                    val isFolderLocked = viewModel.isFolderLocked(category)

                                    val handleChipClick = {
                                        if (!isLongPressHandled) {
                                            if (category == "MSX" || category == "Prisma") {
                                                if (onMsxClick != null) onMsxClick()
                                            } else if (isFolderLocked) {
                                                showFolderPasswordPrompt = category
                                            } else {
                                                viewModel.selectCategory(category)
                                            }
                                        }
                                    }

                                    FilterChip(
                                        selected = category == selectedCategory,
                                        onClick = handleChipClick,
                                        label = { Text(if (category == "MSX" || category == "Prisma") "Media Station X" else getCategoryDisplayName(category), fontSize = categoryChipLabelFontSize(fontSize, isAuto).sp) },
                                        leadingIcon = {
                                            when(category) {
                                                "Favorites" -> Icon(Icons.Default.Favorite, null, modifier = Modifier.size(ScreenPresets.iconSize(isAuto).dp))
                                                "Recent" -> Icon(Icons.Default.History, null, modifier = Modifier.size(ScreenPresets.iconSize(isAuto).dp))
                                                "MSX", "Prisma" -> Icon(Icons.Default.Public, null, modifier = Modifier.size(ScreenPresets.iconSize(isAuto).dp), tint = Color(0xFF00A2E8))
                                            }
                                        },
                                        trailingIcon = if (isFolderLocked) {
                                            { Icon(Icons.Default.Lock, contentDescription = "Locked", modifier = Modifier.size((ScreenPresets.iconSize(isAuto) - 4).dp)) }
                                        } else null,
                                        modifier = Modifier
                                            .heightIn(min = ScreenPresets.targetSize(isAuto).dp)
                                            .onFocusChanged { isFocused = it.isFocused }
                                            .scale(if (isFocused) 1.1f else 1f)
                                            .border(
                                                width = if (isFocused) 2.dp else 0.dp,
                                                color = if (isFocused) MaterialTheme.colorScheme.primary else Color.Transparent,
                                                shape = MaterialTheme.shapes.small
                                            )
                                            .onPreviewKeyEvent { event ->
                                                val keyCode = event.nativeKeyEvent.keyCode
                                                val isConfirm = keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                                                        keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER
                                                if (!isConfirm) return@onPreviewKeyEvent false
                                                when (event.nativeKeyEvent.action) {
                                                    KeyEvent.ACTION_DOWN -> {
                                                        if (!isOkKeyDown) {
                                                            isOkKeyDown = true
                                                            isLongPressHandled = false
                                                            longPressJob?.cancel()
                                                            longPressJob = chipScope.launch {
                                                                delay(550)
                                                                if (isOkKeyDown && !isLongPressHandled) {
                                                                    isLongPressHandled = true
                                                                    if (category != "All" && category != "Favorites" && category != "Recent") {
                                                                        showFolderMenu = category
                                                                    }
                                                                }
                                                            }
                                                        }
                                                        true
                                                    }
                                                    KeyEvent.ACTION_UP -> {
                                                        isOkKeyDown = false
                                                        longPressJob?.cancel()
                                                        longPressJob = null
                                                        handleChipClick()
                                                        true
                                                    }
                                                    else -> true
                                                }
                                            }
                                            .combinedClickable(
                                                onClick = handleChipClick,
                                                onLongClick = {
                                                    if (category != "All" && category != "Favorites" && category != "Recent") {
                                                        showFolderMenu = category
                                                    }
                                                }
                                            ),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
                                        ),
                                        border = null
                                    )
                                }
                            }

                            if (enableChannelPreview && focusedPreviewChannel != null) {
                                Row(modifier = Modifier.fillMaxSize()) {
                                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                        ChannelGridContent(
                                            channels = channels,
                                            currentPrograms = currentPrograms,
                                            nextPrograms = nextPrograms,
                                            channelViewingTimes = channelViewingTimes,
                                            fontSize = fontSize,
                                            listSize = listSize,
                                            uiStyle = uiStyle,
                                            epgProgressStyle = epgProgressStyle,
                                            showChannelNumbers = showChannelNumbers,
                                            cardCornerRadius = cardCornerRadius,
                                            springScale = springScale,
                                            expressiveGlow = expressiveGlow,
                                            motionBlur = motionBlur,
                                            isLoading = isLoading,
                                            onChannelFocused = { focusedPreviewChannel = it },
                                            onChannelClick = onChannelClick,
                                            onChannelLongClick = { showChannelMenu = it },
                                            onPasswordPrompt = { showPasswordDialog = Triple(it, "play", "") },
                                            onUpdateLastChannel = { viewModel.updateSetting("last_channel_url", it) }
                                        )
                                    }
                                    ChannelPreviewSidePanel(
                                        channel = focusedPreviewChannel!!,
                                        currentProgram = currentPrograms[focusedPreviewChannel!!.url],
                                        nextProgram = nextPrograms[focusedPreviewChannel!!.url],
                                        bufferingLevel = bufferingLevel,
                                        isAudioEnabled = enablePreviewAudio,
                                        onToggleAudio = { viewModel.updateSetting("enable_preview_audio", !enablePreviewAudio) },
                                        modifier = Modifier.width(310.dp)
                                    )
                                }
                            } else {
                                ChannelGridContent(
                                    channels = channels,
                                    currentPrograms = currentPrograms,
                                    nextPrograms = nextPrograms,
                                    channelViewingTimes = channelViewingTimes,
                                    fontSize = fontSize,
                                    listSize = listSize,
                                    uiStyle = uiStyle,
                                    epgProgressStyle = epgProgressStyle,
                                    showChannelNumbers = showChannelNumbers,
                                    cardCornerRadius = cardCornerRadius,
                                    springScale = springScale,
                                    expressiveGlow = expressiveGlow,
                                    motionBlur = motionBlur,
                                    isLoading = isLoading,
                                    onChannelFocused = { focusedPreviewChannel = it },
                                    onChannelClick = onChannelClick,
                                    onChannelLongClick = { showChannelMenu = it },
                                    onPasswordPrompt = { showPasswordDialog = Triple(it, "play", "") },
                                    onUpdateLastChannel = { viewModel.updateSetting("last_channel_url", it) }
                                )
                            }
                        }
                        "Tabs" -> {
                            val activeIndex = visibleCategories.indexOf(selectedCategory).coerceAtLeast(0)
                            ScrollableTabRow(
                                selectedTabIndex = activeIndex,
                                edgePadding = 8.dp,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                            ) {
                                visibleCategories.forEach { category ->
                                    Tab(
                                        selected = category == selectedCategory,
                                        onClick = {
                                            if (category == "MSX" || category == "Prisma") {
                                                if (onMsxClick != null) onMsxClick()
                                            } else if (viewModel.isFolderLocked(category)) {
                                                showFolderPasswordPrompt = category
                                            } else {
                                                viewModel.selectCategory(category)
                                            }
                                        },
                                        text = { Text(if (category == "MSX" || category == "Prisma") "Media Station X" else getCategoryDisplayName(category), fontSize = 12.sp, fontWeight = if (category == selectedCategory) FontWeight.Bold else FontWeight.Normal) }
                                    )
                                }
                            }

                            if (enableChannelPreview && focusedPreviewChannel != null) {
                                Row(modifier = Modifier.fillMaxSize()) {
                                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                        ChannelGridContent(
                                            channels = channels,
                                            currentPrograms = currentPrograms,
                                            nextPrograms = nextPrograms,
                                            channelViewingTimes = channelViewingTimes,
                                            fontSize = fontSize,
                                            listSize = listSize,
                                            uiStyle = uiStyle,
                                            epgProgressStyle = epgProgressStyle,
                                            showChannelNumbers = showChannelNumbers,
                                            cardCornerRadius = cardCornerRadius,
                                            springScale = springScale,
                                            expressiveGlow = expressiveGlow,
                                            motionBlur = motionBlur,
                                            isLoading = isLoading,
                                            onChannelFocused = { focusedPreviewChannel = it },
                                            onChannelClick = onChannelClick,
                                            onChannelLongClick = { showChannelMenu = it },
                                            onPasswordPrompt = { showPasswordDialog = Triple(it, "play", "") },
                                            onUpdateLastChannel = { viewModel.updateSetting("last_channel_url", it) }
                                        )
                                    }
                                    ChannelPreviewSidePanel(
                                        channel = focusedPreviewChannel!!,
                                        currentProgram = currentPrograms[focusedPreviewChannel!!.url],
                                        nextProgram = nextPrograms[focusedPreviewChannel!!.url],
                                        bufferingLevel = bufferingLevel,
                                        isAudioEnabled = enablePreviewAudio,
                                        onToggleAudio = { viewModel.updateSetting("enable_preview_audio", !enablePreviewAudio) },
                                        modifier = Modifier.width(310.dp)
                                    )
                                }
                            } else {
                                ChannelGridContent(
                                    channels = channels,
                                    currentPrograms = currentPrograms,
                                    nextPrograms = nextPrograms,
                                    channelViewingTimes = channelViewingTimes,
                                    fontSize = fontSize,
                                    listSize = listSize,
                                    uiStyle = uiStyle,
                                    epgProgressStyle = epgProgressStyle,
                                    showChannelNumbers = showChannelNumbers,
                                    cardCornerRadius = cardCornerRadius,
                                    springScale = springScale,
                                    expressiveGlow = expressiveGlow,
                                    motionBlur = motionBlur,
                                    isLoading = isLoading,
                                    onChannelFocused = { focusedPreviewChannel = it },
                                    onChannelClick = onChannelClick,
                                    onChannelLongClick = { showChannelMenu = it },
                                    onPasswordPrompt = { showPasswordDialog = Triple(it, "play", "") },
                                    onUpdateLastChannel = { viewModel.updateSetting("last_channel_url", it) }
                                )
                            }
                        }
                        "Dropdown" -> {
                            var isCategoryDropdownExpanded by remember { mutableStateOf(false) }
                            Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
                                OutlinedButton(
                                    onClick = { isCategoryDropdownExpanded = true },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.Category, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("${tr("Категория")}: ${getCategoryDisplayName(selectedCategory)}", fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.weight(1f))
                                    Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                                }
                                DropdownMenu(
                                    expanded = isCategoryDropdownExpanded,
                                    onDismissRequest = { isCategoryDropdownExpanded = false },
                                    modifier = Modifier.fillMaxWidth(0.9f)
                                ) {
                                    visibleCategories.forEach { category ->
                                        DropdownMenuItem(
                                            text = { Text(if (category == "MSX" || category == "Prisma") "Media Station X" else getCategoryDisplayName(category)) },
                                            onClick = {
                                                isCategoryDropdownExpanded = false
                                                if (category == "MSX" || category == "Prisma") {
                                                    if (onMsxClick != null) onMsxClick()
                                                } else if (viewModel.isFolderLocked(category)) {
                                                    showFolderPasswordPrompt = category
                                                } else {
                                                    viewModel.selectCategory(category)
                                                }
                                            },
                                            leadingIcon = {
                                                if (category == selectedCategory) Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.primary)
                                            }
                                        )
                                    }
                                }
                            }

                            if (enableChannelPreview && focusedPreviewChannel != null) {
                                Row(modifier = Modifier.fillMaxSize()) {
                                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                        ChannelGridContent(
                                            channels = channels,
                                            currentPrograms = currentPrograms,
                                            nextPrograms = nextPrograms,
                                            channelViewingTimes = channelViewingTimes,
                                            fontSize = fontSize,
                                            listSize = listSize,
                                            uiStyle = uiStyle,
                                            epgProgressStyle = epgProgressStyle,
                                            showChannelNumbers = showChannelNumbers,
                                            cardCornerRadius = cardCornerRadius,
                                            springScale = springScale,
                                            expressiveGlow = expressiveGlow,
                                            motionBlur = motionBlur,
                                            isLoading = isLoading,
                                            onChannelFocused = { focusedPreviewChannel = it },
                                            onChannelClick = onChannelClick,
                                            onChannelLongClick = { showChannelMenu = it },
                                            onPasswordPrompt = { showPasswordDialog = Triple(it, "play", "") },
                                            onUpdateLastChannel = { viewModel.updateSetting("last_channel_url", it) }
                                        )
                                    }
                                    ChannelPreviewSidePanel(
                                        channel = focusedPreviewChannel!!,
                                        currentProgram = currentPrograms[focusedPreviewChannel!!.url],
                                        nextProgram = nextPrograms[focusedPreviewChannel!!.url],
                                        bufferingLevel = bufferingLevel,
                                        isAudioEnabled = enablePreviewAudio,
                                        onToggleAudio = { viewModel.updateSetting("enable_preview_audio", !enablePreviewAudio) },
                                        modifier = Modifier.width(310.dp)
                                    )
                                }
                            } else {
                                ChannelGridContent(
                                    channels = channels,
                                    currentPrograms = currentPrograms,
                                    nextPrograms = nextPrograms,
                                    channelViewingTimes = channelViewingTimes,
                                    fontSize = fontSize,
                                    listSize = listSize,
                                    uiStyle = uiStyle,
                                    epgProgressStyle = epgProgressStyle,
                                    showChannelNumbers = showChannelNumbers,
                                    cardCornerRadius = cardCornerRadius,
                                    springScale = springScale,
                                    expressiveGlow = expressiveGlow,
                                    motionBlur = motionBlur,
                                    isLoading = isLoading,
                                    onChannelFocused = { focusedPreviewChannel = it },
                                    onChannelClick = onChannelClick,
                                    onChannelLongClick = { showChannelMenu = it },
                                    onPasswordPrompt = { showPasswordDialog = Triple(it, "play", "") },
                                    onUpdateLastChannel = { viewModel.updateSetting("last_channel_url", it) }
                                )
                            }
                        }
                        "Sidebar" -> {
                            Row(modifier = Modifier.fillMaxSize()) {
                                Surface(
                                    modifier = Modifier.width(160.dp).fillMaxHeight(),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                    tonalElevation = 2.dp
                                ) {
                                    LazyColumn(
                                        modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        items(visibleCategories) { category ->
                                            val isSelected = category == selectedCategory
                                            Surface(
                                                onClick = {
                                                    if (category == "MSX" || category == "Prisma") {
                                                        if (onMsxClick != null) onMsxClick()
                                                    } else if (viewModel.isFolderLocked(category)) {
                                                        showFolderPasswordPrompt = category
                                                    } else {
                                                        viewModel.selectCategory(category)
                                                    }
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                                contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(
                                                    text = if (category == "MSX" || category == "Prisma") "Media Station X" else getCategoryDisplayName(category),
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                                    fontSize = 12.sp,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                    if (enableChannelPreview && focusedPreviewChannel != null) {
                                        Row(modifier = Modifier.fillMaxSize()) {
                                            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                                ChannelGridContent(
                                                    channels = channels,
                                                    currentPrograms = currentPrograms,
                                                    nextPrograms = nextPrograms,
                                                    channelViewingTimes = channelViewingTimes,
                                                    fontSize = fontSize,
                                                    listSize = listSize,
                                                    uiStyle = uiStyle,
                                                    epgProgressStyle = epgProgressStyle,
                                                    showChannelNumbers = showChannelNumbers,
                                                    cardCornerRadius = cardCornerRadius,
                                                    springScale = springScale,
                                                    expressiveGlow = expressiveGlow,
                                                    motionBlur = motionBlur,
                                                    isLoading = isLoading,
                                                    onChannelFocused = { focusedPreviewChannel = it },
                                                    onChannelClick = onChannelClick,
                                                    onChannelLongClick = { showChannelMenu = it },
                                                    onPasswordPrompt = { showPasswordDialog = Triple(it, "play", "") },
                                                    onUpdateLastChannel = { viewModel.updateSetting("last_channel_url", it) }
                                                )
                                            }
                                            ChannelPreviewSidePanel(
                                                channel = focusedPreviewChannel!!,
                                                currentProgram = currentPrograms[focusedPreviewChannel!!.url],
                                                nextProgram = nextPrograms[focusedPreviewChannel!!.url],
                                                bufferingLevel = bufferingLevel,
                                                isAudioEnabled = enablePreviewAudio,
                                                onToggleAudio = { viewModel.updateSetting("enable_preview_audio", !enablePreviewAudio) },
                                                modifier = Modifier.width(310.dp)
                                            )
                                        }
                                    } else {
                                        ChannelGridContent(
                                            channels = channels,
                                            currentPrograms = currentPrograms,
                                            nextPrograms = nextPrograms,
                                            channelViewingTimes = channelViewingTimes,
                                            fontSize = fontSize,
                                            listSize = listSize,
                                            uiStyle = uiStyle,
                                            epgProgressStyle = epgProgressStyle,
                                            showChannelNumbers = showChannelNumbers,
                                            cardCornerRadius = cardCornerRadius,
                                            springScale = springScale,
                                            expressiveGlow = expressiveGlow,
                                            motionBlur = motionBlur,
                                            isLoading = isLoading,
                                            onChannelFocused = { focusedPreviewChannel = it },
                                            onChannelClick = onChannelClick,
                                            onChannelLongClick = { showChannelMenu = it },
                                            onPasswordPrompt = { showPasswordDialog = Triple(it, "play", "") },
                                            onUpdateLastChannel = { viewModel.updateSetting("last_channel_url", it) }
                                        )
                                    }
                                }
                            }
                        }
                        else -> {
                            // Folders Display Mode
                            if (selectedFolder == null) {
                                Text(stringResource(R.string.categories), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(16.dp))
                                LazyVerticalGrid(
                                    columns = GridCells.Adaptive(minSize = 160.dp),
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    item {
                                        CategoryFolderCard(
                                            title = "Media Station X",
                                            count = 1,
                                            uiStyle = uiStyle,
                                            isLocked = false,
                                            onClick = {
                                                if (onMsxClick != null) {
                                                    onMsxClick()
                                                }
                                            },
                                            onLongClick = {}
                                        )
                                    }
                                    items(visibleCategories.filter { it != "MSX" && it != "Prisma" }) { category ->
                                        val count = categoryCounts[category] ?: 0
                                        val isFolderLocked = viewModel.isFolderLocked(category)
                                        CategoryFolderCard(
                                            title = category,
                                            count = count,
                                            uiStyle = uiStyle,
                                            isLocked = isFolderLocked,
                                            onClick = {
                                                if (isFolderLocked) {
                                                    showFolderPasswordPrompt = category
                                                } else {
                                                    viewModel.selectFolder(category)
                                                }
                                            },
                                            onLongClick = {
                                                if (category != "All" && category != "Favorites" && category != "Recent") {
                                                    showFolderMenu = category
                                                }
                                            }
                                        )
                                    }
                                }
                            } else {
                                // Inside selected Category Folder
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                                ) {
                                    TextButton(onClick = { viewModel.selectFolder(null) }) {
                                        Icon(Icons.Default.ArrowBack, null)
                                        Spacer(Modifier.width(8.dp))
                                        Text(stringResource(R.string.back_to_folders), fontWeight = FontWeight.Bold)
                                    }
                                    Spacer(Modifier.weight(1f))
                                    Text(getCategoryDisplayName(selectedFolder ?: ""), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }

                                if (selectedCategory == "All" && searchQuery.isEmpty()) {
                                    ContinueWatchingRow(
                                        channels = recentChannels,
                                        viewingTimes = channelViewingTimes,
                                        currentPrograms = currentPrograms,
                                        nextPrograms = nextPrograms,
                                        fontSize = fontSize,
                                        onChannelClick = { channel ->
                                            if (channel.isLocked) {
                                                showPasswordDialog = Triple(channel, "play", "")
                                            } else {
                                                onChannelClick(channel)
                                                viewModel.updateSetting("last_channel_url", channel.url)
                                            }
                                        },
                                        onLongClick = { showChannelMenu = it }
                                    )
                                }

                                if (enableChannelPreview && focusedPreviewChannel != null) {
                                    Row(modifier = Modifier.fillMaxSize()) {
                                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                            ChannelGridContent(
                                                channels = channels,
                                                currentPrograms = currentPrograms,
                                                nextPrograms = nextPrograms,
                                                channelViewingTimes = channelViewingTimes,
                                                fontSize = fontSize,
                                                listSize = listSize,
                                                uiStyle = uiStyle,
                                                epgProgressStyle = epgProgressStyle,
                                                showChannelNumbers = showChannelNumbers,
                                                cardCornerRadius = cardCornerRadius,
                                                springScale = springScale,
                                                expressiveGlow = expressiveGlow,
                                                motionBlur = motionBlur,
                                                isLoading = isLoading,
                                                onChannelFocused = { focusedPreviewChannel = it },
                                                onChannelClick = onChannelClick,
                                                onChannelLongClick = { showChannelMenu = it },
                                                onPasswordPrompt = { showPasswordDialog = Triple(it, "play", "") },
                                                onUpdateLastChannel = { viewModel.updateSetting("last_channel_url", it) }
                                            )
                                        }
                                        ChannelPreviewSidePanel(
                                            channel = focusedPreviewChannel!!,
                                            currentProgram = currentPrograms[focusedPreviewChannel!!.url],
                                            nextProgram = nextPrograms[focusedPreviewChannel!!.url],
                                            bufferingLevel = bufferingLevel,
                                            isAudioEnabled = enablePreviewAudio,
                                            onToggleAudio = { viewModel.updateSetting("enable_preview_audio", !enablePreviewAudio) },
                                            modifier = Modifier.width(310.dp)
                                        )
                                    }
                                } else {
                                    ChannelGridContent(
                                        channels = channels,
                                        currentPrograms = currentPrograms,
                                        nextPrograms = nextPrograms,
                                        channelViewingTimes = channelViewingTimes,
                                        fontSize = fontSize,
                                        listSize = listSize,
                                        uiStyle = uiStyle,
                                        epgProgressStyle = epgProgressStyle,
                                        showChannelNumbers = showChannelNumbers,
                                        cardCornerRadius = cardCornerRadius,
                                        springScale = springScale,
                                        expressiveGlow = expressiveGlow,
                                        motionBlur = motionBlur,
                                        isLoading = isLoading,
                                        onChannelFocused = { focusedPreviewChannel = it },
                                        onChannelClick = onChannelClick,
                                        onChannelLongClick = { showChannelMenu = it },
                                        onPasswordPrompt = { showPasswordDialog = Triple(it, "play", "") },
                                        onUpdateLastChannel = { viewModel.updateSetting("last_channel_url", it) }
                                    )
                                }
                            }
                        }
                    }
                }

                if (topBarPosition == "Right") {
                    controlBarVertical()
                }
            }

        if (showPlaylistMenu) {
            val currentPlaylist = playlists.find { it.isSelected } ?: playlists.firstOrNull()
            InPageDialog(
                onDismissRequest = { showPlaylistMenu = false },
                title = { Text(tr("Выберите плейлист"), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium) },
                text = {
                    LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                        items(playlists) { playlist ->
                            val isSelected = currentPlaylist?.id == playlist.id
                            GroupItem(
                                onClick = {
                                    showPlaylistMenu = false
                                    viewModel.selectPlaylist(playlist.id)
                                }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth().padding(12.dp)
                                ) {
                                    RadioButton(selected = isSelected, onClick = null)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        val itemTitle = if (hideUrl) playlist.name else playlist.url.ifBlank { playlist.name }
                                        val itemSubtitle = if (hideUrl) {
                                            if (!playlist.enabled) tr("Отключен") else null
                                        } else {
                                            playlist.name + (if (!playlist.enabled) " • " + tr("Отключен") else "")
                                        }
                                        Text(
                                            itemTitle,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1
                                        )
                                        if (!itemSubtitle.isNullOrBlank()) {
                                            Text(itemSubtitle, fontSize = 11.sp, color = Color.Gray, maxLines = 1)
                                        }
                                    }
                                    if (playlist.password?.isNotBlank() == true) {
                                        Icon(Icons.Default.Lock, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { showPlaylistMenu = false }) { Text(tr("Отмена")) } }
            )
        }

        if (showQrScannerDialog) {
            QrCodeScannerDialog(
                viewModel = viewModel,
                onDismiss = { showQrScannerDialog = false }
            )
        }

        if (showAddPlaylistDialog) {
            AddDialog(
                title = stringResource(R.string.new_playlist),
                name = tempPlaylistName,
                url = tempPlaylistUrl,
                onName = { tempPlaylistName = it },
                onUrl = { tempPlaylistUrl = it },
                onDismiss = { showAddPlaylistDialog = false },
                onConfirm = {
                    viewModel.addPlaylist(tempPlaylistName, tempPlaylistUrl)
                    showAddPlaylistDialog = false
                },
                isAuto = isAuto
            )
        }

        if (showWifiTransfer) {
            WifiTransferDialog(viewModel = viewModel, onDismiss = { showWifiTransfer = false })
        }

        if (showEpgSearchDialog) {
            var epgQuery by remember { mutableStateOf("") }
            val searchResults by viewModel.searchEpgPrograms(epgQuery).collectAsState(emptyList())
            val timeFormat = SimpleDateFormat("HH:mm, dd MMM", Locale.getDefault())

            InPageDialog(
                onDismissRequest = { showEpgSearchDialog = false },
                title = { Text(stringResource(R.string.epg_search), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium) },
                text = {
                    Column(modifier = Modifier.fillMaxWidth().height(350.dp)) {
                        TextField(
                            value = epgQuery,
                            onValueChange = { epgQuery = it },
                            placeholder = { Text(stringResource(R.string.search)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        LazyColumn(modifier = Modifier.weight(1f)) {
                            items(searchResults) { program ->
                                val matchedChannel = channels.find { it.epgId?.equals(program.channelId, ignoreCase = true) == true || it.name.equals(program.channelId, ignoreCase = true) }
                                Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                    Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(program.title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                            Text("${timeFormat.format(program.start)} | Channel: ${program.channelId}", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                                        }
                                        if (program.endTime <= System.currentTimeMillis() && matchedChannel != null) {
                                            val archiveUrl = CatchupUrlBuilder.build(
                                                liveUrl = matchedChannel.url,
                                                sourceTemplate = matchedChannel.catchupSource,
                                                mode = if (catchupMode == "Auto") (matchedChannel.catchup ?: "Auto") else catchupMode,
                                                startTimeMs = program.startTime,
                                                endTimeMs = program.endTime
                                            )
                                            if (archiveUrl != null) {
                                                TextButton(onClick = {
                                                    showEpgSearchDialog = false
                                                    onChannelClick(matchedChannel.copy(url = archiveUrl, name = "${matchedChannel.name} — ${program.title}"))
                                                }) { Text("Archive") }
                                            }
                                        }
                                        IconButton(onClick = {
                                            EpgReminderManager.scheduleReminder(
                                                context = context,
                                                programTitle = program.title,
                                                channelName = program.channelId,
                                                channelUrl = matchedChannel?.url ?: "",
                                                startTimeMs = program.startTime
                                            )
                                            Toast.makeText(context, context.getString(R.string.reminder_set), Toast.LENGTH_SHORT).show()
                                        }) {
                                            Icon(Icons.Default.NotificationsActive, stringResource(R.string.set_reminder))
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { showEpgSearchDialog = false }) { Text(stringResource(R.string.close)) } }
            )
        }

        if (showChannelMenu != null) {
            val channel = showChannelMenu!!
            var ignoreLongPressRelease by remember(channel.url) { mutableStateOf(true) }
            LaunchedEffect(channel.url) {
                delay(700)
                ignoreLongPressRelease = false
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.75f))
                    .clickable { showChannelMenu = null },
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 8.dp,
                    modifier = Modifier
                        .width(340.dp)
                        .padding(16.dp)
                        .clickable(enabled = false, onClick = {})
                        .onPreviewKeyEvent { event ->
                            val keyCode = event.nativeKeyEvent.keyCode
                            val isConfirm = keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                                    keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER
                            if (isConfirm && event.nativeKeyEvent.action == KeyEvent.ACTION_UP && ignoreLongPressRelease) {
                                ignoreLongPressRelease = false
                                true
                            } else {
                                false
                            }
                        }
                ) {
                    val menuFocusRequester = remember { FocusRequester() }
                    LaunchedEffect(Unit) {
                        delay(100)
                        runCatching { menuFocusRequester.requestFocus() }
                    }

                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
                        ) {
                            IconBadge(
                                icon = Icons.Default.Tv,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                size = 44.dp,
                                shapeName = badgeShape,
                                badgeColorName = badgeColor,
                                rotationEnabled = iconRotationEnabled
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = channel.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!channel.category.isNullOrBlank()) {
                                    Text(
                                        text = getCategoryDisplayName(channel.category),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        TvMenuItem(
                            modifier = Modifier.focusRequester(menuFocusRequester),
                            onClick = { viewModel.toggleFavorite(channel.url); showChannelMenu = null },
                            icon = if (channel.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            text = if (channel.isFavorite) stringResource(R.string.remove_from_favorites) else stringResource(R.string.add_to_favorites),
                            shapeName = badgeShape,
                            badgeColorName = badgeColor
                        )
                        TvMenuItem(
                            onClick = { viewModel.togglePinChannel(channel.url); showChannelMenu = null },
                            icon = Icons.Default.PushPin,
                            text = if (channel.isPinned) stringResource(R.string.unpin_channel) else stringResource(R.string.pin_channel),
                            shapeName = badgeShape,
                            badgeColorName = badgeColor
                        )
                        TvMenuItem(
                            onClick = {
                                if (channel.isLocked) {
                                    showPasswordDialog = Triple(channel, "unlock", "")
                                } else {
                                    showPasswordDialog = Triple(channel, "lock", "")
                                }
                                showChannelMenu = null
                            },
                            icon = if (channel.isLocked) Icons.Default.LockOpen else Icons.Default.Lock,
                            text = if (channel.isLocked) stringResource(R.string.unlock_channel) else stringResource(R.string.lock_channel),
                            shapeName = badgeShape,
                            badgeColorName = badgeColor
                        )
                        if (channel.isLocked) {
                            TvMenuItem(
                                onClick = { showPasswordDialog = Triple(channel, "change_step1", ""); showChannelMenu = null },
                                icon = Icons.Default.Password,
                                text = stringResource(R.string.change_password),
                                shapeName = badgeShape,
                                badgeColorName = badgeColor
                            )
                        }
                        TvMenuItem(
                            onClick = { showMoveChannelDialog = channel; showChannelMenu = null },
                            icon = Icons.Default.SwapVert,
                            text = tr("Передвинуть канал"),
                            shapeName = badgeShape,
                            badgeColorName = badgeColor
                        )
                        TvMenuItem(
                            onClick = { showEpgSchedule = channel; showChannelMenu = null },
                            icon = Icons.Default.List,
                            text = "Full Schedule",
                            shapeName = badgeShape,
                            badgeColorName = badgeColor
                        )
                        Spacer(Modifier.height(4.dp))
                        TvMenuItem(
                            onClick = { showChannelMenu = null },
                            icon = Icons.Default.Close,
                            text = stringResource(R.string.close),
                            shapeName = badgeShape,
                            badgeColorName = badgeColor
                        )
                    }
                }
            }
        }

        if (showPasswordDialog != null) {
            val (channel, action, oldPass) = showPasswordDialog!!
            val channelSavedPass = viewModel.getChannelPassword(channel.url) ?: ""

            val onConfirm = {
                when (action) {
                    "lock" -> {
                        if (tempPassword1.isNotEmpty()) {
                            viewModel.lockChannel(channel.url, tempPassword1)
                            showPasswordDialog = null
                            tempPassword1 = ""
                        }
                    }
                    "play" -> {
                        if (tempPassword1 == channelSavedPass) {
                            onChannelClick(channel)
                            viewModel.updateSetting("last_channel_url", channel.url)
                            showPasswordDialog = null
                            tempPassword1 = ""
                        } else passwordError = true
                    }
                    "unlock" -> {
                        if (viewModel.unlockChannel(channel.url, tempPassword1)) {
                            showPasswordDialog = null
                            tempPassword1 = ""
                        } else passwordError = true
                    }
                    "change_step1" -> {
                        if (tempPassword1 == channelSavedPass) {
                            val currentTemp1 = tempPassword1
                            tempPassword1 = ""
                            showPasswordDialog = Triple(channel, "change_step2", currentTemp1)
                            passwordError = false
                        } else passwordError = true
                    }
                    "change_step2" -> {
                        if (tempPassword1.isNotEmpty()) {
                            viewModel.changeChannelPassword(channel.url, oldPass, tempPassword1)
                            showPasswordDialog = null
                            tempPassword1 = ""
                        }
                    }
                }
            }

            InPageDialog(
                onDismissRequest = { showPasswordDialog = null; tempPassword1 = ""; passwordError = false },
                title = {
                    Text(when(action) {
                        "lock" -> stringResource(R.string.setup_password)
                        "unlock", "play" -> stringResource(R.string.enter_password)
                        "change_step1" -> "Enter current password"
                        "change_step2" -> "Enter new password"
                        else -> ""
                    })
                },
                text = {
                    Column {
                        TextField(
                            value = tempPassword1,
                            onValueChange = { tempPassword1 = it },
                            label = { Text(stringResource(R.string.password)) },
                            isError = passwordError,
                            modifier = Modifier.fillMaxWidth().onKeyEvent {
                                if (it.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER || it.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER) {
                                    if (it.nativeKeyEvent.action == KeyEvent.ACTION_UP) onConfirm()
                                    true
                                } else false
                            },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { onConfirm() })
                        )
                        if (passwordError) {
                            Text(stringResource(R.string.incorrect_password), color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = onConfirm) { Text("OK") }
                },
                dismissButton = {
                    TextButton(onClick = { showPasswordDialog = null; tempPassword1 = ""; passwordError = false }) { Text(stringResource(R.string.cancel)) }
                }
            )
        }

        if (showEpgSchedule != null) {
            val channel = showEpgSchedule!!
            val schedule by viewModel.getChannelSchedule(channel.url).collectAsState(emptyList())
            val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

            InPageDialog(
                onDismissRequest = { showEpgSchedule = null },
                title = { Text("Schedule: ${channel.name}") },
                text = {
                    if (schedule.isEmpty()) {
                        Text("No programme information")
                    } else {
                        LazyColumn(modifier = Modifier.height(400.dp)) {
                            items(schedule) { program ->
                                Column(modifier = Modifier.padding(vertical = 8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(timeFormat.format(program.start), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                        Spacer(Modifier.width(8.dp))
                                        Text(program.title, fontWeight = FontWeight.Medium)
                                        Spacer(Modifier.weight(1f))
                                        if (program.endTime <= System.currentTimeMillis()) {
                                            val archiveUrl = CatchupUrlBuilder.build(
                                                liveUrl = channel.url,
                                                sourceTemplate = channel.catchupSource,
                                                mode = if (catchupMode == "Auto") (channel.catchup ?: "Auto") else catchupMode,
                                                startTimeMs = program.startTime,
                                                endTimeMs = program.endTime
                                            )
                                            if (archiveUrl != null) {
                                                TextButton(onClick = {
                                                    showEpgSchedule = null
                                                    onChannelClick(channel.copy(url = archiveUrl, name = "${channel.name} — ${program.title}"))
                                                }) { Text("Archive") }
                                            }
                                        }
                                        IconButton(onClick = {
                                            EpgReminderManager.scheduleReminder(
                                                context = context,
                                                programTitle = program.title,
                                                channelName = channel.name,
                                                channelUrl = channel.url,
                                                startTimeMs = program.startTime
                                            )
                                            Toast.makeText(context, context.getString(R.string.reminder_set), Toast.LENGTH_SHORT).show()
                                        }) {
                                            Icon(Icons.Default.NotificationsActive, stringResource(R.string.set_reminder))
                                        }
                                    }
                                    if (program.description?.isNotEmpty() == true) {
                                        Text(program.description, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { showEpgSchedule = null }) { Text(stringResource(R.string.close)) } }
            )
        }

        if (showMoveChannelDialog != null) {
            val ch = showMoveChannelDialog!!
            val currentIdx = channels.indexOfFirst { it.url == ch.url }
            var targetPosText by remember(ch.url) { mutableStateOf((currentIdx + 1).coerceAtLeast(1).toString()) }

            InPageDialog(
                onDismissRequest = { showMoveChannelDialog = null },
                title = { Text(tr("Передвинуть канал: {0}", ch.name)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(tr("Текущая позиция: #{0} из {1}", currentIdx + 1, channels.size), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = targetPosText,
                            onValueChange = { targetPosText = it },
                            label = { Text(tr("Новая позиция (номер в списке)")) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.moveChannel(ch.url, 0)
                                    showMoveChannelDialog = null
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text(tr("В начало ⤒")) }
                            OutlinedButton(
                                onClick = {
                                    val newPos = (currentIdx - 1).coerceAtLeast(0)
                                    viewModel.moveChannel(ch.url, newPos)
                                    showMoveChannelDialog = null
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text(tr("Вверх ↑")) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = {
                                    val newPos = currentIdx + 1
                                    viewModel.moveChannel(ch.url, newPos)
                                    showMoveChannelDialog = null
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text(tr("Вниз ↓")) }
                            OutlinedButton(
                                onClick = {
                                    viewModel.moveChannel(ch.url, (channels.size - 1).coerceAtLeast(0))
                                    showMoveChannelDialog = null
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text(tr("В конец ⤓")) }
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        val newPos = (targetPosText.toIntOrNull() ?: 1) - 1
                        viewModel.moveChannel(ch.url, newPos)
                        showMoveChannelDialog = null
                    }) { Text(tr("Передвинуть")) }
                },
                dismissButton = {
                    TextButton(onClick = { showMoveChannelDialog = null }) { Text(tr("Отмена")) }
                }
            )
        }

        if (showFolderMenu != null) {
            val folderName = showFolderMenu!!
            val isLocked = viewModel.isFolderLocked(folderName)
            var ignoreLongPressRelease by remember(folderName) { mutableStateOf(true) }
            LaunchedEffect(folderName) {
                delay(700)
                ignoreLongPressRelease = false
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.75f))
                    .clickable { showFolderMenu = null },
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 8.dp,
                    modifier = Modifier
                        .width(340.dp)
                        .padding(16.dp)
                        .clickable(enabled = false, onClick = {})
                        .onPreviewKeyEvent { event ->
                            val keyCode = event.nativeKeyEvent.keyCode
                            val isConfirm = keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                                    keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER
                            if (isConfirm && event.nativeKeyEvent.action == KeyEvent.ACTION_UP && ignoreLongPressRelease) {
                                ignoreLongPressRelease = false
                                true
                            } else {
                                false
                            }
                        }
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
                        ) {
                            IconBadge(
                                icon = Icons.Default.Folder,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                size = 44.dp,
                                shapeName = badgeShape,
                                badgeColorName = badgeColor,
                                rotationEnabled = iconRotationEnabled
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = getCategoryDisplayName(folderName),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isLocked) tr("Папка заблокирована") else tr("Категория каналов"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        TvMenuItem(
                            onClick = {
                                showMoveFolderDialog = folderName
                                showFolderMenu = null
                            },
                            icon = Icons.Default.SwapVert,
                            text = tr("Передвинуть категорию"),
                            shapeName = badgeShape,
                            badgeColorName = badgeColor
                        )

                        TvMenuItem(
                            onClick = {
                                if (isLocked) {
                                    folderToUnlock = folderName
                                    showFolderPasswordPrompt = folderName
                                } else {
                                    showFolderLockDialog = folderName
                                }
                                showFolderMenu = null
                            },
                            icon = if (isLocked) Icons.Default.LockOpen else Icons.Default.Lock,
                            text = if (isLocked) tr("Снять пароль с папки") else tr("Запаролить папку"),
                            shapeName = badgeShape,
                            badgeColorName = badgeColor
                        )

                        TvMenuItem(
                            onClick = {
                                viewModel.toggleHideCategory(folderName)
                                showFolderMenu = null
                            },
                            icon = Icons.Default.VisibilityOff,
                            text = tr("Скрыть категорию"),
                            shapeName = badgeShape,
                            badgeColorName = badgeColor
                        )

                        Spacer(Modifier.height(4.dp))
                        TvMenuItem(
                            onClick = { showFolderMenu = null },
                            icon = Icons.Default.Close,
                            text = tr("Закрыть"),
                            shapeName = badgeShape,
                            badgeColorName = badgeColor
                        )
                    }
                }
            }
        }

        if (showMoveFolderDialog != null) {
            val folder = showMoveFolderDialog!!
            val visibleCats = visibleCategories.filterNot { it in listOf("All", "Favorites", "Recent") }
            val currentIdx = visibleCats.indexOf(folder)
            var targetPosText by remember(folder) { mutableStateOf((currentIdx + 1).coerceAtLeast(1).toString()) }

            InPageDialog(
                onDismissRequest = { showMoveFolderDialog = null },
                title = { Text(tr("Передвинуть категорию: {0}", getCategoryDisplayName(folder))) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(tr("Текущая позиция: #{0}", currentIdx + 1), style = MaterialTheme.typography.bodyMedium)
                        OutlinedTextField(
                            value = targetPosText,
                            onValueChange = { targetPosText = it },
                            label = { Text(tr("Новая позиция")) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val newPos = (currentIdx - 1).coerceAtLeast(0)
                                    viewModel.moveCategory(folder, newPos)
                                    showMoveFolderDialog = null
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text(tr("Вверх ↑")) }
                            OutlinedButton(
                                onClick = {
                                    val newPos = currentIdx + 1
                                    viewModel.moveCategory(folder, newPos)
                                    showMoveFolderDialog = null
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text(tr("Вниз ↓")) }
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        val newPos = (targetPosText.toIntOrNull() ?: 1) - 1
                        viewModel.moveCategory(folder, newPos)
                        showMoveFolderDialog = null
                    }) { Text(tr("Передвинуть")) }
                },
                dismissButton = {
                    TextButton(onClick = { showMoveFolderDialog = null }) { Text(tr("Отмена")) }
                }
            )
        }

        if (showFolderLockDialog != null) {
            val folder = showFolderLockDialog!!
            var passText by remember { mutableStateOf("") }

            InPageDialog(
                onDismissRequest = { showFolderLockDialog = null },
                title = { Text(tr("Запаролить папку: {0}", getCategoryDisplayName(folder))) },
                text = {
                    OutlinedTextField(
                        value = passText,
                        onValueChange = { passText = it },
                        label = { Text(tr("Введите новый пароль для папки")) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    Button(onClick = {
                        if (passText.isNotBlank()) {
                            viewModel.lockFolder(folder, passText)
                            Toast.makeText(context, tr("Папка запаролена"), Toast.LENGTH_SHORT).show()
                        }
                        showFolderLockDialog = null
                    }) { Text(tr("Установить пароль")) }
                },
                dismissButton = {
                    TextButton(onClick = { showFolderLockDialog = null }) { Text(tr("Отмена")) }
                }
            )
        }

        if (showFolderPasswordPrompt != null) {
            val folder = showFolderPasswordPrompt!!
            val expectedPass = viewModel.getFolderPassword(folder) ?: ""
            var passInput by remember { mutableStateOf("") }
            var passError by remember { mutableStateOf(false) }

            InPageDialog(
                onDismissRequest = {
                    showFolderPasswordPrompt = null
                    folderToUnlock = null
                },
                title = { Text(if (folderToUnlock == folder) tr("Введите пароль для снятия защиты") else tr("Папка защищена паролем")) },
                text = {
                    Column {
                        Text(getCategoryDisplayName(folder), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = passInput,
                            onValueChange = { passInput = it; passError = false },
                            label = { Text(tr("Пароль")) },
                            singleLine = true,
                            isError = passError,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (passError) {
                            Text(tr("Неверный пароль"), color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        if (passInput == expectedPass) {
                            if (folderToUnlock == folder) {
                                viewModel.unlockFolder(folder)
                                Toast.makeText(context, tr("Пароль с папки снят"), Toast.LENGTH_SHORT).show()
                                folderToUnlock = null
                            } else {
                                viewModel.selectFolder(folder)
                                viewModel.selectCategory(folder)
                            }
                            showFolderPasswordPrompt = null
                        } else {
                            passError = true
                        }
                    }) { Text("OK") }
                },
                dismissButton = {
                    TextButton(onClick = {
                        showFolderPasswordPrompt = null
                        folderToUnlock = null
                    }) { Text(tr("Отмена")) }
                }
            )
        }

        if (showCarKeyboardDialog) {
            CarOnScreenKeyboardDialog(
                initialText = searchQuery,
                onDismiss = { showCarKeyboardDialog = false },
                onConfirm = { query ->
                    isSearchExpanded = true
                    viewModel.updateSearchQuery(query)
                }
            )
        }
    }
}
}
}

    @OptIn(ExperimentalFoundationApi::class)
    @Composable
    internal fun CategoryFolderCard(
        title: String,
        count: Int,
        uiStyle: String,
        isLocked: Boolean = false,
        onClick: () -> Unit,
        onLongClick: () -> Unit = {}
    ) {
        var isFocused by remember { mutableStateOf(false) }
        var isLongPressHandled by remember { mutableStateOf(false) }
        var isOkKeyDown by remember { mutableStateOf(false) }
        var longPressJob by remember { mutableStateOf<Job?>(null) }
        val keyScope = rememberCoroutineScope()
        val cardShape = if (uiStyle == "LiquidGlass") RoundedCornerShape(24.dp) else MaterialTheme.shapes.medium

        Surface(
            shape = cardShape,
            tonalElevation = if (uiStyle == "LiquidGlass") 0.dp else (if (isFocused) 8.dp else 1.dp),
            color = if (uiStyle == "LiquidGlass") Color.White.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
                .onFocusChanged { isFocused = it.isFocused }
                .scale(if (isFocused) 1.08f else 1f)
                .border(
                    width = if (isFocused) 3.dp else (if (uiStyle == "LiquidGlass") 1.dp else 0.dp),
                    color = if (isFocused) MaterialTheme.colorScheme.primary else (if (uiStyle == "LiquidGlass") Color.White.copy(alpha = 0.30f) else Color.Transparent),
                    shape = cardShape
                )
                .focusable()
                .onPreviewKeyEvent { event ->
                    val keyCode = event.nativeKeyEvent.keyCode
                    val isConfirm = keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                            keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER
                    if (!isConfirm) return@onPreviewKeyEvent false
                    when (event.nativeKeyEvent.action) {
                        KeyEvent.ACTION_DOWN -> {
                            if (!isOkKeyDown) {
                                isOkKeyDown = true
                                isLongPressHandled = false
                                longPressJob?.cancel()
                                longPressJob = keyScope.launch {
                                    delay(550)
                                    if (isOkKeyDown && !isLongPressHandled) {
                                        isLongPressHandled = true
                                        onLongClick()
                                    }
                                }
                            }
                            true
                        }
                        KeyEvent.ACTION_UP -> {
                            isOkKeyDown = false
                            longPressJob?.cancel()
                            longPressJob = null
                            if (!isLongPressHandled) onClick()
                            true
                        }
                        else -> true
                    }
                }
                .combinedClickable(
                    onClick = { if (!isLongPressHandled) onClick() },
                    onLongClick = onLongClick
                )
        ) {
            Column(
                modifier = Modifier.padding(12.dp).fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(contentAlignment = Alignment.TopEnd) {
                    Icon(
                        imageVector = when(title) {
                            "Favorites" -> Icons.Default.Favorite
                            "Recent" -> Icons.Default.History
                            else -> Icons.Default.Folder
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp)
                    )
                    if (isLocked) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = Color.Gray,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(getCategoryDisplayName(title), fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
                Text(stringResource(R.string.folder_channels_count, count), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    @Composable
    fun TvMenuItem(
        onClick: () -> Unit,
        icon: androidx.compose.ui.graphics.vector.ImageVector,
        text: String,
        modifier: Modifier = Modifier,
        shapeName: String = "Cookie",
        badgeColorName: String = "Purple",
        rotationEnabled: Boolean = false
    ) {
        var isFocused by remember { mutableStateOf(false) }
        var isKeyDownOnMe by remember { mutableStateOf(false) }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (isFocused) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 3.dp)
                .onFocusChanged { isFocused = it.isFocused }
                .scale(if (isFocused) 1.03f else 1f)
                .border(
                    width = if (isFocused) 2.dp else 0.dp,
                    color = if (isFocused) MaterialTheme.colorScheme.primary else Color.Transparent,
                    shape = RoundedCornerShape(16.dp)
                )
                .onPreviewKeyEvent { event ->
                    val keyCode = event.nativeKeyEvent.keyCode
                    val isConfirm = keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                            keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER
                    if (!isConfirm) return@onPreviewKeyEvent false
                    when (event.nativeKeyEvent.action) {
                        KeyEvent.ACTION_DOWN -> {
                            isKeyDownOnMe = true
                            true
                        }
                        KeyEvent.ACTION_UP -> {
                            if (isKeyDownOnMe) {
                                isKeyDownOnMe = false
                                onClick()
                            }
                            true
                        }
                        else -> true
                    }
                }
                .clickable { onClick() }
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                IconBadge(
                    icon = icon,
                    containerColor = if (isFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (isFocused) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    size = 36.dp,
                    shapeName = shapeName,
                    badgeColorName = badgeColorName,
                    rotationEnabled = rotationEnabled
                )
                Text(
                    text = text,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isFocused) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                    fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    fun channelGridCells(mode: String): GridCells = when (mode) {
        "SimpleList", "CompactList", "CompactList2" -> GridCells.Fixed(1)
        "SideBySide", "SideBySideLarge", "SideBySideHuge" -> GridCells.Fixed(2)
        "SideBySideSmall" -> GridCells.Fixed(3)
        "NarrowCards" -> GridCells.Fixed(4)
        "SmallCards" -> GridCells.Adaptive(minSize = 112.dp)
        "LargeCards" -> GridCells.Adaptive(minSize = 220.dp)
        "Compact" -> GridCells.Adaptive(minSize = 140.dp)
        "Large" -> GridCells.Adaptive(minSize = 220.dp)
        else -> GridCells.Adaptive(minSize = 160.dp)
    }

    @OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
    @Composable
    fun ChannelCard(
        channel: IptvChannel,
        currentProgram: EpgProgram?,
        nextProgram: EpgProgram?,
        viewingTime: Long,
        fontSize: Float,
        listSize: String,
        uiStyle: String,
        epgProgressStyle: String = "Wavy",
        channelNumber: Int? = null,
        cornerRadius: Int = 22,
        scaleIntensity: Float = 1.08f,
        glowEnabled: Boolean = true,
        onFocus: (() -> Unit)? = null,
        onClick: () -> Unit,
        onLongClick: () -> Unit
    ) {
        val isListLayout = listSize in listOf("SimpleList", "CompactList", "CompactList2")
        val height = when (listSize) {
            "SimpleList" -> 88.dp
            "CompactList" -> 68.dp
            "CompactList2" -> 54.dp
            "Compact" -> 160.dp
            "Large", "LargeCards" -> 220.dp
            "SmallCards" -> 138.dp
            "NarrowCards" -> 118.dp
            "SideBySideSmall" -> 132.dp
            "SideBySideLarge" -> 220.dp
            "SideBySideHuge" -> 270.dp
            else -> 185.dp
        }
        val cardShape = when (listSize) {
            "NarrowCards" -> RoundedCornerShape(6.dp)
            "SmallCards", "SideBySideSmall" -> RoundedCornerShape(10.dp)
            "LargeCards", "SideBySideLarge", "SideBySideHuge" -> RoundedCornerShape(cornerRadius.dp)
            else -> if (uiStyle == "LiquidGlass") RoundedCornerShape(24.dp) else RoundedCornerShape(cornerRadius.dp)
        }
        val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
        var isFocused by remember { mutableStateOf(false) }
        var isLongPressHandled by remember { mutableStateOf(false) }
        var isOkKeyDown by remember { mutableStateOf(false) }
        var longPressJob by remember { mutableStateOf<Job?>(null) }
        val keyScope = rememberCoroutineScope()

        Surface(
            shape = cardShape,
            tonalElevation = if (uiStyle == "LiquidGlass") 0.dp else (if (isFocused) 8.dp else 1.dp),
            color = if (uiStyle == "LiquidGlass") Color.White.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .then(if (isListLayout) Modifier.height(height) else Modifier.height(height))
                .onFocusChanged {
                    isFocused = it.isFocused
                    if (it.isFocused) onFocus?.invoke()
                }
                .scale(if (isFocused) scaleIntensity else 1f)
                .border(
                    width = if (isFocused && glowEnabled) 3.dp else (if (uiStyle == "LiquidGlass") 1.dp else 0.dp),
                    color = if (isFocused && glowEnabled) MaterialTheme.colorScheme.primary else (if (uiStyle == "LiquidGlass") Color.White.copy(alpha = 0.30f) else Color.Transparent),
                    shape = cardShape
                )
                // Handle remote OK before clickable semantics. Some TV remotes do not
                // emit repeat events, so use a timer rather than relying on repeatCount.
                .focusable()
                .onPreviewKeyEvent { event ->
                    val keyCode = event.nativeKeyEvent.keyCode
                    val isConfirm = keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                            keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER
                    if (!isConfirm) return@onPreviewKeyEvent false
                    when (event.nativeKeyEvent.action) {
                        KeyEvent.ACTION_DOWN -> {
                            if (!isOkKeyDown) {
                                isOkKeyDown = true
                                isLongPressHandled = false
                                longPressJob?.cancel()
                                longPressJob = keyScope.launch {
                                    delay(550)
                                    if (isOkKeyDown && !isLongPressHandled) {
                                        isLongPressHandled = true
                                        onLongClick()
                                    }
                                }
                            }
                            true
                        }
                        KeyEvent.ACTION_UP -> {
                            isOkKeyDown = false
                            longPressJob?.cancel()
                            longPressJob = null
                            // Keep the long-press flag until the next ACTION_DOWN so a
                            // combinedClickable release cannot trigger a normal click and close the menu.
                            if (!isLongPressHandled) onClick()
                            true
                        }
                        else -> true
                    }
                }
                .combinedClickable(
                    onClick = {
                        onFocus?.invoke()
                        if (!isLongPressHandled) onClick()
                    },
                    onLongClick = onLongClick
                )
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (isListLayout) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = if (listSize == "CompactList2") 5.dp else 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AsyncImage(
                            model = channel.logoUrl,
                            contentDescription = null,
                            modifier = Modifier.size(if (listSize == "CompactList2") 34.dp else 48.dp),
                            contentScale = ContentScale.Fit
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                            val displayName = if (channelNumber != null) "#$channelNumber ${channel.name}" else channel.name
                            Text(displayName, maxLines = 1, fontSize = (if (listSize == "CompactList2") fontSize - 2 else fontSize).sp, fontWeight = FontWeight.Bold)
                            if (channel.isLocked) {
                                Text("🔒", fontSize = 10.sp)
                            } else if (currentProgram != null) {
                                Text(currentProgram.title, maxLines = 1, fontSize = (fontSize - 3).coerceAtLeast(8f).sp, color = MaterialTheme.colorScheme.primary)
                                if (listSize != "CompactList2") Text("${timeFormat.format(currentProgram.start)} - ${timeFormat.format(currentProgram.stop)}", fontSize = (fontSize - 5).coerceAtLeast(8f).sp, color = Color.Gray)
                            } else if (listSize == "SimpleList") {
                                Text(stringResource(R.string.no_program_info), maxLines = 1, fontSize = (fontSize - 3).coerceAtLeast(8f).sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (channel.isFavorite) Icon(Icons.Default.Favorite, null, tint = Color.Red, modifier = Modifier.size(14.dp))
                        if (channel.isPinned) Icon(Icons.Default.PushPin, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                    }
                } else {
                    Column(modifier = Modifier.padding(if (listSize == "NarrowCards") 4.dp else 8.dp).fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .heightIn(max = if (listSize == "Compact") 48.dp else 75.dp)
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            AsyncImage(
                                model = channel.logoUrl,
                                contentDescription = null,
                                modifier = Modifier.fillMaxSize().padding(8.dp),
                                contentScale = ContentScale.Fit
                            )
                            val chCatchup = channel.catchup?.trim()?.lowercase(Locale.ROOT)
                            val isExplicitlyDisabled = chCatchup == "none" || chCatchup == "0" || chCatchup == "false"
                            val hasCatchup = !isExplicitlyDisabled && (
                                    !channel.catchupSource.isNullOrBlank() ||
                                            !channel.catchup.isNullOrBlank() ||
                                            (channel.catchupDays != null && channel.catchupDays > 0)
                                    )
                            if (hasCatchup) {
                                Surface(
                                    modifier = Modifier.align(Alignment.TopStart).padding(4.dp).size(18.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                    shape = RoundedCornerShape(5.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.History,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = if (channelNumber != null) "#$channelNumber ${channel.name}" else channel.name,
                            style = MaterialTheme.typography.titleSmall.copy(fontSize = fontSize.sp),
                            maxLines = 1,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        if (channel.isLocked) {
                            Icon(Icons.Default.Lock, null, tint = Color.Gray, modifier = Modifier.size(16.dp))
                        } else if (currentProgram != null) {
                            val now = System.currentTimeMillis()
                            val total = (currentProgram.endTime - currentProgram.startTime).toFloat()
                            val progress = if (total > 0) (now - currentProgram.startTime) / total else 0f

                            Text(
                                text = currentProgram.title,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = (fontSize - 2).sp),
                                maxLines = 1,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${timeFormat.format(currentProgram.start)} - ${timeFormat.format(currentProgram.stop)}",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = (fontSize - 4).sp),
                                color = Color.Gray
                            )

                            EpgProgressBar(
                                progress = progress.coerceIn(0f, 1f),
                                style = epgProgressStyle,
                                modifier = Modifier.fillMaxWidth().height(6.dp).padding(vertical = 1.dp),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )

                            if (nextProgram != null) {
                                Text(
                                    text = "Next: ${nextProgram.title}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = (fontSize - 4).sp),
                                    maxLines = 1,
                                    color = Color.Gray
                                )
                            }
                        } else {
                            Text(
                                text = "No programme information",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = (fontSize - 2).sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (viewingTime > 0) {
                    val hours = viewingTime / 3600
                    val minutes = (viewingTime % 3600) / 60
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                        shape = CircleShape,
                        modifier = Modifier.align(Alignment.Center)
                    ) {
                        Text(
                            text = String.format(Locale.US, "⏱ %02d:%02d h", hours, minutes),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Row(modifier = Modifier.align(Alignment.TopEnd).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (channel.isPinned) {
                        Icon(Icons.Default.PushPin, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    }
                    if (channel.isFavorite) {
                        Icon(Icons.Default.Favorite, null, tint = Color.Red, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }

@Composable
private fun ChannelGridContent(
    channels: List<IptvChannel>,
    currentPrograms: Map<String, EpgProgram?>,
    nextPrograms: Map<String, EpgProgram?>,
    channelViewingTimes: Map<String, Long>,
    fontSize: Float,
    listSize: String,
    uiStyle: String,
    epgProgressStyle: String,
    showChannelNumbers: Boolean,
    cardCornerRadius: Int,
    springScale: Float,
    expressiveGlow: Boolean,
    motionBlur: Boolean = false,
    isLoading: Boolean,
    onChannelFocused: ((IptvChannel) -> Unit)? = null,
    onChannelClick: (IptvChannel) -> Unit,
    onChannelLongClick: (IptvChannel) -> Unit,
    onPasswordPrompt: (IptvChannel) -> Unit,
    onUpdateLastChannel: (String) -> Unit
) {
    val isAuto = LocalIsAuto.current
    if (isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { ExpressiveLoadingIndicator(size = 72.dp) }
    } else {
        val gridState = rememberLazyGridState()
        val isScrolling = gridState.isScrollInProgress
        val gridColumns = channelGridCells(listSize)
        LazyVerticalGrid(
            state = gridState,
            columns = gridColumns,
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (motionBlur && isScrolling && !isAuto) {
                        Modifier
                            .graphicsLayer { alpha = 0.70f }
                            .blur(28.dp)
                    } else Modifier
                ),
            contentPadding = PaddingValues(8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(
                items = channels,
                key = { index, channel -> channel.url.ifBlank { "${channel.name}_$index" } }
            ) { index, channel ->
                ChannelCard(
                    channel = channel,
                    currentProgram = currentPrograms[channel.url],
                    nextProgram = nextPrograms[channel.url],
                    viewingTime = channelViewingTimes[channel.url] ?: 0L,
                    fontSize = fontSize,
                    listSize = listSize,
                    uiStyle = uiStyle,
                    epgProgressStyle = epgProgressStyle,
                    channelNumber = if (showChannelNumbers) index + 1 else null,
                    cornerRadius = cardCornerRadius,
                    scaleIntensity = springScale,
                    glowEnabled = expressiveGlow,
                    onFocus = { onChannelFocused?.invoke(channel) },
                    onClick = { 
                        if (channel.isLocked) {
                            onPasswordPrompt(channel)
                        } else {
                            onChannelClick(channel)
                            onUpdateLastChannel(channel.url)
                        }
                    },
                    onLongClick = { onChannelLongClick(channel) }
                )
            }
        }
    }
}

@Composable
internal fun ContinueWatchingRow(
        channels: List<IptvChannel>,
        viewingTimes: Map<String, Long>,
        currentPrograms: Map<String, EpgProgram?>,
        nextPrograms: Map<String, EpgProgram?>,
        fontSize: Float,
        onChannelClick: (IptvChannel) -> Unit,
        onLongClick: (IptvChannel) -> Unit
    ) {
        val items = com.kraftplay.openiptv.util.continueWatchingChannels(channels, viewingTimes)
        if (items.isEmpty()) return
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
            Text(
                text = stringResource(R.string.continue_watching),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(items, key = { it.url }) { channel ->
                    Box(modifier = Modifier.width(200.dp)) {
                        ChannelCard(
                            channel = channel,
                            currentProgram = currentPrograms[channel.url],
                            nextProgram = nextPrograms[channel.url],
                            viewingTime = viewingTimes[channel.url] ?: 0L,
                            fontSize = fontSize,
                            listSize = "Compact",
                            uiStyle = "Material",
                            onClick = { onChannelClick(channel) },
                            onLongClick = { onLongClick(channel) }
                        )
                    }
                }
            }
        }
    }

@Composable
fun ChannelPreviewSidePanel(
    channel: IptvChannel,
    currentProgram: EpgProgram?,
    nextProgram: EpgProgram?,
    bufferingLevel: String = "Standard",
    isAudioEnabled: Boolean = false,
    onToggleAudio: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var debouncedChannel by remember { mutableStateOf<IptvChannel?>(null) }

    LaunchedEffect(channel.url) {
        kotlinx.coroutines.delay(300)
        debouncedChannel = channel
    }

    Surface(
        modifier = modifier
            .fillMaxHeight()
            .padding(start = 6.dp, end = 8.dp, top = 4.dp, bottom = 8.dp),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 6.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!channel.logoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = channel.logoUrl,
                        contentDescription = channel.name,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp)),
                        contentScale = ContentScale.Fit
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.Tv,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = channel.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!channel.category.isNullOrBlank()) {
                        Text(
                            text = channel.category,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(175.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                val currentDebounced = debouncedChannel
                if (currentDebounced != null) {
                    val previewPlayer = remember(currentDebounced.url) {
                        com.kraftplay.openiptv.service.SharedPlayerManager.getOrCreatePlayer(context, bufferingLevel)
                    }
                    LaunchedEffect(previewPlayer, isAudioEnabled) {
                        previewPlayer.volume = if (isAudioEnabled) 1f else 0f
                    }
                    DisposableEffect(currentDebounced.url) {
                        com.kraftplay.openiptv.service.SharedPlayerManager.playStream(
                            context,
                            currentDebounced.url,
                            currentDebounced,
                            emptyList(),
                            bufferingLevel
                        )
                        onDispose {}
                    }
                    AndroidView(
                        factory = { ctx ->
                            androidx.media3.ui.PlayerView(ctx).apply {
                                player = previewPlayer
                                useController = false
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (currentProgram != null) {
                    Text(
                        text = tr("В эфире:"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = currentProgram.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    val now = System.currentTimeMillis()
                    val total = (currentProgram.endTime - currentProgram.startTime).coerceAtLeast(1)
                    val elapsed = (now - currentProgram.startTime).coerceIn(0, total)
                    val progress = elapsed.toFloat() / total

                    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            timeFmt.format(Date(currentProgram.startTime)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            timeFmt.format(Date(currentProgram.endTime)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape)
                    )

                    if (!currentProgram.description.isNullOrBlank()) {
                        Text(
                            text = currentProgram.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Text(
                        text = tr("Нет данных телепрограммы"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (nextProgram != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${tr("Следующая:")} ${nextProgram.title}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.height(2.dp))
            OutlinedButton(
                onClick = onToggleAudio,
                modifier = Modifier.fillMaxWidth().height(42.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = if (isAudioEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isAudioEnabled) tr("Звук в предпросмотре: Вкл") else tr("Звук в предпросмотре: Выкл"),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}