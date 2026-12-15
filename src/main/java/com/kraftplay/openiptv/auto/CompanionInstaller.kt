package com.kraftplay.openiptv.auto

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File

object CompanionInstaller {

    const val COMPANION_PACKAGE_NAME = "com.kraftplay.openiptv.companion"

    fun isCompanionInstalled(context: Context): Boolean {
        return runCatching {
            context.packageManager.getPackageInfo(COMPANION_PACKAGE_NAME, 0)
            true
        }.getOrDefault(false)
    }

    fun canInstallApks(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openUnknownSourcesSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val intent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }
        }
    }

    fun installCompanionApk(context: Context): Boolean {
        return runCatching {
            val apkFile = File(context.getExternalFilesDir(null), "OpenCompanion.apk")
            
            var extracted = false
            runCatching {
                context.assets.open("OpenCompanion.apk").use { input ->
                    apkFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
                extracted = true
            }

            if (!extracted || !apkFile.exists()) return false

            val apkUri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )

            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            true
        }.getOrDefault(false)
    }
}
