package com.kraftplay.openiptv.companion

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Surface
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
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.car.app.validation.HostValidator
import com.kraftplay.openiptv.auto.ICompanionBridge

class CompanionProxyCarService : CarAppService() {

    override fun createHostValidator(): HostValidator {
        return HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
    }

    override fun onCreateSession(sessionInfo: SessionInfo): Session {
        return object : Session() {
            override fun onCreateScreen(intent: Intent): Screen {
                return ProxyNavScreen(carContext)
            }
        }
    }

    class ProxyNavScreen(carContext: CarContext) : Screen(carContext), SurfaceCallback {

        private var bridgeService: ICompanionBridge? = null
        private var isBound = false
        private var currentSurface: Surface? = null
        private var surfaceWidth = 1280
        private var surfaceHeight = 720
        private var surfaceDensity = 160
        private val mainHandler = Handler(Looper.getMainLooper())

        private val serviceConnection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                bridgeService = ICompanionBridge.Stub.asInterface(service)
                isBound = true
                currentSurface?.let { surf ->
                    if (surf.isValid) {
                        runCatching {
                            bridgeService?.attachSurface(surf, surfaceWidth, surfaceHeight, surfaceDensity)
                        }
                    }
                }
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                bridgeService = null
                isBound = false
            }
        }

        init {
            runCatching {
                carContext.getCarService(AppManager::class.java).setSurfaceCallback(this)
            }
            bindBridgeService()
        }

        private fun bindBridgeService() {
            runCatching {
                val intent = Intent("com.kraftplay.openiptv.BIND_COMPANION_BRIDGE").apply {
                    setPackage("com.kraftplay.openiptv")
                }
                carContext.bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
            }
        }

        private fun unbindBridgeService() {
            if (isBound) {
                runCatching {
                    bridgeService?.detachSurface()
                    carContext.unbindService(serviceConnection)
                }
                isBound = false
                bridgeService = null
            }
        }

        override fun onSurfaceAvailable(surfaceContainer: SurfaceContainer) {
            val surf = surfaceContainer.surface ?: return
            if (!surf.isValid) return

            currentSurface = surf
            surfaceWidth = if (surfaceContainer.width > 0) surfaceContainer.width else 1280
            surfaceHeight = if (surfaceContainer.height > 0) surfaceContainer.height else 720
            surfaceDensity = if (surfaceContainer.dpi > 0) surfaceContainer.dpi else 160

            if (isBound && bridgeService != null) {
                runCatching {
                    bridgeService?.attachSurface(surf, surfaceWidth, surfaceHeight, surfaceDensity)
                }
            } else {
                bindBridgeService()
            }
        }

        override fun onSurfaceDestroyed(surfaceContainer: SurfaceContainer) {
            currentSurface = null
            runCatching {
                bridgeService?.detachSurface()
            }
        }

        override fun onClick(x: Float, y: Float) {
            mainHandler.post {
                runCatching {
                    bridgeService?.dispatchClick(x, y)
                }
            }
        }

        override fun onScroll(distanceX: Float, distanceY: Float) {
            mainHandler.post {
                runCatching {
                    bridgeService?.dispatchScroll(distanceX, distanceY)
                }
            }
        }

        override fun onFling(velocityX: Float, velocityY: Float) {
            mainHandler.post {
                runCatching {
                    bridgeService?.dispatchScroll(-velocityX / 10f, -velocityY / 10f)
                }
            }
        }

        override fun onGetTemplate(): Template {
            val panAction = Action.Builder(Action.PAN).build()
            val mapStrip = ActionStrip.Builder()
                .addAction(panAction)
                .build()

            return NavigationTemplate.Builder()
                .setMapActionStrip(mapStrip)
                .build()
        }
    }
}
