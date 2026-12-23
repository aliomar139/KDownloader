package com.kira.kdownloader.service;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.WorkerThread;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import com.kira.kdownloader.MainActivity;
import com.kira.kdownloader.R;
import com.kira.kdownloader.data.AppDatabase;
import com.kira.kdownloader.data.DownloadDao;
import com.kira.kdownloader.data.DownloadEntity;
import com.kira.kdownloader.data.DownloadStatus;
import com.kira.kdownloader.engine.DownloadChoice;
import com.kira.kdownloader.engine.DownloadOutputSelector;
import com.kira.kdownloader.engine.DownloaderRepository;
import com.kira.kdownloader.engine.EngineException;
import com.kira.kdownloader.engine.FormatSelector;
import com.kira.kdownloader.media.MediaStoreWriter;
import com.kira.kdownloader.settings.AudioFormat;
import com.kira.kdownloader.settings.NetworkType;
import com.kira.kdownloader.settings.SettingsOptions;
import com.kira.kdownloader.settings.SettingsRepository;
import com.kira.kdownloader.settings.platform.WifiPolicy;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.LongConsumer;

public final class DownloadService extends Service {
    private static final String TAG = "DownloadService";
    private static final String CHANNEL_ID = "downloads";
    private static final int NOTIFICATION_ID = 42;
    private static final String ACTION_CANCEL = "com.kira.kdownloader.action.CANCEL";
    private static final String EXTRA_URL = "url";
    private static final String EXTRA_TITLE = "title";
    private static final String EXTRA_THUMBNAIL = "thumbnail";
    private static final String EXTRA_KIND = "kind";
    private static final String EXTRA_LABEL = "label";
    private static final String EXTRA_AUDIO_FORMAT = "audioFormat";
    private static final String EXTRA_SELECTOR = "selector";
    private static final String EXTRA_DIRECT_URL = "directUrl";
    private static final String EXTRA_HEADER_KEYS = "headerKeys";
    private static final String EXTRA_HEADER_VALUES = "headerValues";
    private static final String EXTRA_PROCESS_ID = "processId";

    private static final long NOTIFICATION_INTERVAL_MS = 500L;

    /** One download, from the request until it is saved, canceled or failed. */
    private static final class Job {
        private final String processId;
        private final String url;
        private final String title;
        private final DownloadChoice choice;
        private final Future<Long> rowId;
        private volatile boolean canceled;
        /** Why the app itself stopped this download, or null. */
        @Nullable private volatile String stopReason;
        private volatile int percent = -1;

        private Job(String processId, String url, String title, DownloadChoice choice, Future<Long> rowId) {
            this.processId = processId;
            this.url = url;
            this.title = title;
            this.choice = choice;
            this.rowId = rowId;
        }

        private String eventKey() { return DownloadEvents.keyOf(url, choice.getLabel()); }
        private boolean isStopped() { return canceled || stopReason != null; }
    }

    private final ExecutorService downloads = Executors.newCachedThreadPool();
    /** One thread, so a row is always inserted before it is updated or deleted. */
    private final ExecutorService database = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final DownloadQueue<Job> queue = new DownloadQueue<>();
    private DownloaderRepository repository;
    private SettingsRepository settings;
    private DownloadDao dao;
    private int lastStartId;
    private long lastNotificationAt;
    private boolean destroyed;

    private final ConnectivityManager.NetworkCallback networkCallback =
            new ConnectivityManager.NetworkCallback() {
                @Override public void onCapabilitiesChanged(@NonNull Network network,
                                                            @NonNull NetworkCapabilities capabilities) {
                    main.post(() -> {
                        NetworkType allowed = settings.read().getNetwork().getAllowedNetworks();
                        if (!WifiPolicy.allows(allowed, capabilities)) stopAll(WifiPolicy.BLOCKED_MESSAGE);
                    });
                }
            };

    @Override public void onCreate() {
        super.onCreate();
        repository = new DownloaderRepository(getApplicationContext());
        settings = SettingsRepository.create(getApplicationContext());
        dao = AppDatabase.get(getApplicationContext()).downloadDao();
        getSystemService(ConnectivityManager.class).registerDefaultNetworkCallback(networkCallback);
    }

    @Nullable @Override public IBinder onBind(Intent intent) {
        return null;
    }

    @Override public int onStartCommand(@Nullable Intent intent, int flags, int startId) {
        lastStartId = startId;
        if (intent != null && ACTION_CANCEL.equals(intent.getAction())) {
            String processId = intent.getStringExtra(EXTRA_PROCESS_ID);
            if (processId != null) cancel(processId);
        } else if (intent != null) {
            // Android requires this promptly after startForegroundService, whatever the intent holds.
            createNotificationChannel();
            startForeground(NOTIFICATION_ID, buildNotification());
            enqueue(intent, startId);
        }
        stopWhenIdle();
        return START_NOT_STICKY;
    }

