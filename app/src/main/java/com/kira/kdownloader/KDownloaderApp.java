package com.kira.kdownloader;

import android.app.Application;
import android.app.LocaleManager;
import android.os.Build;
import android.os.LocaleList;
import android.util.Log;

import com.kira.kdownloader.service.InterruptedDownloads;
import com.kira.kdownloader.util.AppExecutors;

public final class KDownloaderApp extends Application {
    /** Written by the deprecated androidx.security library and unreadable without it. */
    private static final String OLD_SECRETS_FILE = "secure_settings";

    @Override public void onCreate() {
        super.onCreate();
        clearOldLanguageChoice();
        long startedAt = System.currentTimeMillis();
        AppExecutors.io().execute(() -> {
            deleteSharedPreferences(OLD_SECRETS_FILE);
            try {
                InterruptedDownloads.recover(this, startedAt);
            } catch (RuntimeException error) {
                Log.w("KDownloaderApp", "Could not clean up interrupted downloads", error);
            }
        });
    }

    /** Older versions offered languages that were never translated. Android still remembers the choice. */
    private void clearOldLanguageChoice() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return;
        LocaleManager locales = getSystemService(LocaleManager.class);
        if (!locales.getApplicationLocales().isEmpty()) {
            locales.setApplicationLocales(LocaleList.getEmptyLocaleList());
        }
    }
}
