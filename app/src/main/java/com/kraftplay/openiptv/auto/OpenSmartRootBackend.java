package com.kraftplay.openiptv.auto;

import android.content.Context;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.view.Display;
import android.view.MotionEvent;
import android.view.Surface;

import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.InputStreamReader;
import java.util.concurrent.TimeUnit;


final class OpenSmartRootBackend extends IOpenSmartDisplay.Stub {
    private static final String APP_ID = "com.kraftplay.openiptv";
    private final Context context;
    private VirtualDisplay display;
    private Surface output;
    private int width, height, densityDpi;
    private boolean homePending;
    private float dragStartX, dragStartY;
    private boolean dragging;

    OpenSmartRootBackend(Context context) {
        this.context = context.getApplicationContext();
    }

    static boolean isRootAvailable() {
        Process proc = null;
        try {
            proc = new ProcessBuilder("su", "-c", "id").redirectErrorStream(true).start();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(proc.getInputStream()))) {
                String line = reader.readLine();
                boolean finished = proc.waitFor(4, TimeUnit.SECONDS);
                return finished && proc.exitValue() == 0 && line != null && line.contains("uid=0");
            }
        } catch (Throwable ignored) {
            return false;
        } finally {
            if (proc != null && proc.isAlive()) proc.destroyForcibly();
        }
    }

    @Override
    public synchronized int attach(Surface next, int w, int h, int dpi) {
        if (next == null || !next.isValid() || w <= 0 || h <= 0 || dpi <= 0) {
            throw new IllegalArgumentException("Invalid OpenSmart surface");
        }
        if (display != null && !display.getDisplay().isValid()) close();
        if (display == null) {
            int flags = DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY
                    | DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION;
            DisplayManager dm = (DisplayManager) context.getSystemService(Context.DISPLAY_SERVICE);
            if (dm == null) throw new IllegalStateException("DisplayManager unavailable");
            display = dm.createVirtualDisplay("OpenSmartRoot", w, h, dpi, next, flags);
            if (display == null) throw new IllegalStateException("Failed to create OpenSmart VirtualDisplay");
            openLauncher();
            homePending = false;
        } else {
            if (width != w || height != h || densityDpi != dpi) {
                display.resize(w, h, dpi);
            }
            display.setSurface(next);
            if (homePending) {
                openLauncher();
                homePending = false;
            }
        }
        output = next;
        width = w;
        height = h;
        densityDpi = dpi;
        return display.getDisplay().getDisplayId();
    }

    @Override
    public synchronized void showLauncher() {
        if (output == null) homePending = true;
        else openLauncher();
    }

    private void openLauncher() {
        if (display == null) return;
        int id = display.getDisplay().getDisplayId();
        String cmd = "am start --user current --display " + id
                + " -a android.intent.action.MAIN"
                + " -c android.intent.category.LAUNCHER"
                + " -n " + APP_ID + "/" + OpenSmartLauncherActivity.class.getName()
                + " --ei opensmart_display_id " + id;
        runSu(cmd);
    }

    static boolean launchComponentViaRoot(int displayId, String componentFlatten) {
        if (displayId <= 0 || componentFlatten == null || componentFlatten.isEmpty()) return false;
        return runSu("am start --user current --display " + displayId + " -n " + componentFlatten);
    }

    @Override
    public synchronized void tap(float x, float y) {
        if (display == null || x < 0 || x >= width || y < 0 || y >= height) return;
        int id = display.getDisplay().getDisplayId();
        runSu("input touchscreen -d " + id + " tap " + Math.round(x) + " " + Math.round(y));
    }

    @Override
    public synchronized void touch(int action, float x, float y) {
        if (display == null || !Float.isFinite(x) || !Float.isFinite(y)) return;
        float cx = Math.max(0, Math.min(width - 1, x));
        float cy = Math.max(0, Math.min(height - 1, y));
        if (action == MotionEvent.ACTION_DOWN) {
            dragStartX = cx;
            dragStartY = cy;
            dragging = true;
        } else if ((action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) && dragging) {
            dragging = false;
            int id = display.getDisplay().getDisplayId();
            if (Math.hypot(cx - dragStartX, cy - dragStartY) > 6) {
                runSu("input touchscreen -d " + id + " swipe "
                        + Math.round(dragStartX) + " " + Math.round(dragStartY) + " "
                        + Math.round(cx) + " " + Math.round(cy) + " 120");
            }
        }
    }

    @Override
    public synchronized void back() {
        if (display == null) return;
        int id = display.getDisplay().getDisplayId();
        runSu("input -d " + id + " keyevent KEYCODE_BACK");
    }

    @Override
    public synchronized boolean hasActiveOutput() {
        return display != null
                && display.getDisplay().isValid()
                && output != null
                && output.isValid()
                && display.getDisplay().getState() != Display.STATE_OFF;
    }

    @Override
    public synchronized void detachSurface() {
        if (display == null || output == null) return;
        try {
            display.setSurface(null);
        } catch (Throwable ignored) {}
        output = null;
    }

    @Override
    public synchronized boolean detachIfCurrent(Surface removed) {
        detachSurface();
        return true;
    }

    @Override
    public synchronized void close() {
        homePending = false;
        dragging = false;
        if (display != null) {
            try {
                display.release();
            } catch (Throwable ignored) {}
            display = null;
        }
        output = null;
    }

    @Override
    public void destroy() {
        close();
    }

    private static boolean runSu(String command) {
        Process proc = null;
        try {
            proc = new ProcessBuilder("su").redirectErrorStream(true).start();
            try (DataOutputStream os = new DataOutputStream(proc.getOutputStream())) {
                os.writeBytes(command + "\nexit\n");
                os.flush();
            }
            boolean done = proc.waitFor(8, TimeUnit.SECONDS);
            return done && proc.exitValue() == 0;
        } catch (Throwable ignored) {
            return false;
        } finally {
            if (proc != null && proc.isAlive()) proc.destroyForcibly();
        }
    }
}
