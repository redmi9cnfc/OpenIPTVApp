package com.kraftplay.openiptv.service

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.kraftplay.openiptv.R
import com.kraftplay.openiptv.ui.tr
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object EpgReminderManager {

    fun scheduleReminder(
        context: Context,
        programTitle: String,
        channelName: String,
        channelUrl: String,
        startTimeMs: Long
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val requestCode = (programTitle + channelUrl).hashCode()
        val intent = Intent(context, EpgReminderReceiver::class.java).apply {
            putExtra(EpgReminderReceiver.EXTRA_PROGRAM_TITLE, programTitle)
            putExtra(EpgReminderReceiver.EXTRA_CHANNEL_NAME, channelName)
            putExtra(EpgReminderReceiver.EXTRA_CHANNEL_URL, channelUrl)
            putExtra(EpgReminderReceiver.EXTRA_NOTIFICATION_ID, requestCode)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Уведомление за 5 минут до начала (или через 3 секунды, если до начала осталось меньше 5 минут)
        val triggerTime = startTimeMs - 300_000L
        val now = System.currentTimeMillis()
        val actualTriggerTime = if (triggerTime > now) triggerTime else now + 3_000L

        // Use exact alarm instead of setAlarmClock so Android does not show an uncancelable system alarm entry
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, actualTriggerTime, pendingIntent)
            } else {
                alarmManager.setExact(AlarmManager.RTC_WAKEUP, actualTriggerTime, pendingIntent)
            }
        } catch (e: Exception) {
            alarmManager.set(AlarmManager.RTC_WAKEUP, actualTriggerTime, pendingIntent)
        }

        // Show a cancelable reminder notification in the shade so the user can turn it off anytime
        if (actualTriggerTime > now + 5_000L) {
            runCatching {
                EpgReminderReceiver().createNotificationChannel(context)
                val cancelIntent = Intent(context, EpgReminderReceiver::class.java).apply {
                    action = EpgReminderReceiver.ACTION_CANCEL_REMINDER
                    putExtra(EpgReminderReceiver.EXTRA_PROGRAM_TITLE, programTitle)
                    putExtra(EpgReminderReceiver.EXTRA_CHANNEL_NAME, channelName)
                    putExtra(EpgReminderReceiver.EXTRA_CHANNEL_URL, channelUrl)
                    putExtra(EpgReminderReceiver.EXTRA_NOTIFICATION_ID, requestCode)
                }
                val cancelPendingIntent = PendingIntent.getBroadcast(
                    context,
                    requestCode + 1,
                    cancelIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val timeStr = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(actualTriggerTime))
                val scheduledNotification = NotificationCompat.Builder(context, EpgReminderReceiver.CHANNEL_ID)
                    .setSmallIcon(R.mipmap.ic_launcher)
                    .setContentTitle(tr("Напоминание: {0}", programTitle))
                    .setContentText(tr("{0} • сработает в {1}", channelName, timeStr))
                    .setPriority(NotificationCompat.PRIORITY_LOW)
                    .setSilent(true)
                    .setAutoCancel(false)
                    .setOngoing(false)
                    .addAction(0, tr("Выключить"), cancelPendingIntent)
                    .setDeleteIntent(cancelPendingIntent)
                    .build()

                val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                notificationManager.notify(requestCode, scheduledNotification)
            }
        }
    }

    fun cancelReminder(context: Context, programTitle: String, channelUrl: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, EpgReminderReceiver::class.java)
        val requestCode = (programTitle + channelUrl).hashCode()
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
        runCatching {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.cancel(requestCode)
        }
    }
}
