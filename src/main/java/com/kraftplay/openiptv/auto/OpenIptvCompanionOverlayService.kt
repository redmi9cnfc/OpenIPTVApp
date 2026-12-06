package com.kraftplay.openiptv.auto

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Display
import android.view.ContextThemeWrapper
import android.view.WindowManager
import androidx.appcompat.R
import androidx.core.app.NotificationCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

class OpenIptvCompanionOverlayService : Service() {

    private var windowManager: WindowManager? = null
    private var presentation: CarVideoPresentation? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startForegroundServiceNotification()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (Settings.canDrawOverlays(this)) {
            showOverlayOnSecondaryDisplay()
        }
        return START_STICKY
    }

    private fun startForegroundServiceNotification() {
        val channelId = "openiptv_companion_overlay_channel"
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "OpenIPTV Companion Overlay",
                NotificationManager.IMPORTANCE_LOW
            )
            notificationManager.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("OpenIPTV Companion Overlay")
            .setContentText("Оверлей поверх интерфейса Android Auto")
            .setSmallIcon(com.kraftplay.openiptv.R.mipmap.ic_launcher)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            var flags = android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                flags = flags or android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            }
            startForeground(2001, notification, flags)
        } else {
            startForeground(2001, notification)
        }
    }

    @SuppressLint("WrongConstant")
    private fun showOverlayOnSecondaryDisplay() {
        val dm = getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager ?: return
        val presentationDisplays = dm.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
        val allDisplays = dm.displays
        val targetDisplay = presentationDisplays.firstOrNull()
            ?: allDisplays.firstOrNull { it.displayId != Display.DEFAULT_DISPLAY }
            ?: dm.getDisplay(Display.DEFAULT_DISPLAY)
            ?: return

        releaseOverlay()

        runCatching {
            val themedContext = ContextThemeWrapper(this, R.style.Theme_AppCompat_NoActionBar)
            val pres = CarVideoPresentation(themedContext, targetDisplay, isFullscreen = true)
            pres.show()

            pres.window?.let { win ->
                val params = WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                            WindowManager.LayoutParams.FLAG_FULLSCREEN or
                            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED or
                            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
                    PixelFormat.TRANSLUCENT
                )

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }

                win.attributes = params
                win.decorView.fitsSystemWindows = false
                val insetsController = WindowInsetsControllerCompat(win, win.decorView)
                insetsController.hide(WindowInsetsCompat.Type.systemBars())
                insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }

            presentation = pres
        }
    }

    private fun releaseOverlay() {
        presentation?.dismiss()
        presentation = null
    }

    override fun onDestroy() {
        releaseOverlay()
        super.onDestroy()
    }

    companion object {
        fun start(context: Context) {
            val intent = Intent(context, OpenIptvCompanionOverlayService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, OpenIptvCompanionOverlayService::class.java)
            context.stopService(intent)
        }
    }
}
