package com.kira.kdownloader.settings.platform;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;

import androidx.core.app.NotificationManagerCompat;

/** Reads the system switches that decide whether downloads survive in the background. */
public final class SystemStatus {
    private final Context context;

    public SystemStatus(Context context) {
        this.context = context.getApplicationContext();
    }

    public static final class Snapshot {
        private final boolean ignoringBatteryOptimizations;
        private final boolean backgroundRestricted;

        public Snapshot(boolean ignoringBatteryOptimizations, boolean backgroundRestricted) {
            this.ignoringBatteryOptimizations = ignoringBatteryOptimizations;
            this.backgroundRestricted = backgroundRestricted;
        }

        public boolean getIgnoringBatteryOptimizations() { return ignoringBatteryOptimizations; }
        public boolean getBackgroundRestricted() { return backgroundRestricted; }
    }

    public Snapshot snapshot() {
        return new Snapshot(ignoringBatteryOptimizations(), backgroundRestricted());
    }

    public boolean notificationsEnabled() {
        return NotificationManagerCompat.from(context).areNotificationsEnabled();
    }

    public boolean ignoringBatteryOptimizations() {
        PowerManager manager = context.getSystemService(PowerManager.class);
        return manager == null || manager.isIgnoringBatteryOptimizations(context.getPackageName());
    }

    public boolean backgroundRestricted() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false;
        ActivityManager manager = context.getSystemService(ActivityManager.class);
        return manager != null && manager.isBackgroundRestricted();
    }

    public Intent batteryOptimizationSettingsIntent() {
        return new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
    }

    public Intent appDetailsSettingsIntent() {
        return new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                .setData(Uri.fromParts("package", context.getPackageName(), null));
    }
}