    private void enqueue(Intent intent, int startId) {
        String url = intent.getStringExtra(EXTRA_URL);
        String selector = intent.getStringExtra(EXTRA_SELECTOR);
        FormatSelector.Kind kind = kindOf(intent.getStringExtra(EXTRA_KIND));
        if (url == null || selector == null || kind == null) return;

        String title = textOr(intent.getStringExtra(EXTRA_TITLE), url);
        String thumbnailUrl = intent.getStringExtra(EXTRA_THUMBNAIL);
        DownloadChoice choice = new DownloadChoice(textOr(intent.getStringExtra(EXTRA_LABEL), ""),
                kind, selector, intent.getStringExtra(EXTRA_DIRECT_URL), headersFrom(intent), null)
                .withAudioFormat(SettingsOptions.optionFromKey(AudioFormat.values(),
                        textOr(intent.getStringExtra(EXTRA_AUDIO_FORMAT), ""), AudioFormat.MP3));
        String processId = textOr(intent.getStringExtra(EXTRA_PROCESS_ID),
                "download-" + System.currentTimeMillis() + '-' + startId);

        Future<Long> rowId = database.submit(() -> dao.insert(new DownloadEntity(
                0L, title, url, kind.name(), choice.getLabel(), null,
                thumbnailUrl, System.currentTimeMillis(), DownloadStatus.RUNNING)));
        Job job = new Job(processId, url, title, choice, rowId);
        queue.add(processId, job);
        publish(job, DownloadEvents.Phase.QUEUED, -1L);
        startWaiting();
    }

    private void startWaiting() {
        if (destroyed) return;
        int limit = settings.read().getBehavior().getMaxSimultaneousDownloads();
        for (Job job : queue.startNext(limit)) {
            publish(job, DownloadEvents.Phase.PREPARING, -1L);
            downloads.execute(() -> {
                run(job);
                main.post(() -> {
                    queue.finish(job.processId);
                    startWaiting();
                    stopWhenIdle();
                });
            });
        }
        showNotification(true);
    }

    private void cancel(String processId) {
        Job waiting = queue.removeWaiting(processId);
        if (waiting != null) {
            forget(waiting);
            showNotification(true);
            return;
        }
        Job running = queue.getRunning(processId);
        if (running == null) return;
        running.canceled = true;
        repository.cancel(processId);
    }

    /** Ends every download with a reason the user will see. */
    private void stopAll(String reason) {
        for (Job job : queue.waiting()) {
            queue.removeWaiting(job.processId);
            fail(job, reason);
        }
        for (Job job : queue.running()) {
            job.stopReason = reason;
            repository.cancel(job.processId);
        }
        stopWhenIdle();
    }

    /** The foreground state covers all downloads, so only the last one may end it. */
    private void stopWhenIdle() {
        if (!queue.isEmpty()) return;
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf(lastStartId);
    }

