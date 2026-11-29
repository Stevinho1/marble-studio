package com.marblestudio.android;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.MediaRecorder;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.provider.MediaStore;
import android.util.DisplayMetrics;
import android.view.WindowManager;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public final class MarbleRecorderService extends Service {
    public static final String ACTION_START = "com.marblestudio.android.RECORD_START";
    public static final String ACTION_STOP = "com.marblestudio.android.RECORD_STOP";
    public static final String EXTRA_RESULT_CODE = "projection_result_code";
    public static final String EXTRA_RESULT_DATA = "projection_result_data";
    private static final String CHANNEL_ID = "marble_recording";
    private static final int NOTIFICATION_ID = 7432;
    private static volatile boolean recording = false;
    private static volatile String status = "Pronto";

    private MediaProjection projection;
    private MediaRecorder recorder;
    private VirtualDisplay virtualDisplay;
    private Uri outputUri;
    private ParcelFileDescriptor outputDescriptor;
    private boolean recorderStarted = false;

    public static boolean isRecording() { return recording; }
    public static String getStatus() { return status; }
    public static void setStatus(String value) { status = value; }

    @Override
    public void onCreate() {
        super.onCreate();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                    "Gravação do Marble Studio", NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("Notificação mostrada enquanto a partida está sendo gravada");
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) manager.createNotificationChannel(channel);
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) {
            stopSelf(startId);
            return START_NOT_STICKY;
        }
        if (ACTION_STOP.equals(intent.getAction())) {
            stopCapture();
            stopForeground(true);
            stopSelf(startId);
            return START_NOT_STICKY;
        }
        if (ACTION_START.equals(intent.getAction())) {
            startForegroundCompat();
            Intent resultData = getProjectionIntent(intent);
            int resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0);
            startCapture(resultCode, resultData);
        }
        return START_NOT_STICKY;
    }

    @SuppressWarnings("deprecation")
    private Intent getProjectionIntent(Intent source) {
        if (Build.VERSION.SDK_INT >= 33) {
            return source.getParcelableExtra(EXTRA_RESULT_DATA, Intent.class);
        }
        return source.getParcelableExtra(EXTRA_RESULT_DATA);
    }

    private void startForegroundCompat() {
        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, CHANNEL_ID) : new Notification.Builder(this);
        Notification notification = builder.setContentTitle("Marble Studio")
                .setContentText("Gravando a partida em MP4")
                .setSmallIcon(android.R.drawable.presence_video_online)
                .setOngoing(true).build();
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
    }

    private void startCapture(int resultCode, Intent resultData) {
        if (recording) {
            status = "A gravação já está em andamento";
            return;
        }
        if (resultData == null) {
            status = "Erro: autorização de captura ausente";
            stopForeground(true);
            stopSelf();
            return;
        }
        try {
            MediaProjectionManager manager = (MediaProjectionManager)
                    getSystemService(Context.MEDIA_PROJECTION_SERVICE);
            projection = manager.getMediaProjection(resultCode, resultData);
            if (projection == null) throw new IllegalStateException("MediaProjection indisponível");
            projection.registerCallback(new MediaProjection.Callback() {
                @Override public void onStop() {
                    if (recording) stopCapture();
                    stopForeground(true);
                    stopSelf();
                }
            }, new Handler(Looper.getMainLooper()));

            DisplayMetrics metrics = new DisplayMetrics();
            WindowManager windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
            if (windowManager == null) throw new IllegalStateException("Gerenciador de tela indisponível");
            windowManager.getDefaultDisplay().getRealMetrics(metrics);
            int sourceWidth = Math.max(2, metrics.widthPixels);
            int sourceHeight = Math.max(2, metrics.heightPixels);
            int density = metrics.densityDpi;
            float scale = Math.min(1.0f, 1280.0f / Math.max(sourceWidth, sourceHeight));
            int width = Math.max(16, (((int) (sourceWidth * scale + 8.0f)) / 16) * 16);
            int height = Math.max(2, ((int) (sourceHeight * scale + 1.0f)) & ~1);

            outputUri = createOutputUri();
            if (outputUri == null) throw new IllegalStateException("Não foi possível criar o MP4");
            outputDescriptor = getContentResolver().openFileDescriptor(outputUri, "w");
            if (outputDescriptor == null) throw new IllegalStateException("Não foi possível abrir o MP4");

            recorder = new MediaRecorder();
            recorder.setVideoSource(MediaRecorder.VideoSource.SURFACE);
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            recorder.setVideoEncoder(MediaRecorder.VideoEncoder.H264);
            recorder.setVideoSize(width, height);
            recorder.setVideoFrameRate(30);
            recorder.setVideoEncodingBitRate(4_000_000);
            recorder.setOutputFile(outputDescriptor.getFileDescriptor());
            recorder.prepare();

            virtualDisplay = projection.createVirtualDisplay("MarbleStudioRecording",
                    width, height, density, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                    recorder.getSurface(), null, null);
            if (virtualDisplay == null) throw new IllegalStateException("Não foi possível capturar a tela");
            recorder.start();
            recorderStarted = true;
            recording = true;
            status = "Gravando MP4 • 30 FPS • sem áudio";
        } catch (Exception error) {
            status = "Falha ao gravar: " + safeMessage(error);
            cleanupFailedCapture();
        }
    }

    private Uri createOutputUri() {
        String name = "MarbleStudio_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
                .format(new Date()) + ".mp4";
        ContentValues values = new ContentValues();
        values.put(MediaStore.Video.Media.DISPLAY_NAME, name);
        values.put(MediaStore.Video.Media.MIME_TYPE, "video/mp4");
        if (Build.VERSION.SDK_INT >= 29) {
            values.put(MediaStore.Video.Media.RELATIVE_PATH,
                    Environment.DIRECTORY_MOVIES + "/Marble Studio");
            values.put(MediaStore.Video.Media.IS_PENDING, 1);
        }
        return getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values);
    }

    private void stopCapture() {
        if (!recording && recorder == null && projection == null) return;
        try {
            if (recorder != null && recorderStarted) recorder.stop();
        } catch (RuntimeException error) {
            status = "Gravação muito curta; o MP4 não foi finalizado";
            deleteOutput();
        } finally {
            recorderStarted = false;
            recording = false;
            if (virtualDisplay != null) {
                virtualDisplay.release();
                virtualDisplay = null;
            }
            if (recorder != null) {
                try { recorder.reset(); } catch (Exception ignored) { }
                recorder.release();
                recorder = null;
            }
            if (outputDescriptor != null) {
                try { outputDescriptor.close(); } catch (Exception ignored) { }
                outputDescriptor = null;
            }
            if (projection != null) {
                MediaProjection oldProjection = projection;
                projection = null;
                try { oldProjection.stop(); } catch (Exception ignored) { }
            }
            if (outputUri != null && !status.startsWith("Gravação muito curta")) {
                try {
                    if (Build.VERSION.SDK_INT >= 29) {
                        ContentValues values = new ContentValues();
                        values.put(MediaStore.Video.Media.IS_PENDING, 0);
                        getContentResolver().update(outputUri, values, null, null);
                    }
                    status = "MP4 salvo em Filmes/Marble Studio";
                } catch (Exception error) {
                    status = "MP4 gravado, mas não foi possível publicar na Galeria";
                }
            }
            outputUri = null;
        }
    }

    private void cleanupFailedCapture() {
        recording = false;
        if (virtualDisplay != null) { virtualDisplay.release(); virtualDisplay = null; }
        if (recorder != null) {
            try { recorder.reset(); } catch (Exception ignored) { }
            recorder.release();
            recorder = null;
        }
        if (outputDescriptor != null) {
            try { outputDescriptor.close(); } catch (Exception ignored) { }
            outputDescriptor = null;
        }
        recorderStarted = false;
        if (projection != null) {
            MediaProjection oldProjection = projection;
            projection = null;
            try { oldProjection.stop(); } catch (Exception ignored) { }
        }
        deleteOutput();
        stopForeground(true);
        stopSelf();
    }

    private void deleteOutput() {
        if (outputUri != null) {
            try { getContentResolver().delete(outputUri, null, null); } catch (Exception ignored) { }
            outputUri = null;
        }
    }

    private String safeMessage(Exception error) {
        return error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage();
    }

    @Override
    public void onDestroy() {
        if (recording || recorder != null || projection != null) stopCapture();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}
