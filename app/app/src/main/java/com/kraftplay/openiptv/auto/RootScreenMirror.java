package com.kraftplay.openiptv.auto;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.media.MediaCodec;
import android.media.MediaFormat;
import android.view.Surface;

import com.kraftplay.openiptv.util.AppLogger;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.Arrays;

/**
 * Трансляция экрана устройства через Root (su):
 * 1) Основной режим: `screenrecord --output-format=h264 -` -> аппаратный декодер MediaCodec -> Surface.
 * 2) Резервный режим (если прошивка не поддерживает h264 stdout): цикл `screencap -p` -> Canvas -> Surface.
 */
public class RootScreenMirror {

    public interface Callback {
        void onStarted();
        void onError(String message);
    }

    private volatile boolean running = false;
    private Thread workerThread;
    private Process activeProcess;
    private MediaCodec codec;
    private Surface currentSurface;
    private int videoWidth;
    private int videoHeight;

    public synchronized void start(Surface surface, int width, int height, Callback callback) {
        stop();
        if (surface == null || !surface.isValid()) return;
        this.currentSurface = surface;
        this.videoWidth = Math.max(320, width & ~1);
        this.videoHeight = Math.max(240, height & ~1);
        this.running = true;

        workerThread = new Thread(() -> runLoop(callback), "OpenIPTV-RootMirror");
        workerThread.start();
    }

    public synchronized void updateSurface(Surface surface, int width, int height) {
        this.currentSurface = surface;
        if (width > 0 && height > 0) {
            this.videoWidth = Math.max(320, width & ~1);
            this.videoHeight = Math.max(240, height & ~1);
        }
    }

    public synchronized void stop() {
        running = false;
        if (activeProcess != null) {
            try {
                activeProcess.destroyForcibly();
            } catch (Throwable ignored) {}
            activeProcess = null;
        }
        if (workerThread != null) {
            workerThread.interrupt();
            workerThread = null;
        }
        releaseCodec();
        currentSurface = null;
    }

    public boolean isRunning() {
        return running;
    }

    private void runLoop(Callback callback) {
        try {
            // Сначала проверяем наличие root
            Process idProc = new ProcessBuilder("su", "-c", "id").start();
            int exit = idProc.waitFor();
            if (exit != 0) {
                if (callback != null) callback.onError("Нет Root-прав");
                running = false;
                return;
            }
            if (callback != null) callback.onStarted();

            boolean useScreencapFallback = false;
            while (running) {
                if (!useScreencapFallback) {
                    boolean producedFrames = streamH264();
                    if (running && !producedFrames) {
                        // Если screenrecord не отдал кадры, переключаемся на screencap -p
                        useScreencapFallback = true;
                    }
                } else {
                    streamScreencapLoop();
                }
            }
        } catch (Throwable t) {
            AppLogger.e("RootScreenMirror", "Root mirror error", t);
            if (running && callback != null) {
                callback.onError(t.getMessage() != null ? t.getMessage() : "Ошибка Root-трансляции");
            }
        } finally {
            releaseCodec();
        }
    }

    private boolean streamH264() {
        boolean gotAnyFrame = false;
        try {
            String cmd = "screenrecord --output-format=h264 --bit-rate 4000000 --size "
                    + videoWidth + "x" + videoHeight + " -";
            activeProcess = new ProcessBuilder("su", "-c", cmd).start();
            BufferedInputStream in = new BufferedInputStream(activeProcess.getInputStream(), 64 * 1024);

            byte[] readBuf = new byte[32 * 1024];
            ByteArrayOutputStream nalBuffer = new ByteArrayOutputStream(64 * 1024);
            byte[] sps = null;
            byte[] pps = null;
            boolean codecConfigured = false;
            long ptsUs = 0;

            int bytesRead;
            while (running && (bytesRead = in.read(readBuf)) != -1) {
                nalBuffer.write(readBuf, 0, bytesRead);
                byte[] data = nalBuffer.toByteArray();
                int pos = 0;

                while (true) {
                    int start1 = findStartCode(data, pos);
                    if (start1 < 0) break;
                    int start2 = findStartCode(data, start1 + 4);
                    if (start2 < 0) break;

                    byte[] nal = Arrays.copyOfRange(data, start1, start2);
                    pos = start2;

                    int scLen = (nal.length > 3 && nal[2] == 1) ? 3 : 4;
                    if (nal.length <= scLen) continue;
                    int nalType = nal[scLen] & 0x1F;

                    if (nalType == 7) {
                        sps = nal;
                    } else if (nalType == 8) {
                        pps = nal;
                    }

                    if (!codecConfigured && sps != null && pps != null && currentSurface != null && currentSurface.isValid()) {
                        codecConfigured = configureCodec(sps, pps, currentSurface);
                    }

                    if (codecConfigured && codec != null) {
                        feedNalToCodec(nal, ptsUs);
                        ptsUs += 33_333L;
                        gotAnyFrame = true;
                    }
                }

                if (pos > 0) {
                    byte[] remaining = Arrays.copyOfRange(data, pos, data.length);
                    nalBuffer.reset();
                    nalBuffer.write(remaining);
                }
            }
        } catch (Throwable t) {
            AppLogger.e("RootScreenMirror", "H264 stream failed", t);
        } finally {
            if (activeProcess != null) {
                try { activeProcess.destroyForcibly(); } catch (Throwable ignored) {}
                activeProcess = null;
            }
            releaseCodec();
        }
        return gotAnyFrame;
    }