    /** Android 15 limits how long data sync services may run and crashes the app if they ignore it. */
    @Override public void onTimeout(int startId, int foregroundServiceType) {
        stopAll("Android stopped this download because downloads have run too long today. Open the app and try again.");
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    @Override public void onDestroy() {
        destroyed = true;
        getSystemService(ConnectivityManager.class).unregisterNetworkCallback(networkCallback);
        for (Job job : queue.running()) {
            if (job.stopReason == null) job.stopReason = "The download was interrupted";
            repository.cancel(job.processId);
        }
        // Not shutdownNow: the last status updates still have to reach the database.
        downloads.shutdown();
        repository.close();
        super.onDestroy();
    }

    @WorkerThread
    private void run(Job job) {
        File directory = null;
        try {
            long rowId = job.rowId.get();
            NetworkType allowed = settings.read().getNetwork().getAllowedNetworks();
            if (!WifiPolicy.allows(this, allowed)) throw new EngineException(WifiPolicy.BLOCKED_MESSAGE);

            directory = InterruptedDownloads.tempDirectory(this, rowId);
            if (!directory.mkdirs() && !directory.isDirectory()) {
                throw new IllegalStateException("Could not create temporary directory");
            }
            repository.init();
            File output = executeWithFallbacks(job, directory, (progress, etaSeconds, ignored) -> {
                if (job.isStopped()) {
                    // The stop arrived between two yt-dlp runs, when there was nothing to kill.
                    repository.cancel(job.processId);
                    return;
                }
                job.percent = (int) progress;
                publish(job, DownloadEvents.Phase.RUNNING, etaSeconds);
                main.post(() -> showNotification(false));
            });
            if (job.isStopped()) throw new EngineException("Download stopped");
            Uri uri = MediaStoreWriter.publish(getApplicationContext(), output);
            dao.updateStatusAndUri(rowId, DownloadStatus.COMPLETED, uri.toString());
            DownloadEvents.update(job.eventKey(), new DownloadEvents.State(
                    DownloadEvents.Phase.COMPLETED, 100, job.title, job.choice.getKind().name(),
                    uri.toString(), null, -1L, null));
        } catch (Throwable error) {
            if (job.canceled) {
                Log.i(TAG, "Download canceled by user");
                forget(job);
            } else {
                Log.e(TAG, "Download failed", error);
                fail(job, job.stopReason != null ? job.stopReason
                        : textOr(error.getMessage(), "Download failed"));
            }
        } finally {
            if (directory != null) InterruptedDownloads.deleteTree(directory);
        }
    }

    private void forget(Job job) {
        DownloadEvents.clear(job.eventKey());
        database.execute(() -> withRow(job, dao::deleteById));
    }

    private void fail(Job job, String message) {
        DownloadEvents.update(job.eventKey(), new DownloadEvents.State(
                DownloadEvents.Phase.FAILED, -1, job.title, job.choice.getKind().name(),
                null, message, -1L, null));
        database.execute(() -> withRow(job, id -> dao.updateStatusAndUri(id, DownloadStatus.FAILED, null)));
    }

    private static void withRow(Job job, LongConsumer action) {
        try {
            action.accept(job.rowId.get());
        } catch (Exception error) {
            Log.w(TAG, "Could not update the download history", error);
        }
    }

    private static void publish(Job job, DownloadEvents.Phase phase, long etaSeconds) {
        DownloadEvents.update(job.eventKey(), new DownloadEvents.State(phase, job.percent, job.title,
                job.choice.getKind().name(), null, null, etaSeconds, job.processId));
    }

    @Nullable private static FormatSelector.Kind kindOf(@Nullable String name) {
        for (FormatSelector.Kind kind : FormatSelector.Kind.values()) {
            if (kind.name().equals(name)) return kind;
        }
        return null;
    }

    private static Map<String, String> headersFrom(Intent intent) {
        ArrayList<String> keys = intent.getStringArrayListExtra(EXTRA_HEADER_KEYS);
        ArrayList<String> values = intent.getStringArrayListExtra(EXTRA_HEADER_VALUES);
        Map<String, String> headers = new LinkedHashMap<>();
        if (keys == null || values == null) return headers;
        for (int index = 0; index < Math.min(keys.size(), values.size()); index++) {
            headers.put(keys.get(index), values.get(index));
        }
        return headers;
    }

    private static String textOr(@Nullable String text, String fallback) {
        return text == null || text.trim().isEmpty() ? fallback : text;
    }

    private File executeWithFallbacks(Job job, File outputDirectory,
                                      DownloaderRepository.ProgressListener onProgress)
            throws EngineException {
        DownloadChoice choice = job.choice;
        List<DownloadChoice> attempts = buildDownloadAttempts(choice);
        Throwable lastError = null;

        for (int index = 0; index < attempts.size(); index++) {
            DownloadChoice attempt = attempts.get(index);
            if (job.isStopped()) throw new EngineException("Download stopped");
            if (index > 0) clearTemporaryDirectory(outputDirectory);
            try {
                String selector = attempt.getFormatSelector();
                DownloadProgress total = new DownloadProgress(selector != null && selector.contains("+"));
                repository.execute(repository.buildRequest(
                        job.url, attempt, outputDirectory, job.title), job.processId,
                        (progress, etaSeconds, line) ->
                                onProgress.onProgress(total.update(progress), etaSeconds, line));

                File[] files = outputDirectory.listFiles();
                List<File> outputs = files == null
                        ? Collections.emptyList() : java.util.Arrays.asList(files);
                File selected = DownloadOutputSelector.select(outputs, choice.getKind());
                if (selected != null) return selected;

                StringBuilder producedNames = new StringBuilder();
                for (File file : outputs) {
                    if (producedNames.length() > 0) producedNames.append(", ");
                    producedNames.append(file.getName());
                }
                String message = choice.getKind() == FormatSelector.Kind.VIDEO
                        ? "The site did not produce a complete video with audio"
                        : "The site did not produce a completed audio file";
                if (producedNames.length() > 0) message += ": " + producedNames;
                throw new EngineException(message);
            } catch (Throwable error) {
                if (job.isStopped()) throw new EngineException("Download stopped", error);
                lastError = error;
                if (index + 1 < attempts.size()) {
                    Log.w(TAG, "Download attempt " + (index + 1)
                            + " failed; trying a compatible fallback", error);
                }
            }
        }

        if (lastError instanceof EngineException) throw (EngineException) lastError;
        throw new EngineException(lastError == null
                ? "Download failed before an attempt could start"
                : textOr(lastError.getMessage(), "Download failed"), lastError);
    }

    private static List<DownloadChoice> buildDownloadAttempts(DownloadChoice choice) {
        List<DownloadChoice> attempts = new ArrayList<>();
        addAttempt(attempts, choice);

        DownloadChoice extractedChoice = choice.withDirect(null, Collections.emptyMap());
        if (choice.getDirectUrl() != null && !choice.getDirectUrl().trim().isEmpty()) {
            addAttempt(attempts, extractedChoice);
        }

        if (choice.getKind() == FormatSelector.Kind.VIDEO
                && !FormatSelector.FALLBACK_VIDEO_SELECTOR.equals(choice.getFormatSelector())) {
            DownloadChoice genericVideoChoice = extractedChoice.withFormatSelector(
                    FormatSelector.FALLBACK_VIDEO_SELECTOR);
            addAttempt(attempts, genericVideoChoice);
        }
        return attempts;
    }

    private static void addAttempt(List<DownloadChoice> attempts, DownloadChoice choice) {
        if (!attempts.contains(choice)) attempts.add(choice);
    }

    private static void clearTemporaryDirectory(File directory) {
        File[] files = directory.listFiles();
        if (files == null) return;
        for (File file : files) {
            if (!InterruptedDownloads.deleteTree(file)) {
                throw new IllegalStateException(
                        "Could not clear the temporary download before retrying");
            }
        }
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(new NotificationChannel(
                    CHANNEL_ID, "Downloads", NotificationManager.IMPORTANCE_LOW));
        }
    }

