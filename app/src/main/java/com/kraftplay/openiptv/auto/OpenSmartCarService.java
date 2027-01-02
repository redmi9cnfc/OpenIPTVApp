package com.kraftplay.openiptv.auto;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.RemoteException;
import android.view.MotionEvent;

import androidx.annotation.NonNull;
import androidx.car.app.AppManager;
import androidx.car.app.CarAppService;
import androidx.car.app.CarContext;
import androidx.car.app.Screen;
import androidx.car.app.Session;
import androidx.car.app.SessionInfo;
import androidx.car.app.SurfaceCallback;
import androidx.car.app.SurfaceContainer;
import androidx.car.app.model.Action;
import androidx.car.app.model.ActionStrip;
import androidx.car.app.model.CarIcon;
import androidx.car.app.model.MessageTemplate;
import androidx.car.app.model.Template;
import androidx.car.app.navigation.model.NavigationTemplate;
import androidx.car.app.validation.HostValidator;
import androidx.core.graphics.drawable.IconCompat;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;

import com.kraftplay.openiptv.R;
import com.kraftplay.openiptv.ui.I18nKt;
import com.kraftplay.openiptv.util.AppLogger;

import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import rikka.shizuku.Shizuku;


public final class OpenSmartCarService extends CarAppService {

    public static final String PREFS_MAIN = "iptv_prefs";
    public static final String KEY_BACKEND = "opensmart_backend";

    @NonNull
    @Override
    public HostValidator createHostValidator() {
        return HostValidator.ALLOW_ALL_HOSTS_VALIDATOR;
    }

    public int getMinCarApiLevel() {
        return 1;
    }

    @NonNull
    @Override
    public Session onCreateSession(@NonNull SessionInfo sessionInfo) {
        return new Session() {
            @NonNull
            @Override
            public Screen onCreateScreen(@NonNull Intent intent) {
                return new OpenSmartScreen(getCarContext());
            }
        };
    }

    static final class OpenSmartScreen extends Screen implements DefaultLifecycleObserver {
        private static final int SHIZUKU_REQ_CODE = 421;
        private static final long START_TIMEOUT_MS = 8_000L;

        private final ExecutorService calls = Executors.newSingleThreadExecutor();
        private final Handler main = new Handler(Looper.getMainLooper());

        private Binding binding;
        private IOpenSmartDisplay remote;
        private boolean usingRoot;
        private Output callback;
        private boolean started, resumed, closed, homePending, retryUsed;
        private long pausedRevision = -1;
        private long surfaceRevision;
        private float anchorX = -1, x, y;
        private int width, height;
        private boolean dragging;
        private PowerManager.WakeLock wakeLock;
        private String statusMessage = I18nKt.tr("Запуск OpenSmart…");

        private final Shizuku.OnBinderReceivedListener onBinder = this::authorize;
        private final Shizuku.OnRequestPermissionResultListener onPermission = (code, result) -> {
            if (code == SHIZUKU_REQ_CODE && result == PackageManager.PERMISSION_GRANTED) {
                authorize();
            }
        };

        private final Runnable outputCheck = this::checkOutput;
        private final Runnable endScroll = () -> finishGesture(MotionEvent.ACTION_UP);
        private final Runnable retryBinding = this::authorize;
        private final Runnable bindingTimeout = () -> {
            if (!closed && binding != null && remote == null) {
                AppLogger.w("OpenSmart", "Shizuku service timeout");
                binding.disconnected(I18nKt.tr("Тайм-аут подключения Shizuku"));
            }
        };
        private final Runnable surfaceTimeout = () -> {
            if (closed || !started || callback == null) return;
            resetOutput();
            if (retryUsed) {
                setMessage(I18nKt.tr("Не удалось получить экран Android Auto"));
            } else {
                retryUsed = true;
                updateCallback();
            }
        };

