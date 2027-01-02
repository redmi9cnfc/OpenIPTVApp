package com.kraftplay.openiptv.lsposed;

import android.app.Application;
import android.app.Instrumentation;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Rect;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.ResultReceiver;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;

import static de.robv.android.xposed.XposedHelpers.findAndHookMethod;


final class RailHook {
    static final String HOST = "com.google.android.projection.gearhead";
    static final String ACTION_RAIL_SESSION = "com.kraftplay.openiptv.RAIL_SESSION";
    static final int HOST_READY = 2;

    private static final Handler main = new Handler(Looper.getMainLooper());
    private static RailLayout layout;
    private static ProjectionRegions regions;
    private static boolean installed = false;
    private static final Runnable expired = () -> update(null, false, false, 100, false);

    private static void update(ResultReceiver receiver, boolean collapsed, boolean fully, int radius, boolean inAppControl) {
        if (layout != null) {
            layout.update(inAppControl ? null : receiver, collapsed);
        }
        if (regions != null) {
            regions.setAppearance(receiver != null && collapsed, fully, radius);
        }
    }

    static synchronized void install() {
        if (installed) return;
        installed = true;

        findAndHookMethod(Instrumentation.class, "callApplicationOnCreate", Application.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                Context app = (Application) param.args[0];
                if (app == null || !HOST.equals(app.getPackageName())) return;
                try {
                    int version = app.getPackageManager().getPackageInfo(app.getPackageName(), 0).versionCode;
                    RailProfile profile = RailProfile.forHost(app, version);
                    if (profile == null) return;
                    regions = profile.regions;
                    layout = new RailLayout(profile.rail);

                    ProjectionRegions controller = regions;
                    XposedBridge.hookMethod(controller.cornerRadius, new XC_MethodHook() {
                        private final ThreadLocal<MethodHookParam> outer = new ThreadLocal<>();

                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            if (outer.get() == null) outer.set(param);
                        }

                        @Override
                        protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                            if (outer.get() != param) return;
                            outer.remove();
                            if (param.hasThrowable()) return;
                            Object res = param.getResult();
                            if (!(res instanceof Integer)) return;
                            int original = (Integer) res;
                            int scaled = controller.windowRadius(param.thisObject, param.args[0], original);
                            if (scaled != original) param.setResult(scaled);
                        }
                    });
                    XposedBridge.hookMethod(controller.rebuild, new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                            controller.beforeRebuild(param.thisObject, (Rect) param.args[0]);
                        }
                    });
                    XposedBridge.hookMethod(controller.disconnect, new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            controller.disconnected(param.thisObject);
                        }
                    });

                    XposedBridge.log("OpenIPTV Rail: Hooks installed for AA versionCode=" + version);
                } catch (Exception | LinkageError err) {
                    XposedBridge.log("OpenIPTV Rail: Install failed: " + err.getMessage());
                    XposedBridge.log(err);
                    return;
                }

                BroadcastReceiver receiver = new BroadcastReceiver() {
                    @Override
                    public void onReceive(Context ctx, Intent intent) {
                        if (intent == null || !ACTION_RAIL_SESSION.equals(intent.getAction())) return;
                        ResultReceiver toggle = intent.getParcelableExtra("toggle");
                        main.removeCallbacks(expired);
                        int radius = intent.getIntExtra("cornerRadiusPercent", intent.getBooleanExtra("square", false) ? 0 : 100);
                        boolean collapsed = intent.getBooleanExtra("collapsed", false);
                        boolean hideCompletely = intent.getBooleanExtra("hideCompletely", false);
                        boolean inAppControl = intent.getBooleanExtra("inAppControl", false);
                        update(toggle, collapsed, hideCompletely, radius, inAppControl);
                        if (toggle != null) {
                            toggle.send(HOST_READY, null);
                        }
                        if (toggle != null || radius != 100) {
                            main.postDelayed(expired, 10_000L);
                        }
                    }
                };
                IntentFilter filter = new IntentFilter(ACTION_RAIL_SESSION);
                if (Build.VERSION.SDK_INT >= 33) {
                    app.registerReceiver(receiver, filter, null, main, Context.RECEIVER_EXPORTED);
                } else {
                    app.registerReceiver(receiver, filter, null, main);
                }
                XposedBridge.log("OpenIPTV Rail: Broadcast receiver registered in Gearhead");
            }
        });

        findAndHookMethod(LayoutInflater.class, "inflate", int.class, ViewGroup.class, boolean.class,
                new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        if (regions == null || param.hasThrowable() || !(param.getResult() instanceof View result)) {
                            return;
                        }
                        try {
                            int id = (int) param.args[0];
                            if (!HOST.equals(result.getResources().getResourcePackageName(id))) return;
                            String name = result.getResources().getResourceEntryName(id);
                            RailProfile profile = regions.profile;
                            boolean vertical = name.equals(profile.verticalPanel);
                            if (!vertical && !name.equals(profile.horizontalPanel) && !name.equals(profile.rightHandPanel)) {
                                return;
                            }
                            View root = result;
                            if ((boolean) param.args[2] && result == param.args[1] && result instanceof ViewGroup parent
                                    && parent.getChildCount() != 0) {
                                root = parent.getChildAt(parent.getChildCount() - 1);
                            }
                            View target = root;
                            Runnable track = () -> {
                                if (target instanceof FrameLayout frame && layout != null) {
                                    layout.panel(frame, vertical);
                                }
                            };
                            if (Looper.myLooper() == main.getLooper()) track.run();
                            else main.post(track);
                        } catch (RuntimeException err) {
                            XposedBridge.log(err);
                        }
                    }
                });
    }
}
