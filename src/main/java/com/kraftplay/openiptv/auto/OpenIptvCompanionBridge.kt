package com.kraftplay.openiptv.auto

import android.content.Context
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.ContextThemeWrapper
import android.view.Surface
import androidx.appcompat.R

object OpenIptvCompanionBridge {

    private const val TAG = "OpenCompanionBridge"

    @Volatile
    private var virtualDisplay: VirtualDisplay? = null
    @Volatile
    private var presentation: CarVideoPresentation? = null

    private val mainHandler = Handler(Looper.getMainLooper())

    @Synchronized
    fun attachSurface(context: Context, surface: Surface, width: Int, height: Int, density: Int) {
        if (!surface.isValid) {
            Log.e(TAG, "attachSurface failed: surface is invalid")
            return
        }

        mainHandler.post {
            detachSurfaceInternal()
            try {
                Log.d(TAG, "attachSurface: creating VirtualDisplay ${width}x$height @ $density")
                val themedContext = ContextThemeWrapper(context.applicationContext, R.style.Theme_AppCompat_NoActionBar)
                val dm = themedContext.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
                if (dm == null) {
                    Log.e(TAG, "DisplayManager is null")
                    return@post
                }

                val targetWidth = if (width > 0) width else 1280
                val targetHeight = if (height > 0) height else 720
                val targetDensity = if (density > 0) density else 160

                val vd = dm.createVirtualDisplay(
                    "OpenIPTVCompanionBridgeDisplay",
                    targetWidth,
                    targetHeight,
                    targetDensity,
                    surface,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY or DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION
                )

                if (vd == null || vd.display == null) {
                    Log.e(TAG, "Failed to create VirtualDisplay")
                    return@post
                }

                virtualDisplay = vd
                val disp = vd.display ?: return@post

                Log.d(TAG, "Creating CarVideoPresentation on display ${disp.displayId}")
                val pres = CarVideoPresentation(themedContext, disp, isFullscreen = true)
                pres.show()
                presentation = pres
                Log.d(TAG, "CarVideoPresentation successfully shown on display ${disp.displayId}!")
            } catch (e: Exception) {
                Log.e(TAG, "Error in attachSurface", e)
            }
        }
    }

    @Synchronized
    fun detachSurface() {
        mainHandler.post {
            detachSurfaceInternal()
        }
    }

    private fun detachSurfaceInternal() {
        try {
            presentation?.dismiss()
        } catch (t: Throwable) {
            Log.w(TAG, "Exception dismissing presentation", t)
        }
        presentation = null
        try {
            virtualDisplay?.release()
        } catch (t: Throwable) {
            Log.w(TAG, "Exception releasing virtualDisplay", t)
        }
        virtualDisplay = null
    }

    fun dispatchClick(x: Float, y: Float) {
        mainHandler.post {
            presentation?.window?.decorView?.let { decor ->
                val now = android.os.SystemClock.uptimeMillis()
                val down = android.view.MotionEvent.obtain(now, now, android.view.MotionEvent.ACTION_DOWN, x, y, 0)
                val up = android.view.MotionEvent.obtain(now, now + 40, android.view.MotionEvent.ACTION_UP, x, y, 0)
                decor.dispatchTouchEvent(down)
                decor.dispatchTouchEvent(up)
                down.recycle()
                up.recycle()
            }
        }
    }

    fun dispatchScroll(currentX: Float, currentY: Float) {
        mainHandler.post {
            presentation?.window?.decorView?.let { decor ->
                val now = android.os.SystemClock.uptimeMillis()
                val move = android.view.MotionEvent.obtain(now, now, android.view.MotionEvent.ACTION_MOVE, currentX, currentY, 0)
                decor.dispatchTouchEvent(move)
                move.recycle()
            }
        }
    }

    @Volatile
    private var downTime: Long = 0

    fun dispatchTouchEvent(action: Int, x: Float, y: Float, eventTime: Long) {
        mainHandler.post {
            presentation?.window?.decorView?.let { decor ->
                if (action == android.view.MotionEvent.ACTION_DOWN) {
                    downTime = eventTime
                }
                val actualDownTime = if (downTime > 0) downTime else eventTime
                val ev = android.view.MotionEvent.obtain(actualDownTime, eventTime, action, x, y, 0)
                decor.dispatchTouchEvent(ev)
                ev.recycle()
            }
        }
    }
}