        OpenSmartScreen(CarContext ctx) {
            super(ctx);
            AaSidebarController.observe(this);
            getLifecycle().addObserver(this);
            try {
                Shizuku.addRequestPermissionResultListener(onPermission);
                Shizuku.addBinderReceivedListenerSticky(onBinder);
            } catch (Throwable t) {
                AppLogger.w("OpenSmart", "Shizuku listener init failed", t);
            }
            authorize();
        }

        private String getBackendPreference() {
            SharedPreferences prefs = getCarContext().getSharedPreferences(PREFS_MAIN, Context.MODE_PRIVATE);
            return prefs.getString(KEY_BACKEND, "auto");
        }

        private void authorize() {
            if (closed || remote != null || binding != null) return;
            String mode = getBackendPreference();

            if ("root".equals(mode)) {
                startRootBackend();
                return;
            }

            boolean shizukuRunning = false;
            try {
                shizukuRunning = Shizuku.pingBinder();
            } catch (Throwable ignored) {}

            if (shizukuRunning) {
                try {
                    if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                        setMessage(I18nKt.tr("Разрешите доступ Shizuku для OpenIPTV"));
                        Shizuku.requestPermission(SHIZUKU_REQ_CODE);
                        return;
                    }
                    usingRoot = false;
                    binding = new Binding();
                    setMessage(I18nKt.tr("Подключение к Shizuku…"));
                    Shizuku.bindUserService(binding.args, binding);
                    main.postDelayed(bindingTimeout, 15_000L);
                    return;
                } catch (Throwable t) {
                    releaseBinding();
                    if ("shizuku".equals(mode)) {
                        setMessage(I18nKt.tr("Ошибка Shizuku: {0}", t.getMessage()));
                        return;
                    }
                }
            }

            if ("auto".equals(mode)) {
                startRootBackend();
            } else {
                setMessage(I18nKt.tr("Запустите Shizuku и разрешите доступ OpenIPTV"));
            }
        }

        private void startRootBackend() {
            setMessage(I18nKt.tr("Проверка Root-доступа…"));
            calls.execute(() -> {
                boolean hasRoot = OpenSmartRootBackend.isRootAvailable();
                main.post(() -> {
                    if (closed || remote != null) return;
                    if (!hasRoot) {
                        setMessage(I18nKt.tr("Запустите Shizuku или предоставьте Root для OpenSmart"));
                        return;
                    }
                    usingRoot = true;
                    remote = new OpenSmartRootBackend(getCarContext());
                    setMessage(null);
                    if (homePending) {
                        homePending = false;
                        input(IOpenSmartDisplay::showLauncher);
                    }
                    updateCallback();
                });
            });
        }

        private void restartDisplay() {
            main.removeCallbacks(retryBinding);
            retryUsed = false;
            resetOutput();
            releaseBinding();
            remote = null;
            usingRoot = false;
            authorize();
        }

        private void setMessage(String value) {
            if (closed) return;
            boolean same = (statusMessage == null && value == null)
                    || (statusMessage != null && statusMessage.equals(value));
            if (same) return;
            statusMessage = value;
            invalidate();
        }

        private void releaseBinding() {
            main.removeCallbacks(bindingTimeout);
            Binding old = binding;
            binding = null;
            if (!usingRoot) {
                remote = null;
            }
            if (old == null) return;
            try { Shizuku.unbindUserService(old.args, old, true); } catch (Throwable ignored) {}
            try { Shizuku.unbindUserService(old.args, old, false); } catch (Throwable ignored) {}
        }

        private final class Binding implements ServiceConnection {
            final Shizuku.UserServiceArgs args = new Shizuku.UserServiceArgs(
                    new ComponentName(getCarContext(), OpenSmartDisplay.class))
                    .daemon(false)
                    .tag(UUID.randomUUID().toString())
                    .processNameSuffix("opensmart");

            @Override
            public void onServiceConnected(ComponentName name, IBinder binder) {
                if (closed || binding != this) return;
                main.removeCallbacks(bindingTimeout);
                remote = IOpenSmartDisplay.Stub.asInterface(binder);
                setMessage(null);
                if (homePending) {
                    homePending = false;
                    input(IOpenSmartDisplay::showLauncher);
                }
                updateCallback();
            }

