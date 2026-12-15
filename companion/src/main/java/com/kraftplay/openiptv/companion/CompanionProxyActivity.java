package com.kraftplay.openiptv.companion;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.kraftplay.openiptv.auto.ICompanionBridge;

public class CompanionProxyActivity extends AppCompatActivity implements SurfaceHolder.Callback {

    private ICompanionBridge bridgeService;
    private boolean isBound = false;
    private SurfaceView surfaceView;

    private final ServiceConnection serviceConnection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            bridgeService = ICompanionBridge.Stub.asInterface(service);
            isBound = true;
            attachCurrentSurface();
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            bridgeService = null;
            isBound = false;
        }
    };

    private final android.content.BroadcastReceiver exitReceiver = new android.content.BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            finish();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        androidx.core.content.ContextCompat.registerReceiver(
                this,
                exitReceiver,
                new android.content.IntentFilter("com.kraftplay.openiptv.ACTION_EXIT_COMPANION"),
                androidx.core.content.ContextCompat.RECEIVER_EXPORTED
        );
        applyFullScreenFlags();

        surfaceView = new SurfaceView(this);
        surfaceView.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));
        surfaceView.getHolder().addCallback(this);
        surfaceView.setOnTouchListener((v, event) -> {
            if (bridgeService != null) {
                try {
                    bridgeService.dispatchTouchEvent(
                            event.getActionMasked(),
                            event.getX(),
                            event.getY(),
                            event.getEventTime()
                    );
                } catch (Throwable ignored) {}
            }
            return true;
        });
        setContentView(surfaceView);

        bindBridgeService();
    }

    @Override
    protected void onResume() {
        super.onResume();
        applyFullScreenFlags();
        attachCurrentSurface();
    }

    private void applyFullScreenFlags() {
        Window win = getWindow();
        if (win != null) {
            win.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            win.addFlags(
                    WindowManager.LayoutParams.FLAG_FULLSCREEN
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                            | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            );

            WindowManager.LayoutParams lp = win.getAttributes();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && lp != null) {
                lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
                win.setAttributes(lp);
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                win.setDecorFitsSystemWindows(false);
            }

            int fullScreenFlags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LOW_PROFILE
                    | View.SYSTEM_UI_FLAG_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_IMMERSIVE
                    | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY;
            if (win.getDecorView() != null) {
                win.getDecorView().setSystemUiVisibility(fullScreenFlags);
            }
        }
    }

    private void bindBridgeService() {
        try {
            Intent intent = new Intent("com.kraftplay.openiptv.BIND_COMPANION_BRIDGE");
            intent.setPackage("com.kraftplay.openiptv");
            bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE);
        } catch (Throwable ignored) {}
    }

    private void attachCurrentSurface() {
        if (surfaceView == null) return;
        SurfaceHolder holder = surfaceView.getHolder();
        if (holder == null || holder.getSurface() == null) return;
        if (!holder.getSurface().isValid() || !isBound || bridgeService == null) return;

        int w = surfaceView.getWidth() > 0 ? surfaceView.getWidth() : 1280;
        int h = surfaceView.getHeight() > 0 ? surfaceView.getHeight() : 720;
        int density = getResources().getDisplayMetrics().densityDpi;

        try {
            bridgeService.attachSurface(holder.getSurface(), w, h, density);
        } catch (Throwable ignored) {}
    }

    @Override
    public void surfaceCreated(@NonNull SurfaceHolder holder) {
        attachCurrentSurface();
    }

    @Override
    public void surfaceChanged(@NonNull SurfaceHolder holder, int format, int width, int height) {
        attachCurrentSurface();
    }

    @Override
    public void surfaceDestroyed(@NonNull SurfaceHolder holder) {
        if (bridgeService != null) {
            try {
                bridgeService.detachSurface();
            } catch (Throwable ignored) {}
        }
    }

    @Override
    protected void onDestroy() {
        try {
            unregisterReceiver(exitReceiver);
        } catch (Throwable ignored) {}
        if (isBound) {
            try {
                if (bridgeService != null) {
                    bridgeService.detachSurface();
                }
                unbindService(serviceConnection);
            } catch (Throwable ignored) {}
            isBound = false;
        }
        super.onDestroy();
    }
}
