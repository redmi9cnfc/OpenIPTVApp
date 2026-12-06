package com.kraftplay.openiptv.auto

import android.content.Intent
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.ContextThemeWrapper
import android.view.MotionEvent
import android.view.Surface
import androidx.appcompat.R
import androidx.car.app.AppManager
import androidx.car.app.CarAppService
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.SessionInfo
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarIcon
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.car.app.validation.HostValidator

class OpenIptvCompanionService : CarAppService() {

    override fun createHostValidator(): HostValidator {
        return HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
    }

    override fun onCreateSession(sessionInfo: SessionInfo): Session {
        return object : Session() {
            override fun onCreateScreen(intent: Intent): Screen {
                return CompanionNavScreen(carContext)
            }
        }
    }

    class CompanionNavScreen(carContext: CarContext) : Screen(carContext), SurfaceCallback {

        private var virtualDisplay: VirtualDisplay? = null
        private var presentation: CarVideoPresentation? = null
        private var surface: Surface? = null
        private var surfaceWidth = 1280
        private var surfaceHeight = 720
        private var surfaceDensity = 160
        private val mainHandler = Handler(Looper.getMainLooper())

        private var isDragging = false
        private var currentDragX = 0f
        private var currentDragY = 0f
        private var dragStartTime = 0L
        private var pendingClickRunnable: Runnable? = null
        private val endDragRunnable = Runnable { endDrag() }

        init {
            runCatching {
                carContext.getCarService(AppManager::class.java).setSurfaceCallback(this)
            }
        }

        private fun exitApp() {
            mainHandler.post {
                releaseVirtualDisplay()
                runCatching { carContext.finishCarApp() }
            }
        }

        override fun onSurfaceAvailable(surfaceContainer: SurfaceContainer) {
            surface = surfaceContainer.surface
            if (surface == null || !surface!!.isValid) return

            surfaceWidth = if (surfaceContainer.width > 0) surfaceContainer.width else 1280
            surfaceHeight = if (surfaceContainer.height > 0) surfaceContainer.height else 720
            surfaceDensity = if (surfaceContainer.dpi > 0) surfaceContainer.dpi else 160

            mainHandler.post { createVirtualDisplayAndPresentation() }
        }

        private fun createVirtualDisplayAndPresentation() {
            val surf = surface ?: return
            if (!surf.isValid) return
            releaseVirtualDisplay()

            runCatching {
                val themedContext = ContextThemeWrapper(carContext, R.style.Theme_AppCompat_NoActionBar)
                val dm = themedContext.getSystemService(DisplayManager::class.java) ?: return

                virtualDisplay = dm.createVirtualDisplay(
                    "OpenIPTVCompanionDisplay",
                    surfaceWidth,
                    surfaceHeight,
                    surfaceDensity,
                    surf,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY or DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION
                )

                val disp = virtualDisplay?.display ?: return
                presentation = CarVideoPresentation(themedContext, disp, isFullscreen = true)
                presentation?.show()

                OpenIptvCompanionOverlayService.start(carContext)
            }
        }

        private fun releaseVirtualDisplay() {
            cancelPendingClick()
            endDrag()
            presentation?.dismiss()
            presentation = null
            virtualDisplay?.release()
            virtualDisplay = null
            OpenIptvCompanionOverlayService.stop(carContext)
        }

        override fun onSurfaceDestroyed(surfaceContainer: SurfaceContainer) {
            surface = null
            mainHandler.post { releaseVirtualDisplay() }
        }

        private fun cancelPendingClick() {
            pendingClickRunnable?.let { mainHandler.removeCallbacks(it) }
            pendingClickRunnable = null
        }

        private fun endDrag() {
            if (isDragging) {
                isDragging = false
                mainHandler.removeCallbacks(endDragRunnable)
                presentation?.window?.decorView?.let { decor ->
                    val now = SystemClock.uptimeMillis()
                    val up = MotionEvent.obtain(dragStartTime, now, MotionEvent.ACTION_UP, currentDragX, currentDragY, 0)
                    decor.dispatchTouchEvent(up)
                    up.recycle()
                }
            }
        }

        override fun onClick(x: Float, y: Float) {
            mainHandler.post {
                if (isDragging) return@post
                cancelPendingClick()

                val runnable = Runnable {
                    pendingClickRunnable = null
                    if (isDragging) return@Runnable
                    presentation?.window?.decorView?.let { decor ->
                        val now = SystemClock.uptimeMillis()
                        val down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y, 0)
                        val up = MotionEvent.obtain(now, now + 40, MotionEvent.ACTION_UP, x, y, 0)
                        decor.dispatchTouchEvent(down)
                        decor.dispatchTouchEvent(up)
                        down.recycle()
                        up.recycle()
                    }
                }
                pendingClickRunnable = runnable
                mainHandler.postDelayed(runnable, 75)
            }
        }

        override fun onScroll(distanceX: Float, distanceY: Float) {
            mainHandler.post {
                cancelPendingClick()
                val pres = presentation ?: return@post
                val win = pres.window ?: return@post
                val decor = win.decorView ?: return@post

                mainHandler.removeCallbacks(endDragRunnable)
                val now = SystemClock.uptimeMillis()

                val scale = 0.8f
                val stepX = distanceX * scale
                val stepY = distanceY * scale

                if (!isDragging) {
                    isDragging = true
                    dragStartTime = now
                    currentDragX = surfaceWidth / 2f
                    currentDragY = surfaceHeight / 2f

                    val down = MotionEvent.obtain(dragStartTime, now, MotionEvent.ACTION_DOWN, currentDragX, currentDragY, 0)
                    decor.dispatchTouchEvent(down)
                    down.recycle()
                }

                currentDragX = (currentDragX - stepX).coerceIn(10f, surfaceWidth - 10f)
                currentDragY = (currentDragY - stepY).coerceIn(10f, surfaceHeight - 10f)

                val move = MotionEvent.obtain(dragStartTime, now, MotionEvent.ACTION_MOVE, currentDragX, currentDragY, 0)
                decor.dispatchTouchEvent(move)
                move.recycle()

                mainHandler.postDelayed(endDragRunnable, 120)
            }
        }

        override fun onFling(velocityX: Float, velocityY: Float) {
            mainHandler.post {
                cancelPendingClick()
                onScroll(-velocityX / 18f, -velocityY / 18f)
            }
        }

        override fun onGetTemplate(): Template {
            val backAction = Action.Builder()
                .setIcon(CarIcon.BACK)
                .setOnClickListener(this::exitApp)
                .build()

            val strip = ActionStrip.Builder()
                .addAction(backAction)
                .build()

            val mapStrip = ActionStrip.Builder()
                .addAction(Action.Builder(Action.PAN).build())
                .build()

            return NavigationTemplate.Builder()
                .setActionStrip(strip)
                .setMapActionStrip(mapStrip)
                .build()
        }
    }
}
