package com.kraftplay.openiptv.lsposed;

import android.os.Build;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XC_MethodReplacement;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

import java.lang.reflect.Method;
import java.util.Locale;

public class LSPosedHook implements IXposedHookLoadPackage {

    public static final String TARGET_APP = "com.kraftplay.openiptv";
    public static final String COMPANION_PKG = "com.kraftplay.openiptv.companion";
    public static final String GEARHEAD_PKG = "com.google.android.projection.gearhead";
    public static final String GMS_PKG = "com.google.android.gms";
    public static final String GPLAY_PKG = "com.android.vending";
    private static final String IPM_STUB_PROXY = "android.content.pm.IPackageManager.Stub.Proxy";

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) throws Throwable {
        if (TARGET_APP.equals(lpparam.packageName) || COMPANION_PKG.equals(lpparam.packageName)) {
            markSelfActive(lpparam);
            hookActivityWindowBounds(lpparam);
        }

        if (GEARHEAD_PKG.equals(lpparam.packageName) ||
                GMS_PKG.equals(lpparam.packageName) ||
                GPLAY_PKG.equals(lpparam.packageName)) {

            XposedBridge.log("OpenIPTV: Hooking " + lpparam.packageName);
            hookInstallSource(lpparam);
            hookDrivingRestrictions(lpparam);
            hookSpeedAndDrivingState(lpparam);
            hookPackageManager(lpparam);
            hookPhenotypeFlags(lpparam);
            hookActivityWindowBounds(lpparam);
            hookGearheadCoolwalkRail(lpparam);
            hookParkedPolicies(lpparam);
        }
    }

    private void markSelfActive(XC_LoadPackage.LoadPackageParam lpparam) {
        try {
            Class<?> statusClass = XposedHelpers.findClass(
                    TARGET_APP + ".lsposed.LSPosedStatus",
                    lpparam.classLoader
            );
            XposedHelpers.setStaticBooleanField(statusClass, "isActive", true);
            XposedHelpers.findAndHookMethod(
                    statusClass,
                    "isModuleActive",
                    XC_MethodReplacement.returnConstant(true)
            );
            XposedBridge.log("OpenIPTV: LSPosed module marked active in-app");
        } catch (Throwable t) {
            XposedBridge.log("OpenIPTV: markSelfActive failed: " + t.getMessage());
        }
    }

    /** Helper: Хукает все методы класса, чьи имена совпадают без учета регистра с targetNames */
    private void hookMethodsByName(Class<?> clazz, String[] targetNames, XC_MethodHook replacement) {
        if (clazz == null || targetNames == null || replacement == null) return;
        try {
            Method[] methods = clazz.getDeclaredMethods();
            for (Method m : methods) {
                String name = m.getName();
                for (String target : targetNames) {
                    if (name.equalsIgnoreCase(target)) {
                        try {
                            XposedBridge.hookMethod(m, replacement);
                        } catch (Throwable ignored) {}
                        break;
                    }
                }
            }
        } catch (Throwable ignored) {}
    }

    /** Helper: Хукает все методы класса, содержащие фрагмент имени substring */
    private void hookMethodsContainingName(Class<?> clazz, String substring, XC_MethodHook replacement) {
        if (clazz == null || substring == null || replacement == null) return;
        try {
            Method[] methods = clazz.getDeclaredMethods();
            String subLower = substring.toLowerCase(Locale.ROOT);
            for (Method m : methods) {
                if (m.getName().toLowerCase(Locale.ROOT).contains(subLower)) {
                    try {
                        XposedBridge.hookMethod(m, replacement);
                    } catch (Throwable ignored) {}
                }
            }
        } catch (Throwable ignored) {}
    }

    /** 1. Белый список: обход подлинности установки для Android Auto 11.x - 18.x (Android 11-16) */
    private void hookInstallSource(XC_LoadPackage.LoadPackageParam lpparam) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            spoofInstallSourceInfoMethod("getInitiatingPackageName", lpparam.classLoader);
            spoofInstallSourceInfoMethod("getInstallingPackageName", lpparam.classLoader);
            spoofInstallSourceInfoMethod("getOriginatingPackageName", lpparam.classLoader);
            spoofInstallSourceInfoMethod("getUpdateOwnerPackageName", lpparam.classLoader);
        }

        try {
            XposedHelpers.findAndHookMethod(
                    IPM_STUB_PROXY,
                    lpparam.classLoader,
                    "getInstallSourceInfo",
                    String.class,
                    new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            modifyInstallSourceInfoResult(param);
                        }
                    }
            );
        } catch (Throwable t) {
            XposedBridge.log("OpenIPTV: getInstallSourceInfo(String) hook skipped: " + t.getMessage());
        }

        try {
            XposedHelpers.findAndHookMethod(
                    IPM_STUB_PROXY,
                    lpparam.classLoader,
                    "getInstallSourceInfo",
                    String.class,
                    int.class,
                    new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            modifyInstallSourceInfoResult(param);
                        }
                    }
            );
        } catch (Throwable t) {
            XposedBridge.log("OpenIPTV: getInstallSourceInfo(String, int) hook skipped: " + t.getMessage());
        }

        try {
            XposedHelpers.findAndHookMethod(
                    IPM_STUB_PROXY,
                    lpparam.classLoader,
                    "getInstallerPackageName",
                    String.class,
                    new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            String pkg = (String) param.args[0];
                            if (pkg != null && (pkg.equals(TARGET_APP) || pkg.equals(COMPANION_PKG) || pkg.startsWith(TARGET_APP + "."))) {
                                param.setResult(GPLAY_PKG);
                            }
                        }
                    }
            );

            XposedHelpers.findAndHookMethod(
                    "android.app.ApplicationPackageManager",
                    lpparam.classLoader,
                    "getInstallerPackageName",
                    String.class,
                    new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            String pkg = (String) param.args[0];
                            if (pkg != null && (pkg.equals(TARGET_APP) || pkg.equals(COMPANION_PKG) || pkg.startsWith(TARGET_APP + "."))) {
                                param.setResult(GPLAY_PKG);
                            }
                        }
                    }
            );
        } catch (Throwable t) {
            XposedBridge.log("OpenIPTV: getInstallerPackageName hook skipped: " + t.getMessage());
        }
    }

    private void modifyInstallSourceInfoResult(XC_MethodHook.MethodHookParam param) {
        String pkg = (String) param.args[0];
        if (pkg != null && (pkg.equals(TARGET_APP) || pkg.equals(COMPANION_PKG) || pkg.startsWith(TARGET_APP + "."))) {
            Object info = param.getResult();
            if (info != null) {
                try { XposedHelpers.setObjectField(info, "mInitiatingPackageName", GPLAY_PKG); } catch (Throwable ignored) {}
                try { XposedHelpers.setObjectField(info, "mInstallingPackageName", GPLAY_PKG); } catch (Throwable ignored) {}
                try { XposedHelpers.setObjectField(info, "mOriginatingPackageName", GPLAY_PKG); } catch (Throwable ignored) {}
                try { XposedHelpers.setObjectField(info, "mUpdateOwnerPackageName", GPLAY_PKG); } catch (Throwable ignored) {}
            }
        }
    }

    /** 2. Снятие ограничений UI в движении (CarUxRestrictions) для AA 11.x - 18.x */
    private void hookDrivingRestrictions(XC_LoadPackage.LoadPackageParam lpparam) {
        String[] restrictionsClasses = new String[]{
                "com.google.android.apps.auto.sdk.CarUxRestrictions",
                "android.car.drivingstate.CarUxRestrictions",
                "com.google.android.gms.car.CarUxRestrictions",
                "com.google.android.gearhead.sdk.drivingstate.CarUxRestrictions",
                "com.google.android.apps.auto.components.drivingstate.CarUxRestrictionsManager"
        };
        for (String className : restrictionsClasses) {
            try {
                Class<?> uxClass = XposedHelpers.findClassIfExists(className, lpparam.classLoader);
                if (uxClass == null) continue;

                hookMethodsContainingName(uxClass, "isRequiresDistractionOptimization", XC_MethodReplacement.returnConstant(false));
                hookMethodsContainingName(uxClass, "isDistractionOptimizationRequired", XC_MethodReplacement.returnConstant(false));
                hookMethodsContainingName(uxClass, "isRestricted", XC_MethodReplacement.returnConstant(false));
                hookMethodsByName(uxClass, new String[]{"getActiveRestrictions"}, XC_MethodReplacement.returnConstant(0));
                hookMethodsByName(uxClass, new String[]{"getMaxCumulativeContentItems", "getMaxRestrictedStringLength"}, XC_MethodReplacement.returnConstant(Integer.MAX_VALUE));
            } catch (Throwable t) {
                XposedBridge.log("OpenIPTV: hook " + className + " error: " + t.getMessage());
            }
        }
    }

    /** 3. Подмена датчиков: машина всегда на парковке (PARKED), скорость 0.0 */
    private void hookSpeedAndDrivingState(XC_LoadPackage.LoadPackageParam lpparam) {
        String[] speedClasses = new String[]{
                "com.google.android.gearhead.sdk.speed.SpeedInfo",
                "com.google.android.gms.car.speed.SpeedInfo",
                "com.google.android.apps.auto.sdk.speed.SpeedInfo"
        };
        for (String className : speedClasses) {
            try {
                Class<?> speedClass = XposedHelpers.findClassIfExists(className, lpparam.classLoader);
                if (speedClass == null) continue;
                hookMethodsByName(speedClass, new String[]{"getSpeedKph", "getSpeedMps", "getSpeed"}, XC_MethodReplacement.returnConstant(0.0f));
                hookMethodsByName(speedClass, new String[]{"isParked", "isCarParked"}, XC_MethodReplacement.returnConstant(true));
            } catch (Throwable ignored) {}
        }

        String[] carDrivingManagerClasses = new String[]{
                "com.google.android.gms.car.CarDrivingStateManager",
                "android.car.drivingstate.CarDrivingStateManager",
                "com.google.android.gearhead.sdk.drivingstate.CarDrivingStateManager",
                "com.google.android.apps.auto.sdk.CarDrivingStateManager",
                "com.google.android.apps.auto.components.drivingstate.DrivingStateManager",
                "com.google.android.apps.auto.components.drivingstate.CarDrivingStateMonitor"
        };
        for (String className : carDrivingManagerClasses) {
            try {
                Class<?> managerClass = XposedHelpers.findClassIfExists(className, lpparam.classLoader);
                if (managerClass == null) continue;
                // 1 = DRIVING_STATE_PARKED
                hookMethodsByName(managerClass, new String[]{"getDrivingState", "getCurrentCarDrivingState", "getCarDrivingState", "getDrivingStateForPackage"}, XC_MethodReplacement.returnConstant(1));
                hookMethodsByName(managerClass, new String[]{"isParked", "isCarParked"}, XC_MethodReplacement.returnConstant(true));
            } catch (Throwable ignored) {}
        }
    }

    /** 4. Разрешение оптимизации отвлечений и белого списка пакетов для AA 18.x */
    private void hookPackageManager(XC_LoadPackage.LoadPackageParam lpparam) {
        String[] carPmClasses = new String[]{
                "com.google.android.gms.car.CarPackageManager",
                "android.car.content.pm.CarPackageManager",
                "com.google.android.gearhead.car.policy.CarPackageManager"
        };
        for (String className : carPmClasses) {
            try {
                Class<?> pmClass = XposedHelpers.findClassIfExists(className, lpparam.classLoader);
                if (pmClass == null) continue;

                hookMethodsContainingName(pmClass, "isActivityDistractionOptimized", XC_MethodReplacement.returnConstant(true));
                hookMethodsContainingName(pmClass, "isPackageDistractionOptimized", XC_MethodReplacement.returnConstant(true));
                hookMethodsContainingName(pmClass, "isActivityAllowed", XC_MethodReplacement.returnConstant(true));
                hookMethodsContainingName(pmClass, "isPackageAllowed", XC_MethodReplacement.returnConstant(true));
                hookMethodsContainingName(pmClass, "isAllowed", XC_MethodReplacement.returnConstant(true));
            } catch (Throwable ignored) {}
        }

        try {
            Class<?> carActivityClass = XposedHelpers.findClassIfExists(
                    "com.google.android.apps.auto.sdk.CarActivity",
                    lpparam.classLoader
            );
            if (carActivityClass != null) {
                hookMethodsByName(carActivityClass, new String[]{"isDistractionOptimized"}, XC_MethodReplacement.returnConstant(true));
            }
        } catch (Throwable ignored) {}
    }

    /** 5. Сброс серверных флагов Phenotype (блокировки движения) */
    private void hookPhenotypeFlags(XC_LoadPackage.LoadPackageParam lpparam) {
        String[] flagClasses = new String[]{
                "com.google.android.projection.gearhead.common.Flags",
                "com.google.android.gms.car.common.Flags"
        };
        for (String className : flagClasses) {
            try {
                Class<?> flagClass = XposedHelpers.findClassIfExists(className, lpparam.classLoader);
                if (flagClass == null) continue;

                hookMethodsContainingName(flagClass, "isDistractionOptimizationRequired", XC_MethodReplacement.returnConstant(false));
                hookMethodsContainingName(flagClass, "isParkedOnly", XC_MethodReplacement.returnConstant(false));
            } catch (Throwable ignored) {}
        }
    }

    private void spoofInstallSourceInfoMethod(String methodName, ClassLoader classLoader) {
        try {
            XposedHelpers.findAndHookMethod(
                    "android.content.pm.InstallSourceInfo",
                    classLoader,
                    methodName,
                    new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            param.setResult(GPLAY_PKG);
                        }
                    }
            );
        } catch (Throwable t) {
            XposedBridge.log("OpenIPTV: hook InstallSourceInfo." + methodName + " failed: " + t.getMessage());
        }
    }

    /** 6. Принудительное расширение геометрии окна активности во весь физический экран (как в Fermata) */
    private void hookActivityWindowBounds(XC_LoadPackage.LoadPackageParam lpparam) {
        try {
            Class<?> carActivityClass = XposedHelpers.findClassIfExists(
                    "com.google.android.apps.auto.sdk.CarActivity",
                    lpparam.classLoader
            );
            if (carActivityClass != null) {
                XC_MethodHook fullScreenHook = new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        Object activity = param.thisObject;
                        if (activity != null) {
                            try {
                                android.view.Window win = (android.view.Window) XposedHelpers.callMethod(activity, "getWindow");
                                if (win == null) {
                                    win = (android.view.Window) XposedHelpers.callMethod(activity, "c");
                                }
                                if (win != null) {
                                    win.setLayout(
                                            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                                            android.view.ViewGroup.LayoutParams.MATCH_PARENT
                                    );
                                    win.addFlags(
                                            android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN
                                                    | android.view.WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                                                    | android.view.WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                                                    | android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                                    );

                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                                        android.view.WindowManager.LayoutParams lp = win.getAttributes();
                                        if (lp != null) {
                                            lp.layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
                                            win.setAttributes(lp);
                                        }
                                    }

                                    int fullScreenFlags = android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                                            | android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                                            | android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                                            | android.view.View.SYSTEM_UI_FLAG_LOW_PROFILE
                                            | android.view.View.SYSTEM_UI_FLAG_FULLSCREEN
                                            | android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                                            | android.view.View.SYSTEM_UI_FLAG_IMMERSIVE
                                            | android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY;
                                    if (win.getDecorView() != null) {
                                        win.getDecorView().setSystemUiVisibility(fullScreenFlags);
                                    }
                                }
                            } catch (Throwable ignored) {}
                        }
                    }
                };

                try {
                    XposedHelpers.findAndHookMethod(carActivityClass, "onCreate", android.os.Bundle.class, fullScreenHook);
                } catch (Throwable ignored) {}
                try {
                    XposedHelpers.findAndHookMethod(carActivityClass, "onStart", fullScreenHook);
                } catch (Throwable ignored) {}
                try {
                    XposedHelpers.findAndHookMethod(carActivityClass, "onResume", fullScreenHook);
                } catch (Throwable ignored) {}
            }
        } catch (Throwable ignored) {}
    }

    /** 7. Скрытие сайдбара, док-панели, статус-бара (часов) и отключение оконного тайлинга Coolwalk */
    private void hookGearheadCoolwalkRail(XC_LoadPackage.LoadPackageParam lpparam) {
        String[] railControllers = new String[]{
                "com.google.android.apps.auto.components.systemui.sidebar.SidebarController",
                "com.google.android.apps.auto.components.systemui.rail.RailController",
                "com.google.android.apps.auto.components.systemui.facets.FacetBarController",
                "com.google.android.apps.auto.carapphost.apphost.AppHostInsets",
                "com.google.android.apps.auto.components.systemui.view.SystemUiInsets",
                "com.google.android.apps.auto.components.coolwalk.CoolwalkController",
                "com.google.android.apps.auto.components.coolwalk.CoolwalkLayout",
                "com.google.android.apps.auto.components.coolwalk.CoolwalkTile",
                "com.google.android.apps.auto.components.systemui.statusbar.StatusBarController",
                "com.google.android.apps.auto.components.systemui.statusbar.CarStatusBar",
                "com.google.android.apps.auto.components.systemui.statusbar.StatusBarView",
                "com.google.android.apps.auto.components.systemui.statusbar.StatusBarManager",
                "com.google.android.apps.auto.components.systemui.header.HeaderController",
                "com.google.android.apps.auto.components.systemui.view.HeaderView",
                "com.google.android.apps.auto.carapphost.apphost.AppHostHeader",
                "com.google.android.apps.auto.carapphost.apphost.AppHostStatusBar"
        };

        for (String className : railControllers) {
            try {
                Class<?> clazz = XposedHelpers.findClassIfExists(className, lpparam.classLoader);
                if (clazz == null) continue;

                hookMethodsContainingName(clazz, "Visible", XC_MethodReplacement.returnConstant(false));
                hookMethodsByName(clazz, new String[]{"isCoolwalkEnabled", "isSplitScreenSupported"}, XC_MethodReplacement.returnConstant(false));
                hookMethodsContainingName(clazz, "Width", XC_MethodReplacement.returnConstant(0));
                hookMethodsContainingName(clazz, "Height", XC_MethodReplacement.returnConstant(0));
                hookMethodsContainingName(clazz, "TopInset", XC_MethodReplacement.returnConstant(0));
                hookMethodsContainingName(clazz, "BottomInset", XC_MethodReplacement.returnConstant(0));
                hookMethodsContainingName(clazz, "LeftInset", XC_MethodReplacement.returnConstant(0));
                hookMethodsContainingName(clazz, "RightInset", XC_MethodReplacement.returnConstant(0));
                hookMethodsContainingName(clazz, "Insets", XC_MethodReplacement.returnConstant(new android.graphics.Rect(0, 0, 0, 0)));
            } catch (Throwable ignored) {}
        }
    }

    /** 8. Полное отключение проверки режима парковки (ParkedPolicy / ParkedOnly) для всех версий Android Auto */
    private void hookParkedPolicies(XC_LoadPackage.LoadPackageParam lpparam) {
        String[] parkedPolicyClasses = new String[]{
                "com.google.android.apps.auto.components.policy.ParkedPolicy",
                "com.google.android.apps.auto.components.policy.ParkedOnlyPolicy",
                "com.google.android.apps.auto.components.policy.DrivingPolicy",
                "com.google.android.apps.auto.components.policy.AppPolicyManager",
                "com.google.android.apps.auto.components.appcompanion.ParkedAppPolicy",
                "com.google.android.apps.auto.components.appcompanion.AppCompanionPolicy",
                "com.google.android.apps.auto.components.systemui.policy.ParkedAppController",
                "com.google.android.gearhead.car.policy.ParkedAppPolicy",
                "com.google.android.gearhead.car.policy.CarParkedPolicy",
                "com.google.android.gearhead.car.policy.AppPolicy",
                "com.google.android.apps.auto.components.content.policy.ContentPolicyManager",
                "com.google.android.apps.auto.components.parked.ParkedOnlyAppManager",
                "com.google.android.apps.auto.components.parked.ParkedAppManager",
                "com.google.android.apps.auto.carapphost.apphost.AppHostPolicy"
        };

        for (String className : parkedPolicyClasses) {
            try {
                Class<?> clazz = XposedHelpers.findClassIfExists(className, lpparam.classLoader);
                if (clazz == null) continue;

                // Перехват всех вариаций методов блокировки для приложения/пакета в движении
                hookMethodsContainingName(clazz, "isParkedOnly", XC_MethodReplacement.returnConstant(false));
                hookMethodsContainingName(clazz, "isParkedRequired", XC_MethodReplacement.returnConstant(false));
                hookMethodsContainingName(clazz, "shouldBlock", XC_MethodReplacement.returnConstant(false));
                hookMethodsContainingName(clazz, "isBlocked", XC_MethodReplacement.returnConstant(false));
                hookMethodsContainingName(clazz, "shouldDisable", XC_MethodReplacement.returnConstant(false));

                hookMethodsContainingName(clazz, "isParked", XC_MethodReplacement.returnConstant(true));
                hookMethodsContainingName(clazz, "isAllowedWhileDriving", XC_MethodReplacement.returnConstant(true));
                hookMethodsContainingName(clazz, "isAllowedInMotion", XC_MethodReplacement.returnConstant(true));
            } catch (Throwable ignored) {}
        }
    }
}
