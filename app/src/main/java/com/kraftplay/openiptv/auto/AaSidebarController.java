package com.kraftplay.openiptv.auto;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.ResultReceiver;
import android.os.SystemClock;

import androidx.annotation.NonNull;
import androidx.car.app.Screen;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;

import java.util.HashSet;
import java.util.Set;


public final class AaSidebarController {

    public static final String ACTION_RAIL_SESSION = "com.kraftplay.openiptv.RAIL_SESSION";
    public static final String GEARHEAD_PKG = "com.google.android.projection.gearhead";

    public static final String PREFS_MAIN = "iptv_prefs";
    public static final String PREFS_LEGACY = "com.kraftplay.openiptv_preferences";
    public static final String KEY_COLLAPSE_ON_START = "car_fs_collapse_sidebar";

    private static final int HOST_READY = 2;
    private static final long RETURN_WINDOW_MS = 90_000L;
    private static final long RELAYOUT_GRACE_MS = 2_500L;
    private static final long HEARTBEAT_MS = 4_000L;

    private static final Handler sMain = new Handler(Looper.getMainLooper());
    private static final Set<Object> sScreens = new HashSet<>();

    private static Context sAppContext;
    private static ResultReceiver sToggle;
    private static boolean sCollapsed = false;
    private static boolean sHideCompletely = false;
    private static boolean sHostReady = false;
    private static long sLastExit = 0L;
    private static long sRelayoutUntil = 0L;
    private static Boolean sManualCollapse = null;

    private static final Runnable sHeartbeat = AaSidebarController::publish;

    private AaSidebarController() {}

    public static boolean isCollapseOnStartEnabled(Context context) {
        if (context == null) return false;
        SharedPreferences main = context.getSharedPreferences(PREFS_MAIN, Context.MODE_PRIVATE);
        if (main != null && main.contains(KEY_COLLAPSE_ON_START)) {
            return main.getBoolean(KEY_COLLAPSE_ON_START, false);
        }
        SharedPreferences legacy = context.getSharedPreferences(PREFS_LEGACY, Context.MODE_PRIVATE);
        return legacy != null && legacy.getBoolean(KEY_COLLAPSE_ON_START, false);
    }

    public static boolean isCurrentlyCollapsed() {
        return sCollapsed;
    }

    public static boolean isHostReady() {
        return sHostReady;
    }

    public static void observe(Screen screen) {
        if (screen == null) return;
        sAppContext = screen.getCarContext().getApplicationContext();
        screen.getLifecycle().addObserver(new DefaultLifecycleObserver() {
            @Override
            public void onResume(@NonNull LifecycleOwner owner) {
                setScreenVisible(screen, true);
            }

            @Override
            public void onPause(@NonNull LifecycleOwner owner) {
                setScreenVisible(screen, false);
            }
        });
    }

    public static void setScreenVisible(Object screen, boolean visible) {
        if (screen == null) return;
        boolean changed = visible ? sScreens.add(screen) : sScreens.remove(screen);
        if (changed) {
            publish();
        }
    }

    public static boolean applyOnFullscreenEnter(Context context) {
        if (context != null) {
            sAppContext = context.getApplicationContext();
            sScreens.add(context);
        }
        if (sToggle == null) {
            long now = SystemClock.elapsedRealtime();
            if (now - sLastExit > RETURN_WINDOW_MS) {
                sManualCollapse = null;
            }
            sCollapsed = sManualCollapse != null
                    ? sManualCollapse
                    : isCollapseOnStartEnabled(sAppContext);
            sHideCompletely = sCollapsed;
        }
        publish();
        return sCollapsed;
    }

    public static void applyOnFullscreenPause(Context context) {
        if (context != null) {
            sAppContext = context.getApplicationContext();
            sScreens.remove(context);
        }
        sLastExit = SystemClock.elapsedRealtime();
        publish();
    }

    public static void applyOnFullscreenExit(Context context) {
        if (context != null) {
            sAppContext = context.getApplicationContext();
        }
        sManualCollapse = null;
        sRelayoutUntil = 0L;
        sCollapsed = false;
        sHideCompletely = false;
        sScreens.clear();
        publish();
    }

    public static boolean toggle(Context context, Object screen) {
        if (context != null) {
            sAppContext = context.getApplicationContext();
        }
        if (screen != null) {
            sScreens.add(screen);
        }
        boolean next = !sCollapsed;
        setCollapsed(next, next);
        return next;
    }

    public static boolean toggle(Context context) {
        return toggle(context, null);
    }

    private static void setCollapsed(boolean hide, boolean fully) {
        sManualCollapse = hide;
        sCollapsed = hide;
        sHideCompletely = fully;
        sRelayoutUntil = SystemClock.uptimeMillis() + RELAYOUT_GRACE_MS;
        publish();
    }

    private static void publish() {
        sMain.removeCallbacks(sHeartbeat);
        if (sAppContext == null) return;

        boolean active = !sScreens.isEmpty();
        if (!active && sToggle != null && SystemClock.uptimeMillis() < sRelayoutUntil) {
            sMain.postAtTime(sHeartbeat, sRelayoutUntil);
            return;
        }

        if (!active) {
            if (sToggle != null) {
                sLastExit = SystemClock.elapsedRealtime();
            }
            sHostReady = false;
            sHideCompletely = false;
            sCollapsed = false;
            sToggle = null;
        } else if (sToggle == null) {
            if (SystemClock.elapsedRealtime() - sLastExit > RETURN_WINDOW_MS) {
                sManualCollapse = null;
            }
            sCollapsed = sManualCollapse != null
                    ? sManualCollapse
                    : isCollapseOnStartEnabled(sAppContext);
            sHideCompletely = sCollapsed;
            if (sCollapsed) {
                sRelayoutUntil = SystemClock.uptimeMillis() + RELAYOUT_GRACE_MS;
            }
            sToggle = new ResultReceiver(sMain) {
                @Override
                protected void onReceiveResult(int result, Bundle unused) {
                    if (sToggle != this) return;
                    if (result == HOST_READY) {
                        if (sHostReady) return;
                        sHostReady = true;
                        publish();
                        for (Object screen : sScreens) {
                            if (screen instanceof Screen s) {
                                s.invalidate();
                            }
                        }
                    } else if (result == 0 || result == 1) {
                        setCollapsed(result == 1, false);
                        for (Object screen : sScreens) {
                            if (screen instanceof Screen s) {
                                s.invalidate();
                            }
                        }
                    }
                }
            };
        }

        try {
            Intent intent = new Intent(ACTION_RAIL_SESSION)
                    .setPackage(GEARHEAD_PKG)
                    .putExtra("inAppControl", true)
                    .putExtra("square", false)
                    .putExtra("cornerRadiusPercent", 100)
                    .putExtra("hideCompletely", sHideCompletely)
                    .putExtra("toggle", sToggle)
                    .putExtra("collapsed", sCollapsed);
            sAppContext.sendBroadcast(intent);
        } catch (Throwable ignored) {}

        if (active) {
            sMain.postDelayed(sHeartbeat, HEARTBEAT_MS);
        }
    }
}
