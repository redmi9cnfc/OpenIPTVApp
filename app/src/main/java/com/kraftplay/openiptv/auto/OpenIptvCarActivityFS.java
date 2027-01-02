package com.kraftplay.openiptv.auto;

import android.content.pm.ActivityInfo;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;

import de.robv.android.xposed.XposedHelpers;

public class OpenIptvCarActivityFS extends OpenIptvCarActivity {

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        AaSidebarController.applyOnFullscreenEnter(this);

        try {
            setIgnoreConfigChanges(0xFFFFFFFF);
            try {
                Object host = XposedHelpers.callMethod(this, "a");
                if (host != null) {
                    XposedHelpers.callMethod(host, "setRequestedOrientation", ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
                }
            } catch (Throwable ignored) {}

            if (getCarUiController() != null) {
                com.google.android.apps.auto.sdk.StatusBarController sbc = getCarUiController().getStatusBarController();
                if (sbc != null) {
                    try { sbc.hideAppHeader(); } catch (Throwable ignored) {}
                    try { sbc.hideClock(); } catch (Throwable ignored) {}
                    try { sbc.hideTitle(); } catch (Throwable ignored) {}
                    try { sbc.hideConnectivityLevel(); } catch (Throwable ignored) {}
                    try { sbc.hideBatteryLevel(); } catch (Throwable ignored) {}
                    try { sbc.hideMicButton(); } catch (Throwable ignored) {}
                    try { sbc.setAppBarAlpha(0.0f); } catch (Throwable ignored) {}
                    try { sbc.setAppBarBackgroundColor(0x00000000); } catch (Throwable ignored) {}
                }
                if (getCarUiController().getMenuController() != null) {
                    try { getCarUiController().getMenuController().hideMenuButton(); } catch (Throwable ignored) {}
                }
            }
        } catch (Throwable ignored) {}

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
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P && lp != null) {
                lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
                win.setAttributes(lp);
            }

            View decor = win.getDecorView();
            if (decor != null) {
                int fullScreenFlags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LOW_PROFILE
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY;
                decor.setSystemUiVisibility(fullScreenFlags);
            }
        }
    }

    @Override
    public void onStart() {
        super.onStart();
        AaSidebarController.applyOnFullscreenEnter(this);
    }

    @Override
    public void onStop() {
        AaSidebarController.applyOnFullscreenPause(this);
        super.onStop();
    }

    @Override
    public void onDestroy() {
        AaSidebarController.applyOnFullscreenExit(this);
        super.onDestroy();
    }
}
