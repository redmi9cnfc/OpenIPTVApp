package com.kraftplay.openiptv.auto;

import android.annotation.SuppressLint;
import android.app.ActivityOptions;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Point;
import android.graphics.drawable.Drawable;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Display;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import android.util.LruCache;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import androidx.annotation.NonNull;
import com.kraftplay.openiptv.R;

import com.google.android.apps.auto.sdk.CarActivity;

public class OpenIptvMirrorActivity extends CarActivity implements SurfaceHolder.Callback {

    private Context getCtx() {
        return this;
    }

    private FrameLayout rootContainer;
    private SurfaceView surfaceView;
    private LinearLayout statusBanner;
    private TextView statusText;
    private LinearLayout appsOverlay;
    private GridView appsGridView;
    private Button appsToggleBtn;

    private final ExecutorService bgExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final RootScreenMirror rootScreenMirror = new RootScreenMirror();
    private String rootMirrorError = null;
    private final List<AppEntry> installedApps = new ArrayList<>();
    private final LruCache<String, Drawable> iconCache = new LruCache<>(64);
    private AppGridAdapter appsAdapter;
    private boolean useRootMode = false;
    private float touchDownX = 0f;
    private float touchDownY = 0f;

    private static class AppEntry {
        final String label;
        final String packageName;
        final String activityName;

        AppEntry(String label, String packageName, String activityName) {
            this.label = label;
            this.packageName = packageName;
            this.activityName = activityName;
        }
    }