            @Override
            public void onServiceDisconnected(ComponentName name) {
                disconnected(I18nKt.tr("Соединение с Shizuku потеряно"));
            }

            private void disconnected(String reason) {
                if (closed || binding != this) return;
                releaseBinding();
                updateCallback();
                if (!retryUsed) {
                    retryUsed = true;
                    setMessage(I18nKt.tr("Переподключение…"));
                    main.postDelayed(retryBinding, 500L);
                } else {
                    setMessage(reason);
                }
            }
        }

        @Override
        public void onStart(@NonNull LifecycleOwner owner) {
            started = true;
            updateCallback();
        }

        @Override
        public void onStop(@NonNull LifecycleOwner owner) {
            started = false;
            updateCallback();
        }

        @Override
        public void onPause(@NonNull LifecycleOwner owner) {
            resumed = false;
            pausedRevision = surfaceRevision;
            main.removeCallbacks(outputCheck);
        }

        @Override
        public void onResume(@NonNull LifecycleOwner owner) {
            resumed = true;
            if (pausedRevision == surfaceRevision && width > 0 && callback != null && statusMessage == null) {
                reconnectOutput();
            } else {
                scheduleCheck();
            }
            pausedRevision = -1;
        }

        private void scheduleCheck() {
            main.removeCallbacks(outputCheck);
            if (resumed && callback != null && width > 0 && statusMessage == null) {
                main.postDelayed(outputCheck, 4_000L);
            }
        }

        private void checkOutput() {
            IOpenSmartDisplay service = remote;
            if (!resumed || callback == null || service == null || closed) return;
            long revision = surfaceRevision;
            calls.execute(() -> {
                boolean active;
                try {
                    active = service.hasActiveOutput();
                } catch (RemoteException | RuntimeException ex) {
                    active = false;
                }
                boolean healthy = active;
                main.post(() -> {
                    if (!resumed || closed || callback == null || revision != surfaceRevision || remote != service) return;
                    if (healthy) {
                        scheduleCheck();
                    } else {
                        reconnectOutput();
                    }
                });
            });
        }

        private void reconnectOutput() {
            resetOutput();
            updateCallback();
        }

        private void resetOutput() {
            main.removeCallbacks(surfaceTimeout);
            if (callback == null) return;
            callback = null;
            try {
                getCarContext().getCarService(AppManager.class).setSurfaceCallback(null);
            } catch (Throwable ignored) {}
            detach(false);
        }

        private void updateCallback() {
            boolean listen = started && remote != null && !closed && statusMessage == null;
            if (listen == (callback != null)) return;
            callback = listen ? new Output() : null;
            try {
                getCarContext().getCarService(AppManager.class).setSurfaceCallback(callback);
            } catch (Throwable ignored) {}
            main.removeCallbacks(surfaceTimeout);
            if (listen) {
                main.postDelayed(surfaceTimeout, START_TIMEOUT_MS);
            } else if (!closed) {
                detach(false);
            }
        }

        private final class Output implements SurfaceCallback {
            @Override
            public void onSurfaceAvailable(@NonNull SurfaceContainer container) {
                if (callback == this && container.getSurface() != null && container.getSurface().isValid()) {
                    main.removeCallbacks(surfaceTimeout);
                    attach(container);
                } else {
                    release(container);
                }
            }

            @Override
            public void onSurfaceDestroyed(@NonNull SurfaceContainer container) {
                if (callback == this) remove(container);
                else release(container);
            }

            @Override
            public void onClick(float px, float py) {
                if (callback == this) OpenSmartScreen.this.onClick(px, py);
            }

            @Override
            public void onScroll(float dx, float dy) {
                if (callback == this) OpenSmartScreen.this.onScroll(dx, dy);
            }
        }

