package com.kira.kdownloader.service;

import android.content.Context;

import androidx.annotation.WorkerThread;

import com.kira.kdownloader.data.AppDatabase;

import java.io.File;

/** Cleans up after downloads that ended because the app was killed. */
public final class InterruptedDownloads {
    private static final String TEMP_PREFIX = "download-";

    private InterruptedDownloads() {}

    static File tempDirectory(Context context, long downloadId) {
        return new File(context.getCacheDir(), TEMP_PREFIX + downloadId);
    }

    /** True for a folder that a download may be writing to right now. */
    public static boolean isTempDirectory(File file) {
        return file.getName().startsWith(TEMP_PREFIX);
    }

    /**
     * @param processStartedAt anything still marked as running from before this moment belongs to a
     *                         process that no longer exists
     */
    @WorkerThread
    public static void recover(Context context, long processStartedAt) {
        AppDatabase.get(context).downloadDao().failRunningBefore(processStartedAt);
        File[] files = context.getCacheDir().listFiles();
        if (files == null) return;
        for (File file : files) {
            if (isTempDirectory(file) && file.lastModified() < processStartedAt) deleteTree(file);
        }
    }

    static boolean deleteTree(File file) {
        File[] children = file.listFiles();
        if (children != null) {
            for (File child : children) if (!deleteTree(child)) return false;
        }
        return !file.exists() || file.delete();
    }
}