    private class AppGridAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return installedApps.size();
        }

        @Override
        public AppEntry getItem(int position) {
            return installedApps.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            LinearLayout cell;
            ImageView iconView;
            TextView titleView;
            if (convertView instanceof LinearLayout) {
                cell = (LinearLayout) convertView;
                iconView = (ImageView) cell.getChildAt(0);
                titleView = (TextView) cell.getChildAt(1);
            } else {
                cell = new LinearLayout(getCtx());
                cell.setOrientation(LinearLayout.VERTICAL);
                cell.setGravity(Gravity.CENTER);
                cell.setPadding(12, 16, 12, 16);
                cell.setBackgroundColor(0x33FFFFFF);

                iconView = new ImageView(getCtx());
                LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(96, 96);
                iconLp.bottomMargin = 8;
                cell.addView(iconView, iconLp);

                titleView = new TextView(getCtx());
                titleView.setTextColor(Color.WHITE);
                titleView.setTextSize(13f);
                titleView.setGravity(Gravity.CENTER);
                titleView.setMaxLines(2);
                titleView.setEllipsize(TextUtils.TruncateAt.END);
                cell.addView(titleView, new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                ));
            }
            AppEntry entry = getItem(position);
            titleView.setText(entry.label);
            Drawable cached = iconCache.get(entry.packageName);
            if (cached != null) {
                iconView.setImageDrawable(cached);
            } else {
                iconView.setImageResource(R.mipmap.ic_launcher);
                final String pkg = entry.packageName;
                bgExecutor.execute(() -> {
                    try {
                        Drawable loaded = getCtx().getPackageManager().getApplicationIcon(pkg);
                        if (loaded != null) {
                            iconCache.put(pkg, loaded);
                            mainHandler.post(() -> {
                                if (appsAdapter != null) {
                                    appsAdapter.notifyDataSetChanged();
                                }
                            });
                        }
                    } catch (Throwable ignored) {}
                });
            }
            return cell;
        }
    }

    private VirtualDisplay virtualDisplay;
    private int virtualDisplayId = Display.INVALID_DISPLAY;
    private int vdWidth = 1280;
    private int vdHeight = 720;
    private int containerWidth = 0;
    private int containerHeight = 0;
    private int phoneWidth = 1080;
    private int phoneHeight = 2400;

    private DisplayManager displayManager;

    private final DisplayManager.DisplayListener displayListener = new DisplayManager.DisplayListener() {
        @Override
        public void onDisplayAdded(int displayId) {}

        @Override
        public void onDisplayRemoved(int displayId) {}

        @Override
        public void onDisplayChanged(int displayId) {
            if (displayId == Display.DEFAULT_DISPLAY) {
                updatePhoneResolution();
                recalculateLayoutAndDisplay();
            }
        }
    };

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public void onCreate(Bundle savedInstanceState) {
        setTheme(androidx.appcompat.R.style.Theme_AppCompat_NoActionBar);
        super.onCreate(savedInstanceState);

        refreshPrefs();
        boolean isFullscreen = getFullscreenPref();

        try {
            setIgnoreConfigChanges(0xFFFFFFFF);
            if (getCarUiController() != null) {
                if (getCarUiController().getStatusBarController() != null) {
                    getCarUiController().getStatusBarController().hideAppHeader();
                }
                if (getCarUiController().getMenuController() != null) {
                    getCarUiController().getMenuController().hideMenuButton();
                }
            }
        } catch (Throwable ignored) {}

        if (c() != null && c().getDecorView() != null && isFullscreen) {
            int fullScreenFlags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LOW_PROFILE
                    | View.SYSTEM_UI_FLAG_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_IMMERSIVE
                    | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY;
            c().getDecorView().setSystemUiVisibility(fullScreenFlags);
        }

        displayManager = (DisplayManager) getCtx().getSystemService(Context.DISPLAY_SERVICE);
        updatePhoneResolution();

        rootContainer = new FrameLayout(getCtx());
        rootContainer.setBackgroundColor(Color.BLACK);
        rootContainer.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            int newW = right - left;
            int newH = bottom - top;
            if (newW > 0 && newH > 0 && (newW != (oldRight - oldLeft) || newH != (oldBottom - oldTop))) {
                containerWidth = newW;
                containerHeight = newH;
                recalculateLayoutAndDisplay();
            }
        });

        surfaceView = new SurfaceView(getCtx());
        surfaceView.getHolder().addCallback(this);
        surfaceView.setOnTouchListener((v, event) -> {
            if (v.getWidth() > 0 && v.getHeight() > 0) {
                int targetW = (virtualDisplayId != Display.INVALID_DISPLAY && virtualDisplayId > 0) ? vdWidth : phoneWidth;
                int targetH = (virtualDisplayId != Display.INVALID_DISPLAY && virtualDisplayId > 0) ? vdHeight : phoneHeight;
                float scaleX = (float) targetW / (float) v.getWidth();
                float scaleY = (float) targetH / (float) v.getHeight();
                float mappedX = event.getX() * scaleX;
                float mappedY = event.getY() * scaleY;
                if (virtualDisplayId == Display.INVALID_DISPLAY && TouchInjectionService.isEnabled()) {
                    MotionEvent mapped = MotionEvent.obtain(event);
                    mapped.setLocation(mappedX, mappedY);
                    TouchInjectionService.dispatchMotionEvent(mapped);
                    mapped.recycle();
                } else if (useRootMode) {
                    int action = event.getActionMasked();
                    if (action == MotionEvent.ACTION_DOWN) {
                        touchDownX = mappedX;
                        touchDownY = mappedY;
                    } else if (action == MotionEvent.ACTION_UP) {
                        float dx = Math.abs(mappedX - touchDownX);
                        float dy = Math.abs(mappedY - touchDownY);
                        final int sx = Math.round(touchDownX);
                        final int sy = Math.round(touchDownY);
                        final int ex = Math.round(mappedX);
                        final int ey = Math.round(mappedY);
                        final int targetDisplayId = virtualDisplayId;
                        bgExecutor.execute(() -> {
                            try {
                                String displayFlag = (targetDisplayId != Display.INVALID_DISPLAY && targetDisplayId > 0)
                                        ? "-d " + targetDisplayId + " "
                                        : "";
                                String cmd = (dx > 20f || dy > 20f)
                                        ? "input " + displayFlag + "swipe " + sx + " " + sy + " " + ex + " " + ey + " 180"
                                        : "input " + displayFlag + "tap " + ex + " " + ey;
                                Process p = new ProcessBuilder("su", "-c", cmd).start();
                                p.waitFor();
                            } catch (Throwable ignored) {}
                        });
                    }
                }
            }
            return true;
        });

        rootContainer.addView(
                surfaceView,
                new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        Gravity.CENTER
                )
        );

        appsOverlay = new LinearLayout(getCtx());
        appsOverlay.setOrientation(LinearLayout.VERTICAL);
        appsOverlay.setBackgroundColor(0xE6101218);
        appsOverlay.setPadding(24, 24, 24, 24);

        TextView appsHeader = new TextView(getCtx());
        appsHeader.setText("OpenMirror — Все приложения");
        appsHeader.setTextColor(Color.WHITE);
        appsHeader.setTextSize(18f);
        appsHeader.setPadding(8, 0, 8, 16);
        appsOverlay.addView(appsHeader);

        appsGridView = new GridView(getCtx());
        appsGridView.setNumColumns(4);
        appsGridView.setHorizontalSpacing(14);
        appsGridView.setVerticalSpacing(14);
        appsGridView.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        appsAdapter = new AppGridAdapter();
        appsGridView.setAdapter(appsAdapter);
        appsGridView.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < installedApps.size()) {
                launchAppInMirror(installedApps.get(position));
            }
        });
        appsOverlay.addView(appsGridView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
        ));

        rootContainer.addView(
                appsOverlay,
                new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                )
        );

        appsToggleBtn = new Button(getCtx());
        appsToggleBtn.setText("Экран");
        appsToggleBtn.setBackgroundColor(0xCC222633);
        appsToggleBtn.setTextColor(Color.WHITE);
        appsToggleBtn.setOnClickListener(v -> {
            boolean showingApps = appsOverlay.getVisibility() == View.VISIBLE;
            appsOverlay.setVisibility(showingApps ? View.GONE : View.VISIBLE);
            appsToggleBtn.setText(showingApps ? "Приложения" : "Экран");
        });
        FrameLayout.LayoutParams toggleLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.END
        );
        toggleLp.setMargins(16, 16, 16, 16);
        rootContainer.addView(appsToggleBtn, toggleLp);

        loadInstalledApps();

        statusText = new TextView(getCtx());
        statusText.setTextColor(Color.WHITE);
        statusText.setTextSize(15f);
        statusText.setText(getString(R.string.mirror_unlock_phone));

        Button actionBtn = new Button(getCtx());
        actionBtn.setText(getString(R.string.mirror_enable_control));
        actionBtn.setOnClickListener(v -> {
            Intent intent = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getCtx().startActivity(intent);
        });

        statusBanner = new LinearLayout(getCtx());
        statusBanner.setOrientation(LinearLayout.HORIZONTAL);
        statusBanner.setGravity(Gravity.CENTER_VERTICAL);
        statusBanner.setBackgroundColor(0xCC1A1A24);
        statusBanner.setPadding(24, 14, 24, 14);
        statusBanner.addView(statusText, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        statusBanner.addView(actionBtn);

        rootContainer.addView(
                statusBanner,
                new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        Gravity.BOTTOM
                )
        );

        setContentView(rootContainer);
        if (displayManager != null) {
            displayManager.registerDisplayListener(displayListener, new Handler(Looper.getMainLooper()));
        }
    }

    private void refreshPrefs() {
        SharedPreferences iptvPrefs = getCtx().getSharedPreferences("iptv_prefs", MODE_PRIVATE);
        SharedPreferences legacyPrefs = getCtx().getSharedPreferences("com.kraftplay.openiptv_preferences", MODE_PRIVATE);
        useRootMode = (iptvPrefs != null && iptvPrefs.getBoolean("aa_use_root", false))
                || (legacyPrefs != null && legacyPrefs.getBoolean("aa_use_root", false));
    }

    private boolean getFullscreenPref() {
        SharedPreferences iptvPrefs = getCtx().getSharedPreferences("iptv_prefs", MODE_PRIVATE);
        if (iptvPrefs != null && iptvPrefs.contains("car_fullscreen_mode")) {
            return iptvPrefs.getBoolean("car_fullscreen_mode", true);
        }
        SharedPreferences legacyPrefs = getCtx().getSharedPreferences("com.kraftplay.openiptv_preferences", MODE_PRIVATE);
        return legacyPrefs == null || legacyPrefs.getBoolean("car_fullscreen_mode", true);
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshPrefs();
        updateStatusBanner();
        if (useRootMode && !rootScreenMirror.isRunning() && surfaceView != null
                && surfaceView.getHolder().getSurface() != null && surfaceView.getHolder().getSurface().isValid()) {
            startRootMirror(surfaceView.getHolder());
        }
    }

    private void loadInstalledApps() {
        bgExecutor.execute(() -> {
            try {
                PackageManager pm = getCtx().getPackageManager();
                Intent mainIntent = new Intent(Intent.ACTION_MAIN, null);
                mainIntent.addCategory(Intent.CATEGORY_LAUNCHER);
                List<ResolveInfo> resolveInfos = pm.queryIntentActivities(mainIntent, 0);
                List<AppEntry> result = new ArrayList<>();
                for (ResolveInfo ri : resolveInfos) {
                    if (ri.activityInfo == null) continue;
                    String pkg = ri.activityInfo.packageName;
                    String cls = ri.activityInfo.name;
                    CharSequence labelCs = ri.loadLabel(pm);
                    String label = labelCs != null ? labelCs.toString() : pkg;
                    result.add(new AppEntry(label, pkg, cls));
                }
                Collections.sort(result, (a, b) -> a.label.compareToIgnoreCase(b.label));
                mainHandler.post(() -> {
                    installedApps.clear();
                    installedApps.addAll(result);
                    if (appsAdapter != null) {
                        appsAdapter.notifyDataSetChanged();
                    }
                });
            } catch (Throwable ignored) {}
        });
    }

    private void launchAppOnDisplay(AppEntry entry, int displayId) {
        if (useRootMode) {
            bgExecutor.execute(() -> {
                try {
                    String component = entry.packageName + "/" + entry.activityName;
                    String cmd = (displayId != Display.INVALID_DISPLAY && displayId > 0)
                            ? "am start --display " + displayId + " -n " + component
                            : "am start -n " + component;
                    Process p = new ProcessBuilder("su", "-c", cmd).start();
                    p.waitFor();
                } catch (Throwable ignored) {}
            });
            if (displayId != Display.INVALID_DISPLAY && displayId > 0) {
                return;
            }
        }
        try {
            PackageManager pm = getCtx().getPackageManager();
            Intent launchIntent = pm.getLaunchIntentForPackage(entry.packageName);
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                if (displayId != Display.INVALID_DISPLAY && displayId > 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    ActivityOptions opts = ActivityOptions.makeBasic().setLaunchDisplayId(displayId);
                    getCtx().getApplicationContext().startActivity(launchIntent, opts.toBundle());
                } else {
                    getCtx().getApplicationContext().startActivity(launchIntent);
                }
            }
        } catch (Throwable ignored) {}
    }

    private void launchAppInMirror(AppEntry entry) {
        refreshPrefs();
        appsOverlay.setVisibility(View.GONE);
        if (appsToggleBtn != null) {
            appsToggleBtn.setText("Приложения");
        }

        if (virtualDisplay != null && virtualDisplayId > 0) {
            launchAppOnDisplay(entry, virtualDisplayId);
            return;
        }

        if (useRootMode) {
            bgExecutor.execute(() -> {
                try {
                    new ProcessBuilder("su", "-c", "appops set " + getCtx().getPackageName() + " PROJECT_MEDIA allow")
                            .start().waitFor();
                } catch (Throwable ignored) {}
            });
        }

        if (MirrorProjectionService.mediaProjection != null) {
            rootScreenMirror.stop();
            if (surfaceView != null && surfaceView.getHolder().getSurface() != null && surfaceView.getHolder().getSurface().isValid()) {
                createOrUpdateVirtualDisplay(MirrorProjectionService.mediaProjection, surfaceView.getHolder(), true);
            }
            updateStatusBanner();
            launchAppOnDisplay(entry, virtualDisplayId);
        } else {
            MirrorProjectionService.requestProjection(getCtx().getApplicationContext(), mp -> {
                updateStatusBanner();
                if (mp != null && surfaceView != null && surfaceView.getHolder().getSurface() != null && surfaceView.getHolder().getSurface().isValid()) {
                    rootScreenMirror.stop();
                    createOrUpdateVirtualDisplay(mp, surfaceView.getHolder(), true);
                    launchAppOnDisplay(entry, virtualDisplayId);
                } else if (useRootMode) {
                    if (!rootScreenMirror.isRunning() && surfaceView != null && surfaceView.getHolder().getSurface() != null && surfaceView.getHolder().getSurface().isValid()) {
                        startRootMirror(surfaceView.getHolder());
                    }
                    launchAppOnDisplay(entry, Display.INVALID_DISPLAY);
                }
            });
        }
    }

    private void updateStatusBanner() {
        boolean hasProjection = useRootMode ? (rootMirrorError == null) : (MirrorProjectionService.mediaProjection != null);
        boolean hasTouch = TouchInjectionService.isEnabled() || useRootMode;

        if (!hasProjection) {
            statusBanner.setVisibility(View.VISIBLE);
            statusText.setText(rootMirrorError != null ? rootMirrorError : getString(R.string.mirror_confirm_projection));
        } else if (!hasTouch) {
            statusBanner.setVisibility(View.VISIBLE);
            statusText.setText(getString(R.string.mirror_enable_accessibility));
        } else {
            statusBanner.setVisibility(View.GONE);
        }
    }

    @SuppressWarnings("deprecation")
    private void updatePhoneResolution() {
        WindowManager wm = (WindowManager) getCtx().getSystemService(Context.WINDOW_SERVICE);
        if (wm != null) {
            Point size = new Point();
            wm.getDefaultDisplay().getRealSize(size);
            if (size.x > 0 && size.y > 0) {
                phoneWidth = size.x;
                phoneHeight = size.y;
            }
        }
    }

    private void recalculateLayoutAndDisplay() {
        if (containerWidth <= 0 || containerHeight <= 0 || phoneWidth <= 0 || phoneHeight <= 0) return;

        final boolean isIndependent = (virtualDisplay != null && virtualDisplayId > 0);
        int targetW;
        int targetH;
        if (isIndependent) {
            targetW = containerWidth;
            targetH = containerHeight;
            vdWidth = targetW;
            vdHeight = targetH;
        } else {
            float scale = Math.min(
                    (float) containerWidth / (float) phoneWidth,
                    (float) containerHeight / (float) phoneHeight
            );
            targetW = Math.max(1, Math.round(phoneWidth * scale));
            targetH = Math.max(1, Math.round(phoneHeight * scale));
        }

        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) surfaceView.getLayoutParams();
        if (lp.width != targetW || lp.height != targetH) {
            lp.width = targetW;
            lp.height = targetH;
            lp.gravity = Gravity.CENTER;
            surfaceView.setLayoutParams(lp);
        }

        try {
            if (virtualDisplay != null && surfaceView.getHolder().getSurface() != null && surfaceView.getHolder().getSurface().isValid()) {
                int dpi = getCtx().getResources().getDisplayMetrics().densityDpi;
                virtualDisplay.resize(targetW, targetH, dpi);
                virtualDisplay.setSurface(surfaceView.getHolder().getSurface());
            }
        } catch (Throwable ignored) {}
    }

    private void createOrUpdateVirtualDisplay(android.media.projection.MediaProjection mp, SurfaceHolder holder, boolean independentDisplay) {
        if (mp == null || holder == null || holder.getSurface() == null || !holder.getSurface().isValid()) return;
        try {
            int w = (independentDisplay && containerWidth > 0) ? containerWidth
                    : (surfaceView.getWidth() > 0 ? surfaceView.getWidth() : 1280);
            int h = (independentDisplay && containerHeight > 0) ? containerHeight
                    : (surfaceView.getHeight() > 0 ? surfaceView.getHeight() : 720);
            int dpi = getCtx().getResources().getDisplayMetrics().densityDpi;

            if (virtualDisplay != null) {
                virtualDisplay.release();
                virtualDisplay = null;
                virtualDisplayId = Display.INVALID_DISPLAY;
            }
            int flags = independentDisplay
                    ? (DisplayManager.VIRTUAL_DISPLAY_FLAG_PUBLIC
                    | DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY
                    | DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION)
                    : DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR;
            virtualDisplay = mp.createVirtualDisplay(
                    "OpenIPTV-Mirror",
                    w,
                    h,
                    dpi,
                    flags,
                    holder.getSurface(),
                    null,
                    null
            );
            if (independentDisplay && virtualDisplay != null && virtualDisplay.getDisplay() != null) {
                virtualDisplayId = virtualDisplay.getDisplay().getDisplayId();
                vdWidth = w;
                vdHeight = h;
            } else {
                virtualDisplayId = Display.INVALID_DISPLAY;
            }
            recalculateLayoutAndDisplay();
        } catch (SecurityException se) {
            MirrorProjectionService.mediaProjection = null;
            virtualDisplayId = Display.INVALID_DISPLAY;
            updateStatusBanner();
        } catch (Throwable ignored) {}
    }

    private void startRootMirror(SurfaceHolder holder) {
        if (holder == null || holder.getSurface() == null || !holder.getSurface().isValid()) return;
        int w = surfaceView.getWidth() > 0 ? surfaceView.getWidth() : phoneWidth;
        int h = surfaceView.getHeight() > 0 ? surfaceView.getHeight() : phoneHeight;
        // Ограничиваем разрешение до 1280px по длинной стороне для высокой скорости H264/MediaCodec
        float maxSide = Math.max(w, h);
        if (maxSide > 1280f) {
            float k = 1280f / maxSide;
            w = Math.round(w * k);
            h = Math.round(h * k);
        }
        rootMirrorError = null;
        rootScreenMirror.start(holder.getSurface(), w, h, new RootScreenMirror.Callback() {
            @Override
            public void onStarted() {
                mainHandler.post(() -> {
                    rootMirrorError = null;
                    updateStatusBanner();
                });
            }

            @Override
            public void onError(String message) {
                mainHandler.post(() -> {
                    rootMirrorError = message;
                    updateStatusBanner();
                });
            }
        });
    }

    @Override
    public void surfaceCreated(@NonNull SurfaceHolder holder) {
        refreshPrefs();
        if (useRootMode) {
            updateStatusBanner();
            startRootMirror(holder);
        } else {
            MirrorProjectionService.requestProjection(getCtx().getApplicationContext(), mp -> {
                updateStatusBanner();
                createOrUpdateVirtualDisplay(mp, holder, false);
            });
        }
    }

    @Override
    public void surfaceChanged(@NonNull SurfaceHolder holder, int format, int width, int height) {
        try {
            if (useRootMode) {
                if (width > 0 && height > 0 && holder.getSurface() != null && holder.getSurface().isValid()) {
                    rootScreenMirror.updateSurface(holder.getSurface(), width, height);
                }
            } else if (width > 0 && height > 0 && virtualDisplay != null && holder.getSurface() != null && holder.getSurface().isValid()) {
                virtualDisplay.resize(width, height, getCtx().getResources().getDisplayMetrics().densityDpi);
                virtualDisplay.setSurface(holder.getSurface());
            }
        } catch (Throwable ignored) {}
    }

    @Override
    public void surfaceDestroyed(@NonNull SurfaceHolder holder) {
        rootScreenMirror.stop();
        if (virtualDisplay != null) {
            virtualDisplay.release();
            virtualDisplay = null;
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            if (virtualDisplayId == Display.INVALID_DISPLAY && TouchInjectionService.dispatchBack()) {
                return true;
            }
            if (useRootMode) {
                final int targetDisplayId = virtualDisplayId;
                bgExecutor.execute(() -> {
                    try {
                        String cmd = (targetDisplayId != Display.INVALID_DISPLAY && targetDisplayId > 0)
                                ? "input -d " + targetDisplayId + " keyevent 4"
                                : "input keyevent 4";
                        new ProcessBuilder("su", "-c", cmd).start().waitFor();
                    } catch (Throwable ignored) {}
                });
                return true;
            }
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public void onDestroy() {
        rootScreenMirror.stop();
        if (displayManager != null) {
            displayManager.unregisterDisplayListener(displayListener);
        }
        if (virtualDisplay != null) {
            virtualDisplay.release();
            virtualDisplay = null;
        }
        MirrorProjectionService.stopAll(getCtx());
        bgExecutor.shutdownNow();
        super.onDestroy();
    }
}