    /** Shows the oldest running download, and how many others there are. */
    private Notification buildNotification() {
        PendingIntent openApp = PendingIntent.getActivity(
                this, 0, new Intent(this, MainActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_download)
                .setContentIntent(openApp)
                .setOnlyAlertOnce(true)
                .setOngoing(true);

        Job shown = null;
        for (Job job : queue.running()) {
            shown = job;
            break;
        }
        if (shown == null) {
            return builder.setContentTitle("Preparing download\u2026").setProgress(100, 0, true).build();
        }

        int percent = shown.percent;
        String text = percent < 0 ? "Preparing\u2026"
                : percent >= 100 ? "Finishing\u2026" : percent + "%";
        int others = queue.size() - 1;
        if (others > 0) text += " \u00b7 " + others + " more";
        Intent cancel = new Intent(this, DownloadService.class)
                .setAction(ACTION_CANCEL)
                .putExtra(EXTRA_PROCESS_ID, shown.processId);
        PendingIntent cancelIntent = PendingIntent.getService(
                this, shown.processId.hashCode(), cancel,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return builder.setContentTitle(shown.title)
                .setContentText(text)
                .setProgress(100, Math.max(0, percent), percent < 0 || percent >= 100)
                .addAction(0, getString(R.string.cancel), cancelIntent)
                .build();
    }

    /** Progress arrives many times a second, and Android drops notifications sent that fast. */
    private void showNotification(boolean immediately) {
        // Nothing would ever remove a notification posted after the service has ended.
        if (destroyed || queue.isEmpty()) return;
        long now = SystemClock.elapsedRealtime();
        if (!immediately && now - lastNotificationAt < NOTIFICATION_INTERVAL_MS) return;
        lastNotificationAt = now;
        getSystemService(NotificationManager.class).notify(NOTIFICATION_ID, buildNotification());
    }

    public static void start(Context context, String url, DownloadChoice choice, String title,
                             String thumbnailUrl, String processId) {
        Intent intent = new Intent(context, DownloadService.class)
                .putExtra(EXTRA_URL, url)
                .putExtra(EXTRA_TITLE, title)
                .putExtra(EXTRA_THUMBNAIL, thumbnailUrl)
                .putExtra(EXTRA_KIND, choice.getKind().name())
                .putExtra(EXTRA_LABEL, choice.getLabel())
                .putExtra(EXTRA_SELECTOR, choice.getFormatSelector())
                .putExtra(EXTRA_DIRECT_URL, choice.getDirectUrl())
                .putExtra(EXTRA_PROCESS_ID, processId);
        if (choice.getAudioFormat() != null) {
            intent.putExtra(EXTRA_AUDIO_FORMAT, choice.getAudioFormat().getKey());
        }
        intent.putStringArrayListExtra(EXTRA_HEADER_KEYS,
                new ArrayList<>(choice.getHttpHeaders().keySet()));
        intent.putStringArrayListExtra(EXTRA_HEADER_VALUES,
                new ArrayList<>(choice.getHttpHeaders().values()));
        ContextCompat.startForegroundService(context, intent);
    }

    public static void cancel(Context context, String processId) {
        Intent intent = new Intent(context, DownloadService.class)
                .setAction(ACTION_CANCEL)
                .putExtra(EXTRA_PROCESS_ID, processId);
        context.startService(intent);
    }
}