    private int findStartCode(byte[] data, int from) {
        for (int i = from; i <= data.length - 4; i++) {
            if (data[i] == 0 && data[i + 1] == 0) {
                if (data[i + 2] == 0 && data[i + 3] == 1) return i;
                if (data[i + 2] == 1) return i;
            }
        }
        return -1;
    }

    private boolean configureCodec(byte[] sps, byte[] pps, Surface surface) {
        try {
            releaseCodec();
            MediaFormat format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, videoWidth, videoHeight);
            format.setByteBuffer("csd-0", ByteBuffer.wrap(sps));
            format.setByteBuffer("csd-1", ByteBuffer.wrap(pps));
            codec = MediaCodec.createDecoderByType(MediaFormat.MIMETYPE_VIDEO_AVC);
            codec.configure(format, surface, null, 0);
            codec.start();
            return true;
        } catch (Throwable t) {
            AppLogger.e("RootScreenMirror", "MediaCodec configure failed", t);
            releaseCodec();
            return false;
        }
    }

    private void feedNalToCodec(byte[] nal, long ptsUs) {
        if (codec == null || currentSurface == null || !currentSurface.isValid()) return;
        try {
            int inIdx = codec.dequeueInputBuffer(10_000L);
            if (inIdx >= 0) {
                ByteBuffer inBuf = codec.getInputBuffer(inIdx);
                if (inBuf != null) {
                    inBuf.clear();
                    inBuf.put(nal);
                    codec.queueInputBuffer(inIdx, 0, nal.length, ptsUs, 0);
                }
            }
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            int outIdx = codec.dequeueOutputBuffer(info, 0);
            while (outIdx >= 0) {
                codec.releaseOutputBuffer(outIdx, true);
                outIdx = codec.dequeueOutputBuffer(info, 0);
            }
        } catch (Throwable ignored) {}
    }

    private void releaseCodec() {
        if (codec != null) {
            try { codec.stop(); } catch (Throwable ignored) {}
            try { codec.release(); } catch (Throwable ignored) {}
            codec = null;
        }
    }

    private void streamScreencapLoop() {
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = 2;
        opts.inPreferredConfig = Bitmap.Config.RGB_565;

        while (running) {
            Process proc = null;
            try {
                Surface surface = currentSurface;
                if (surface == null || !surface.isValid()) {
                    Thread.sleep(100);
                    continue;
                }
                proc = new ProcessBuilder("su", "-c", "screencap -p").start();
                activeProcess = proc;
                InputStream in = proc.getInputStream();
                Bitmap bmp = BitmapFactory.decodeStream(in, null, opts);
                proc.waitFor();
                if (bmp != null && running && surface.isValid()) {
                    Canvas canvas = surface.lockCanvas(null);
                    if (canvas != null) {
                        try {
                            canvas.drawColor(Color.BLACK);
                            Rect src = new Rect(0, 0, bmp.getWidth(), bmp.getHeight());
                            Rect dst = new Rect(0, 0, canvas.getWidth(), canvas.getHeight());
                            canvas.drawBitmap(bmp, src, dst, null);
                        } finally {
                            surface.unlockCanvasAndPost(canvas);
                        }
                    }
                    bmp.recycle();
                } else {
                    Thread.sleep(50);
                }
            } catch (InterruptedException ie) {
                break;
            } catch (Throwable ignored) {
                try { Thread.sleep(100); } catch (InterruptedException ie) { break; }
            } finally {
                if (proc != null) {
                    try { proc.destroyForcibly(); } catch (Throwable ignored) {}
                }
                activeProcess = null;
            }
        }
    }
}
