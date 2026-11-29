package com.marblestudio.android;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import androidx.core.content.FileProvider;
import org.godotengine.godot.Godot;
import org.godotengine.godot.plugin.GodotPlugin;
import org.godotengine.godot.plugin.UsedByGodot;
import java.io.File;

public final class MarbleStudioAndroid extends GodotPlugin {
    private static final int REQUEST_SCREEN_CAPTURE = 7431;
    private static String pluginStatus = "Pronto";

    public MarbleStudioAndroid(Godot godot) { super(godot); }

    @Override
    public String getPluginName() { return "MarbleStudioAndroid"; }

    @UsedByGodot
    public String startRecording() {
        Activity activity = getActivity();
        if (activity == null) return "Erro: atividade Android indisponível";
        try {
            MediaProjectionManager manager = (MediaProjectionManager)
                    activity.getSystemService(Activity.MEDIA_PROJECTION_SERVICE);
            if (manager == null) return "Erro: captura de tela não disponível";
            pluginStatus = "Aguardando confirmação da captura de tela";
            MarbleRecorderService.setStatus(pluginStatus);
            activity.startActivityForResult(manager.createScreenCaptureIntent(), REQUEST_SCREEN_CAPTURE);
            return pluginStatus;
        } catch (Exception error) {
            pluginStatus = "Erro ao solicitar captura: " + error.getMessage();
            MarbleRecorderService.setStatus(pluginStatus);
            return pluginStatus;
        }
    }

    @Override
    public void onMainActivityResult(int requestCode, int resultCode, Intent data) {
        super.onMainActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_SCREEN_CAPTURE) return;
        Activity activity = getActivity();
        if (activity == null) {
            pluginStatus = "Erro: atividade Android indisponível";
            MarbleRecorderService.setStatus(pluginStatus);
            return;
        }
        if (resultCode != Activity.RESULT_OK || data == null) {
            pluginStatus = "Captura de tela cancelada";
            MarbleRecorderService.setStatus(pluginStatus);
            return;
        }
        Intent service = new Intent(activity, MarbleRecorderService.class);
        service.setAction(MarbleRecorderService.ACTION_START);
        service.putExtra(MarbleRecorderService.EXTRA_RESULT_CODE, resultCode);
        service.putExtra(MarbleRecorderService.EXTRA_RESULT_DATA, data);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) activity.startForegroundService(service);
            else activity.startService(service);
            pluginStatus = "Iniciando gravação";
            MarbleRecorderService.setStatus(pluginStatus);
        } catch (Exception error) {
            pluginStatus = "Erro ao iniciar gravador: " + error.getMessage();
            MarbleRecorderService.setStatus(pluginStatus);
        }
    }

    @UsedByGodot
    public String stopRecording() {
        Activity activity = getActivity();
        if (activity == null) return "Erro: atividade Android indisponível";
        Intent intent = new Intent(activity, MarbleRecorderService.class);
        intent.setAction(MarbleRecorderService.ACTION_STOP);
        try {
            activity.startService(intent);
            return "Finalizando gravação";
        } catch (Exception error) {
            return "Erro ao finalizar gravação: " + error.getMessage();
        }
    }

    @UsedByGodot
    public boolean isRecording() { return MarbleRecorderService.isRecording(); }

    @UsedByGodot
    public String getRecordingStatus() {
        String nativeStatus = MarbleRecorderService.getStatus();
        return nativeStatus == null || nativeStatus.isEmpty() || "Pronto".equals(nativeStatus)
                ? pluginStatus : nativeStatus;
    }

    @UsedByGodot
    public String getUpdateDirectory() {
        Activity activity = getActivity();
        return activity == null ? "" : activity.getFilesDir().getAbsolutePath();
    }

    @UsedByGodot
    public String installApk(String absolutePath) {
        Activity activity = getActivity();
        if (activity == null) return "Erro: atividade Android indisponível";
        File apk = new File(absolutePath);
        if (!apk.isFile() || apk.length() < 100000L) return "Erro: APK ausente ou incompleto";

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                && !activity.getPackageManager().canRequestPackageInstalls()) {
            try {
                Intent settings = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + activity.getPackageName()));
                activity.startActivity(settings);
                return "Permita a instalação de atualizações e toque novamente em instalar";
            } catch (ActivityNotFoundException error) {
                return "Erro: não foi possível abrir a permissão de instalação";
            }
        }

        try {
            Uri uri = FileProvider.getUriForFile(activity,
                    activity.getPackageName() + ".marbleprovider", apk);
            Intent install = new Intent(Intent.ACTION_VIEW);
            install.setDataAndType(uri, "application/vnd.android.package-archive");
            install.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            activity.startActivity(install);
            return "Confirme a atualização na tela de instalação do Android";
        } catch (Exception error) {
            return "Erro ao abrir APK: " + error.getMessage();
        }
    }
}
