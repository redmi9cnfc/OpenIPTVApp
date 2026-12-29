package com.kraftplay.openiptv.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.kraftplay.openiptv.MainActivity
import com.kraftplay.openiptv.R
import com.kraftplay.openiptv.ui.tr

class EpgReminderReceiver : BroadcastReceiver() {

    companion object {
        const val CHANNEL_ID = "epg_reminders_channel"
        const val ACTION_CANCEL_REMINDER = "com.kraftplay.openiptv.ACTION_CANCEL_EPG_REMINDER"
        const val ACTION_DISMISS_REMINDER = "com.kraftplay.openiptv.ACTION_DISMISS_EPG_REMINDER"
        const val EXTRA_PROGRAM_TITLE = "extra_program_title"
        const val EXTRA_CHANNEL_NAME = "extra_channel_name"
        const val EXTRA_CHANNEL_URL = "extra_channel_url"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(EXTRA_PROGRAM_TITLE) ?: tr("Скоро начнется передача")
        val channelName = intent.getStringExtra(EXTRA_CHANNEL_NAME) ?: "OpenIPTV"
        val channelUrl = intent.getStringExtra(EXTRA_CHANNEL_URL) ?: ""
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, (title + channelUrl).hashCode())
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        when (intent.action) {
            ACTION_CANCEL_REMINDER -> {
                EpgReminderManager.cancelReminder(context, title, channelUrl)
                notificationManager.cancel(notificationId)
                return
            }
            ACTION_DISMISS_REMINDER -> {
                notificationManager.cancel(notificationId)
                return
            }
        }

        createNotificationChannel(context)

        val mainIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("auto_play_url", channelUrl)
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            mainIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissIntent = Intent(context, EpgReminderReceiver::class.java).apply {
            action = ACTION_DISMISS_REMINDER
            putExtra(EXTRA_PROGRAM_TITLE, title)
            putExtra(EXTRA_CHANNEL_URL, channelUrl)
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
        }
        val dismissPendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId + 2,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(tr("Скоро начнется: {0}", title))
            .setContentText(tr("Канал: {0}", channelName))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setOngoing(false)
            .setContentIntent(pendingIntent)
            .addAction(0, tr("Закрыть"), dismissPendingIntent)
            .build()

        notificationManager.notify(notificationId, notification)
    }

    internal fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = tr("Напоминания ТВ-передач")
            val descriptionText = tr("Уведомления о начале выбранных ТВ-передач")
            val importance = NotificationManager.IMPORTANCE_HIGH
            val channel = NotificationChannel(CHANNEL_ID, name, importance).apply {
                description = descriptionText
                enableVibration(true)
            }
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }
}
