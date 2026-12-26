package com.kraftplay.openiptv.ui.settings

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kraftplay.openiptv.ui.InPageDialog
import com.kraftplay.openiptv.ui.tr

@Composable
fun UpdateAvailableDialog(
    version: String,
    downloadUrl: String,
    releaseNotes: String,
    onDismiss: () -> Unit,
    onDownloadStarted: (Long) -> Unit
) {
    val context = LocalContext.current
    InPageDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(
                tr("Доступно обновление KitTV {0}", version),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    tr("Что нового в версии {0}:", version),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                val formattedNotes = remember(releaseNotes) {
                    val rawBody = releaseNotes.trim()
                    if (rawBody.isBlank()) {
                        tr("Описание изменений от автора отсутствует.")
                    } else {
                        rawBody
                            .lines()
                            .joinToString("\n") { line ->
                                val trimmed = line.trim()
                                when {
                                    trimmed.startsWith("## ") -> "\n📌 " + trimmed.removePrefix("## ").trim()
                                    trimmed.startsWith("# ") -> "\n📌 " + trimmed.removePrefix("# ").trim()
                                    trimmed.startsWith("### ") -> "\n🔹 " + trimmed.removePrefix("### ").trim()
                                    trimmed.startsWith("* ") -> "  • " + trimmed.removePrefix("* ").trim()
                                    trimmed.startsWith("- ") -> "  • " + trimmed.removePrefix("- ").trim()
                                    else -> line
                                }
                            }
                            .replace(Regex("\\*\\*(.*?)\\*\\*"), "$1")
                            .replace(Regex("`(.*?)`"), "$1")
                            .trim()
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 240.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                        .padding(14.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = formattedNotes,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        lineHeight = 20.sp
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    tr("Загрузить APK и открыть системное окно установки?"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onDismiss()
                    runCatching {
                        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                        val request = DownloadManager.Request(Uri.parse(downloadUrl))
                            .setTitle("KitTV — $version")
                            .setDescription("Загрузка APK")
                            .setMimeType("application/vnd.android.package-archive")
                            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                            .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, "KitTV-latest.apk")
                        onDownloadStarted(manager.enqueue(request))
                        Toast.makeText(context, tr("Загрузка началась. После загрузки появится системное окно установки."), Toast.LENGTH_LONG).show()
                    }.onFailure {
                        runCatching {
                            val browserIntent = android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(downloadUrl))
                                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(browserIntent)
                        }
                    }
                },
                shape = RoundedCornerShape(20.dp)
            ) { Text(tr("Обновить")) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr("Позже")) }
        }
    )
}
