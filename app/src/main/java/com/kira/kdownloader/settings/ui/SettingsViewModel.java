package com.kira.kdownloader.settings.ui;

import android.app.Application;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.kira.kdownloader.BuildConfig;
import com.kira.kdownloader.data.AppDatabase;
import com.kira.kdownloader.engine.DownloaderRepository;
import com.kira.kdownloader.service.InterruptedDownloads;
import com.kira.kdownloader.settings.AppSettings;
import com.kira.kdownloader.settings.AppearanceSettings;
import com.kira.kdownloader.settings.BehaviorSettings;
import com.kira.kdownloader.settings.DownloadSettings;
import com.kira.kdownloader.settings.NetworkSettings;
import com.kira.kdownloader.settings.ProxyType;
import com.kira.kdownloader.settings.SettingsRepository;
import com.kira.kdownloader.settings.platform.SystemStatus;
import com.kira.kdownloader.util.AppExecutors;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public final class SettingsViewModel extends AndroidViewModel {
    private final SettingsRepository repository;
    private final SystemStatus system;
    private final LiveData<AppSettings> settingsLive;
    private final MutableLiveData<SystemStatus.Snapshot> systemStatus;

    public SettingsViewModel(@NonNull Application application) {
        super(application);
        repository = SettingsRepository.create(application);
        system = new SystemStatus(application);
        settingsLive = repository.observe();
        systemStatus = new MutableLiveData<>(system.snapshot());
    }

    public LiveData<AppSettings> getSettingsLive() { return settingsLive; }
    public AppSettings getSettingsValue() { return repository.read(); }
    public LiveData<SystemStatus.Snapshot> getSystemStatus() { return systemStatus; }
    public SystemStatus getSystem() { return system; }
    public void refreshStatus() { systemStatus.setValue(system.snapshot()); }

    public void setDownload(DownloadSettings value) { repository.update(s -> s.withDownload(value)); }
    public void setBehavior(BehaviorSettings value) { repository.update(s -> s.withBehavior(value)); }
    public void setNetwork(NetworkSettings value) { repository.update(s -> s.withNetwork(value)); }
    public void setAppearance(AppearanceSettings value) { repository.update(s -> s.withAppearance(value)); }
    public void setProxyPassword(String value) { repository.setProxyPassword(value); }

    public void resetAll() { repository.resetAll(); }
    public String exportJson() { return repository.exportToJson(); }
    public SettingsRepository.ImportResult importJson(String json) { return repository.importFromJson(json); }

    public long recoverableTempBytes() {
        long total = 0;
        for (File file : temporaryFiles()) total += size(file);
        return total;
    }

    public void clearTempFiles() {
        for (File file : temporaryFiles()) deleteTree(file);
    }

    public void clearHistory() {
        AppExecutors.io().execute(() -> AppDatabase.get(getApplication()).downloadDao().clearAll());
    }

    public String engineVersion() { return DownloaderRepository.engineVersion(getApplication()); }

    public String buildDiagnostics() {
        NetworkSettings network = repository.read().getNetwork();
        return "KDownloader diagnostics\n"
                + "app.version=" + BuildConfig.VERSION_NAME + '\n'
                + "app.build=" + BuildConfig.VERSION_CODE + '\n'
                + "ytdlp.version=" + engineVersion() + '\n'
                + "ytdlp.bundled=" + BuildConfig.BUNDLED_YTDLP_VERSION + '\n'
                + "android.sdk=" + Build.VERSION.SDK_INT + '\n'
                + "device.model=" + Build.MODEL + '\n'
                + "device.manufacturer=" + Build.MANUFACTURER + '\n'
                + "network.allowed=" + network.getAllowedNetworks().getKey() + '\n'
                + "proxy.enabled=" + (network.getProxyType() != ProxyType.DISABLED) + '\n'
                + "notifications.enabled=" + system.notificationsEnabled() + '\n'
                + "battery.exempt=" + system.ignoringBatteryOptimizations() + '\n'
                + "background.restricted=" + system.backgroundRestricted() + '\n';
    }

    /** Everything in the cache folders except what a download may be writing right now. */
    private List<File> temporaryFiles() {
        List<File> result = new ArrayList<>();
        for (File directory : new File[]{getApplication().getCacheDir(), getApplication().getExternalCacheDir()}) {
            File[] files = directory == null ? null : directory.listFiles();
            if (files == null) continue;
            for (File file : files) if (!InterruptedDownloads.isTempDirectory(file)) result.add(file);
        }
        return result;
    }

    private static long size(File file) {
        if (file.isFile()) return file.length();
        long total = 0;
        File[] children = file.listFiles();
        if (children != null) for (File child : children) total += size(child);
        return total;
    }

    private static void deleteTree(File file) {
        File[] children = file.listFiles();
        if (children != null) for (File child : children) deleteTree(child);
        file.delete();
    }
}
