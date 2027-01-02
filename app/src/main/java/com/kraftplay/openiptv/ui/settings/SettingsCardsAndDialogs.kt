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
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.sp
import com.kraftplay.openiptv.R
import com.kraftplay.openiptv.lsposed.LSPosedStatus
import com.kraftplay.openiptv.model.CustomThemeConfig
import com.kraftplay.openiptv.model.EpgSource
import com.kraftplay.openiptv.model.Playlist
import com.kraftplay.openiptv.viewmodel.MainViewModel
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL

@Composable
fun PlaylistCard(
    name: String,
    url: String,
    selected: Boolean,
    channelCount: Int,
    enabled: Boolean = true,
    hasPassword: Boolean = false,
    onSelect: () -> Unit,
    onRefresh: (() -> Unit)? = null,
    onSettings: () -> Unit,
    onDelete: () -> Unit,
    badgeShape: String = "Cookie",
    badgeColor: String = "Purple",
    iconRotationEnabled: Boolean = false
) {
    var isCardActionFocused by remember { mutableStateOf(false) }
    var isRefreshFocused by remember { mutableStateOf(false) }
    var isSettingsFocused by remember { mutableStateOf(false) }
    var isDeleteFocused by remember { mutableStateOf(false) }

    GroupItem(onClick = null) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(88.dp)
                .onFocusChanged { isCardActionFocused = it.hasFocus }
                .then(
                    if (isCardActionFocused) {
                        Modifier.border(
                            width = 1.5.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(22.dp)
                        )
                    } else Modifier
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconBadge(
                icon = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.ListAlt,
                containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                shapeName = badgeShape,
                badgeColorName = badgeColor,
                rotationEnabled = iconRotationEnabled
            )
            Spacer(Modifier.width(14.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .focusProperties { canFocus = false }
                    .clickable(onClick = onSelect),
                verticalArrangement = Arrangement.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = name,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (enabled) MaterialTheme.colorScheme.onSurface else Color.Gray,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (!enabled) {
                        Text(" (${tr("Отключен")})", color = Color.Gray, fontSize = 12.sp, maxLines = 1, modifier = Modifier.padding(start = 4.dp))
                    }
                    if (hasPassword) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp).padding(start = 4.dp))
                    }
                }
                if (enabled && channelCount > 0) {
                    Text(
                        text = "$channelCount ${tr("каналов")}",
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (url.isNotEmpty()) {
                    Text(
                        text = url,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (onRefresh != null) {
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier
                        .onFocusChanged { isRefreshFocused = it.isFocused }
                        .then(
                            if (isRefreshFocused) {
                                Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))
                                    .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
                            } else Modifier
                        )
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = tr("Обновить"), tint = MaterialTheme.colorScheme.primary)
                }
            }
            IconButton(
                onClick = onSettings,
                modifier = Modifier
                    .onFocusChanged { isSettingsFocused = it.isFocused }
                    .then(
                        if (isSettingsFocused) {
                            Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))
                                .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
                        } else Modifier
                    )
            ) {
                Icon(Icons.Default.Settings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .onFocusChanged { isDeleteFocused = it.isFocused }
                    .then(
                        if (isDeleteFocused) {
                            Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.error.copy(alpha = 0.22f))
                                .border(2.dp, MaterialTheme.colorScheme.error, RoundedCornerShape(12.dp))
                        } else Modifier
                    )
            ) {
                Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
fun EpgCard(
    name: String,
    url: String,
    enabled: Boolean = true,
    hasPassword: Boolean = false,
    onRefresh: (() -> Unit)? = null,
    onSettings: () -> Unit,
    onDelete: () -> Unit,
    badgeShape: String = "Cookie",
    badgeColor: String = "Purple",
    iconRotationEnabled: Boolean = false
) {
    GroupItem {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(76.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconBadge(
                icon = Icons.Rounded.Tv,
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                shapeName = badgeShape,
                badgeColorName = badgeColor,
                rotationEnabled = iconRotationEnabled
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = name,
                        fontWeight = FontWeight.Bold,
                        color = if (enabled) MaterialTheme.colorScheme.onSurface else Color.Gray,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (!enabled) {
                        Text(" (${tr("Отключен")})", color = Color.Gray, fontSize = 12.sp, maxLines = 1, modifier = Modifier.padding(start = 4.dp))
                    }
                    if (hasPassword) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp).padding(start = 4.dp))
                    }
                }
                Text(
                    text = url,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (onRefresh != null) {
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Rounded.Refresh, contentDescription = tr("Обновить"), tint = MaterialTheme.colorScheme.primary)
                }
            }
            IconButton(onClick = onSettings) {
                Icon(Icons.Default.Settings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
fun ItemSettingsDialog(
    title: String,
    name: String,
    url: String,
    enabled: Boolean,
    password: String,
    autoUpdateInterval: String,
    userAgent: String = "",
    onDismiss: () -> Unit,
    onSave: (name: String, url: String, enabled: Boolean, password: String, interval: String, userAgent: String) -> Unit
) {
    var editName by remember { mutableStateOf(name) }
    var editUrl by remember { mutableStateOf(url) }
    var editEnabled by remember { mutableStateOf(enabled) }
    var isLocked by remember { mutableStateOf(password.isNotBlank()) }
    var editPassword by remember { mutableStateOf(password) }
    var editInterval by remember { mutableStateOf(autoUpdateInterval) }
    var useDefaultUa by remember { mutableStateOf(userAgent.isBlank()) }
    var editUserAgent by remember { mutableStateOf(userAgent) }

    val updateIntervals = listOf(
        "On launch" to "При запуске",
        "12 hours" to "12 ч",
        "24 hours" to "24 ч",
        "2 days" to "2 дня",
        "3 days" to "3 дня",
        "Off" to "Выкл"
    )

    InPageDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.fillMaxWidth().heightIn(max = 440.dp).verticalScroll(rememberScrollState())) {
                val isAutoCtx = com.kraftplay.openiptv.ui.LocalIsAuto.current
                OutlinedTextField(
                    value = editName,
                    onValueChange = { editName = it },
                    readOnly = isAutoCtx,
                    interactionSource = com.kraftplay.openiptv.ui.rememberCarKeyboardInteractionSource(
                        isAuto = isAutoCtx,
                        currentValue = editName,
                        inputType = "text",
                        onValueChange = { editName = it }
                    ),
                    label = { Text(tr("Имя")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (url.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = editUrl,
                        onValueChange = { editUrl = it },
                        readOnly = isAutoCtx,
                        interactionSource = com.kraftplay.openiptv.ui.rememberCarKeyboardInteractionSource(
                            isAuto = isAutoCtx,
                            currentValue = editUrl,
                            inputType = "url",
                            onValueChange = { editUrl = it }
                        ),
                        label = { Text(tr("URL адрес")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.height(12.dp))

                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(tr("Включить элемент"), modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
                    Switch(checked = editEnabled, onCheckedChange = { editEnabled = it })
                }
                Spacer(Modifier.height(8.dp))

                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(tr("Защита паролем"), modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
                    Switch(checked = isLocked, onCheckedChange = {
                        isLocked = it
                        if (!it) editPassword = ""
                    })
                }

                if (isLocked) {
                    Spacer(Modifier.height(4.dp))
                    OutlinedTextField(
                        value = editPassword,
                        onValueChange = { editPassword = it },
                        readOnly = isAutoCtx,
                        interactionSource = com.kraftplay.openiptv.ui.rememberCarKeyboardInteractionSource(
                            isAuto = isAutoCtx,
                            currentValue = editPassword,
                            inputType = "password",
                            onValueChange = { editPassword = it }
                        ),
                        label = { Text(tr("Пароль")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(Modifier.height(12.dp))

                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(tr("User-Agent по умолчанию"), modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
                    Switch(checked = useDefaultUa, onCheckedChange = {
                        useDefaultUa = it
                        if (it) editUserAgent = ""
                    })
                }

                if (!useDefaultUa) {
                    Spacer(Modifier.height(4.dp))
                    OutlinedTextField(
                        value = editUserAgent,
                        onValueChange = { editUserAgent = it },
                        readOnly = isAutoCtx,
                        interactionSource = com.kraftplay.openiptv.ui.rememberCarKeyboardInteractionSource(
                            isAuto = isAutoCtx,
                            currentValue = editUserAgent,
                            inputType = "text",
                            onValueChange = { editUserAgent = it }
                        ),
                        label = { Text(tr("Пользовательский User-Agent")) },
                        placeholder = { Text("VLC/3.0.18 LibVLC/3.0.18") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(Modifier.height(12.dp))
                Text(tr("Интервал автообновления"), fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(6.dp))
                ButtonGroup(
                    options = updateIntervals,
                    selected = editInterval,
                    onSelect = { editInterval = it }
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(editName, editUrl, editEnabled, if (isLocked) editPassword else "", editInterval, if (useDefaultUa) "" else editUserAgent.trim())
                onDismiss()
            }) { Text(tr("Сохранить")) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr("Отмена")) }
        }
    )
}

@Composable
fun AddDialog(
    title: String,
    name: String,
    url: String,
    onName: (String) -> Unit,
    onUrl: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    isAuto: Boolean = false,
    confirmText: String = tr("Добавить плейлист")
) {
    InPageDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium) },
        text = {
            val isAutoCtx = isAuto || com.kraftplay.openiptv.ui.LocalIsAuto.current
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = onName,
                    readOnly = isAutoCtx,
                    interactionSource = com.kraftplay.openiptv.ui.rememberCarKeyboardInteractionSource(
                        isAuto = isAutoCtx,
                        currentValue = name,
                        inputType = "text",
                        onValueChange = onName
                    ),
                    label = { Text(tr("Имя")) },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = onUrl,
                    readOnly = isAutoCtx,
                    interactionSource = com.kraftplay.openiptv.ui.rememberCarKeyboardInteractionSource(
                        isAuto = isAutoCtx,
                        currentValue = url,
                        inputType = "url",
                        onValueChange = onUrl
                    ),
                    label = { Text(tr("URL адрес")) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = { Button(onClick = onConfirm) { Text(confirmText) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Отмена")) } }
    )
}

internal fun openExternalLink(context: Context, url: String) {
    val uri = Uri.parse(url)
    val baseIntent = Intent(Intent.ACTION_VIEW, uri).apply {
        addCategory(Intent.CATEGORY_BROWSABLE)
        if (context !is android.app.Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(baseIntent) }
}