        private void attach(SurfaceContainer container) {
            IOpenSmartDisplay service = remote;
            if (service == null) return;
            long revision = ++surfaceRevision;
            width = container.getWidth();
            height = container.getHeight();
            calls.execute(() -> {
                try {
                    if (container.getSurface() == null || !container.getSurface().isValid()) return;
                    service.attach(container.getSurface(), container.getWidth(), container.getHeight(), container.getDpi());
                    main.post(() -> {
                        if (surfaceRevision != revision || remote != service || closed) return;
                        main.removeCallbacks(surfaceTimeout);
                        retryUsed = false;
                        setMessage(null);
                        scheduleCheck();
                        keepDisplayOn();
                    });
                } catch (RemoteException | RuntimeException ex) {
                    main.post(() -> {
                        if (!closed && remote == service && surfaceRevision == revision) {
                            AppLogger.e("OpenSmart", "attach failed", ex);
                            setMessage(I18nKt.tr("Ошибка OpenSmart: {0}", ex.getMessage()));
                        }
                    });
                } finally {
                    if (!usingRoot) {
                        release(container);
                    }
                }
            });
        }

        private static void release(SurfaceContainer container) {
            if (container != null && container.getSurface() != null) {
                try { container.getSurface().release(); } catch (Throwable ignored) {}
            }
        }

        private void keepDisplayOn() {
            if (!started || closed || wakeLock != null) return;
            try {
                PowerManager power = getCarContext().getSystemService(PowerManager.class);
                if (power != null) {
                    wakeLock = power.newWakeLock(PowerManager.SCREEN_DIM_WAKE_LOCK, "OpenIPTV:OpenSmart");
                    wakeLock.acquire();
                }
            } catch (Throwable ignored) {}
        }

        private void onClick(float px, float py) {
            anchorX = px;
            finishGesture(MotionEvent.ACTION_UP);
            input(service -> service.tap(px, py));
        }

        private void beginGesture(float px, float py) {
            x = px;
            y = py;
            dragging = true;
            input(service -> service.touch(MotionEvent.ACTION_DOWN, px, py));
        }

        private void move(float px, float py) {
            x = Math.max(0, Math.min(width - 1, px));
            y = Math.max(0, Math.min(height - 1, py));
            float nextX = x, nextY = y;
            input(service -> service.touch(MotionEvent.ACTION_MOVE, nextX, nextY));
        }

        private void finishGesture(int action) {
            main.removeCallbacks(endScroll);
            if (!dragging) return;
            dragging = false;
            float endX = x, endY = y;
            input(service -> service.touch(action, endX, endY));
        }

        private void onScroll(float dx, float dy) {
            if (width <= 0 || height <= 0 || remote == null) return;
            if (!dragging) {
                beginGesture(anchorX < 0 ? width / 2f : anchorX, height / 2f);
                if (Math.max(Math.abs(dx), Math.abs(dy)) > 32) {
                    float midX = x - dx / 2f, midY = y - dy / 2f;
                    move(midX, midY);
                    dx /= 2f;
                    dy /= 2f;
                }
            }
            move(x - dx, y - dy);
            main.removeCallbacks(endScroll);
            main.postDelayed(endScroll, 180L);
        }

        private interface InputAction {
            void send(IOpenSmartDisplay service) throws RemoteException;
        }

        private void input(InputAction action) {
            IOpenSmartDisplay service = remote;
            if (closed || service == null) return;
            calls.execute(() -> {
                try {
                    action.send(service);
                } catch (RemoteException | RuntimeException ex) {
                    main.post(() -> {
                        if (!closed && remote == service) {
                            setMessage(I18nKt.tr("Ошибка ввода: {0}", ex.getMessage()));
                        }
                    });
                }
            });
        }

        private void detach(boolean ending) {
            main.removeCallbacks(outputCheck);
            if (wakeLock != null) {
                try {
                    if (wakeLock.isHeld()) wakeLock.release();
                } catch (Throwable ignored) {}
                wakeLock = null;
            }
            finishGesture(MotionEvent.ACTION_CANCEL);
            width = height = 0;
            anchorX = -1;
            surfaceRevision++;
            IOpenSmartDisplay service = remote;
            if (service != null) {
                calls.execute(() -> {
                    try {
                        if (ending) service.close();
                        else service.detachSurface();
                    } catch (RemoteException | RuntimeException ignored) {}
                });
            }
        }

