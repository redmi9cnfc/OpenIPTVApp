package com.kraftplay.openiptv.auto

import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.view.Surface

class CompanionBridgeService : Service() {

    private val binder = object : ICompanionBridge.Stub() {
        override fun attachSurface(surface: Surface?, width: Int, height: Int, density: Int) {
            if (surface != null && surface.isValid) {
                OpenIptvCompanionBridge.attachSurface(this@CompanionBridgeService, surface, width, height, density)
            }
        }

        override fun detachSurface() {
            OpenIptvCompanionBridge.detachSurface()
        }

        override fun dispatchClick(x: Float, y: Float) {
            OpenIptvCompanionBridge.dispatchClick(x, y)
        }

        override fun dispatchScroll(currentX: Float, currentY: Float) {
            OpenIptvCompanionBridge.dispatchScroll(currentX, currentY)
        }

        override fun dispatchTouchEvent(action: Int, x: Float, y: Float, eventTime: Long) {
            OpenIptvCompanionBridge.dispatchTouchEvent(action, x, y, eventTime)
        }
    }

    override fun onBind(intent: Intent?): IBinder {
        return binder
    }

    override fun onUnbind(intent: Intent?): Boolean {
        OpenIptvCompanionBridge.detachSurface()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        OpenIptvCompanionBridge.detachSurface()
        super.onDestroy()
    }
}