        private void remove(SurfaceContainer container) {
            IOpenSmartDisplay service = remote;
            long revision = surfaceRevision;
            if (service == null) {
                release(container);
                return;
            }
            calls.execute(() -> {
                try {
                    if (service.detachIfCurrent(container.getSurface())) {
                        main.post(() -> {
                            if (surfaceRevision != revision || closed) return;
                            finishGesture(MotionEvent.ACTION_CANCEL);
                            width = height = 0;
                            anchorX = -1;
                            main.removeCallbacks(outputCheck);
                            if (started && callback != null && statusMessage == null) {
                                main.removeCallbacks(surfaceTimeout);
                                main.postDelayed(surfaceTimeout, START_TIMEOUT_MS);
                            }
                        });
                    }
                } catch (RemoteException | RuntimeException ignored) {
                } finally {
                    if (!usingRoot) {
                        release(container);
                    }
                }
            });
        }

        private void toggleAaSidebar() {
            AaSidebarController.toggle(getCarContext(), this);
            invalidate();
        }

        @Override
        public void onDestroy(@NonNull LifecycleOwner owner) {
            closed = true;
            main.removeCallbacks(bindingTimeout);
            main.removeCallbacks(surfaceTimeout);
            main.removeCallbacks(retryBinding);
            try {
                Shizuku.removeBinderReceivedListener(onBinder);
                Shizuku.removeRequestPermissionResultListener(onPermission);
            } catch (Throwable ignored) {}
            updateCallback();
            detach(true);
            releaseBinding();
            calls.shutdown();
        }

        @NonNull
        @Override
        public Template onGetTemplate() {
            int sidebarIconRes = AaSidebarController.isCurrentlyCollapsed()
                    ? R.drawable.ic_sidebar_expand
                    : R.drawable.ic_sidebar_collapse;
            Action toggleSidebar = new Action.Builder()
                    .setIcon(new CarIcon.Builder(IconCompat.createWithResource(getCarContext(), sidebarIconRes)).build())
                    .setOnClickListener(this::toggleAaSidebar)
                    .build();

            if (statusMessage != null) {
                return new MessageTemplate.Builder(statusMessage)
                        .setTitle(getCarContext().getString(R.string.app_name_opensmart))
                        .setHeaderAction(Action.APP_ICON)
                        .addAction(new Action.Builder()
                                .setTitle(I18nKt.tr("Повторить"))
                                .setOnClickListener(this::restartDisplay)
                                .build())
                        .addAction(new Action.Builder(toggleSidebar)
                                .setTitle(AaSidebarController.isCurrentlyCollapsed()
                                        ? I18nKt.tr("Показать панель")
                                        : I18nKt.tr("Скрыть панель"))
                                .build())
                        .build();
            }

            Action back = new Action.Builder()
                    .setIcon(CarIcon.BACK)
                    .setOnClickListener(() -> input(IOpenSmartDisplay::back))
                    .build();

            Action apps = new Action.Builder()
                    .setIcon(new CarIcon.Builder(IconCompat.createWithResource(getCarContext(), R.drawable.ic_opensmart_home)).build())
                    .setOnClickListener(() -> {
                        finishGesture(MotionEvent.ACTION_CANCEL);
                        anchorX = -1;
                        if (remote == null) homePending = true;
                        else input(IOpenSmartDisplay::showLauncher);
                    })
                    .build();

            ActionStrip strip = new ActionStrip.Builder()
                    .addAction(toggleSidebar)
                    .addAction(apps)
                    .addAction(back)
                    .build();

            return new NavigationTemplate.Builder()
                    .setActionStrip(strip)
                    .setMapActionStrip(new ActionStrip.Builder().addAction(Action.PAN).build())
                    .build();
        }
    }
}
