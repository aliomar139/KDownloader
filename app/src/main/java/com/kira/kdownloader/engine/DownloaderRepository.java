package com.kira.kdownloader.engine;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import androidx.annotation.WorkerThread;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kira.kdownloader.BuildConfig;
import com.kira.kdownloader.R;
import com.kira.kdownloader.settings.AudioFormat;
import com.kira.kdownloader.settings.ProxyAddress;
import com.kira.kdownloader.settings.SettingsRepository;
import com.yausername.ffmpeg.FFmpeg;
import com.yausername.youtubedl_android.YoutubeDL;
import com.yausername.youtubedl_android.YoutubeDLRequest;

import java.io.File;
import java.net.URL;
import java.net.HttpURLConnection;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.ReentrantLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.regex.Pattern;

import kotlin.Unit;

public final class DownloaderRepository implements AutoCloseable {
    private static final String TAG = "DownloaderRepository";
    private static final String PREFERENCES_NAME = "download_engine";
    private static final String LAST_UPDATE_ATTEMPT = "last_update_attempt";
    private static final String YTDLP_PREFERENCES_NAME = "youtubedl-android";
    private static final String YTDLP_VERSION_KEY = "dlpVersion";
    private static final String YTDLP_VERSION_NAME_KEY = "dlpVersionName";
    private static final String COOKIE_FILE_NAME = "extractor-cookies.txt";
    private static final long UPDATE_INTERVAL_MS = 24L * 60L * 60L * 1000L;
    private static final int UPDATE_CHECK_TIMEOUT_MS = 10_000;
    private static final String LATEST_ENGINE_URL =
            "https://api.github.com/repos/yt-dlp/yt-dlp-nightly-builds/releases/latest";
    private static final long UPDATE_RETRY_DELAY_MS = 60L * 60L * 1000L;
    private static final int MAX_OUTPUT_TITLE_LENGTH = 120;

    private static final ReentrantLock INIT_LOCK = new ReentrantLock();
    /**
     * Updating replaces the yt-dlp files on disk, which breaks a process that is reading them.
     * Running yt-dlp holds the read side, replacing it holds the write side.
     */
    private static final ReentrantReadWriteLock ENGINE_FILES = new ReentrantReadWriteLock();
    private static final long MAX_WAIT_FOR_UPDATE_SECONDS = 60L;
    private static final Pattern SAFE_HEADER_NAME = Pattern.compile("[A-Za-z0-9-]+");
    private static final Pattern INVALID_FILE_NAME_CHARACTERS =
            Pattern.compile("[\\\\/:*?\"<>|\\x00-\\x1F]");

    private static volatile boolean initialized;

    private final Context appContext;
    private final SettingsRepository settings;
    private final ExecutorService backgroundExecutor = Executors.newSingleThreadExecutor();
    private final AtomicBoolean updateInFlight = new AtomicBoolean();

    @FunctionalInterface
    public interface ProgressListener {
        void onProgress(float progress, long etaSeconds, String line);
    }

    public DownloaderRepository(Context context) {
        appContext = context.getApplicationContext();
        settings = SettingsRepository.create(appContext);
    }

    /** The yt-dlp version in use, which is newer than the bundled one after an update. */
    public static String engineVersion(Context context) {
        return context.getSharedPreferences(YTDLP_PREFERENCES_NAME, Context.MODE_PRIVATE)
                .getString(YTDLP_VERSION_KEY, BuildConfig.BUNDLED_YTDLP_VERSION);
    }

    @WorkerThread
    public void init() throws EngineException {
        INIT_LOCK.lock();
        try {
            if (!initialized) {
                try {
                    YoutubeDL.getInstance().init(appContext);
                    FFmpeg.getInstance().init(appContext);
                    String installedVersion = ensureCurrentYtDlpInstalled();
                    registerBundledYtDlpVersionIfNeeded(installedVersion);
                    initialized = true;
                } catch (Throwable error) {
                    throw new EngineException("Failed to initialize download engine", error);
                }
            }
        } finally {
            INIT_LOCK.unlock();
        }

        if (updateInFlight.compareAndSet(false, true)) {
            backgroundExecutor.execute(() -> {
                try {
                    updateEngineIfNeeded();
                } finally {
                    updateInFlight.set(false);
                }
            });
        }
    }

    @WorkerThread
    public MediaInfo fetchInfo(String url) throws EngineException {
        Throwable lastError = null;
        for (int attempt = 0; attempt < 2; attempt++) {
            YoutubeDLRequest request = baseRequest(url)
                    .addOption("--quiet")
                    .addOption("--no-warnings")
                    .addOption("--no-progress")
                    .addOption("--dump-json");
            try {
                JsonNode info = YoutubeDL.getInstance().getObjectMapper().readTree(
                        runEngine(request, null, null));
                return mediaInfoFromJson(info, url);
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
                throw new EngineException("Canceled", error);
            } catch (Throwable error) {
                lastError = error;
                if (attempt == 0) Log.w(TAG, "Media extraction failed; retrying once", error);
            }
        }

        if (lastError == null) lastError = new IllegalStateException("No media information strategy was attempted");
        Log.e(TAG, "Could not fetch media information for " + url, lastError);
        throw new EngineException(readableErrorMessage(url, lastError), lastError);
    }

    public YoutubeDLRequest buildRequest(String url, DownloadChoice choice, File outputDirectory,
                                         String outputTitle) throws EngineException {
        String outputPath = new File(
                outputDirectory, safeOutputTitle(outputTitle) + ".%(ext)s").getAbsolutePath();
        String directUrl = choice.getDirectUrl();
        if (directUrl != null && !directUrl.trim().isEmpty()) {
            YoutubeDLRequest request = new YoutubeDLRequest(directUrl).addOption("-o", outputPath);
            for (Map.Entry<String, String> header : choice.getHttpHeaders().entrySet()) {
                String name = header.getKey();
                String value = header.getValue();
                if (SAFE_HEADER_NAME.matcher(name).matches()
                        && value.indexOf('\r') < 0 && value.indexOf('\n') < 0) {
                    request.addOption("--add-header", name + ":" + value);
                }
            }
            addProxy(request);
            addOutputOptions(request, choice);
            return request;
        }

        YoutubeDLRequest request = baseRequest(url)
                .addOption("-o", outputPath)
                .addOption("-f", choice.getFormatSelector());
        addOutputOptions(request, choice);
        return request;
    }

    private static void addOutputOptions(YoutubeDLRequest request, DownloadChoice choice) {
        if (choice.getKind() == FormatSelector.Kind.AUDIO) {
            AudioFormat format = choice.getAudioFormat() == null ? AudioFormat.MP3 : choice.getAudioFormat();
            // "best" keeps the audio exactly as the site provides it.
            request.addOption("-x").addOption("--audio-format",
                    format == AudioFormat.ORIGINAL ? "best" : format.getKey());
        } else {
            request.addOption("--merge-output-format", "mp4");
        }
    }

    @WorkerThread
    public void execute(YoutubeDLRequest request, String processId,
                        ProgressListener onProgress) throws EngineException {
        try {
            runEngine(request, processId, onProgress);
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new EngineException("Download stopped", error);
        } catch (Throwable error) {
            throw new EngineException(ErrorMessages.explain(error.getMessage(), "Download failed"), error);
        }
    }

    private static String runEngine(YoutubeDLRequest request, String processId,
                                    ProgressListener onProgress) throws Exception {
        boolean locked = ENGINE_FILES.readLock().tryLock(MAX_WAIT_FOR_UPDATE_SECONDS, TimeUnit.SECONDS);
        if (!locked) throw new EngineException("The download engine is still updating. Try again in a moment.");
        try {
            return YoutubeDL.getInstance().execute(request, processId, (progress, etaSeconds, line) -> {
                if (onProgress != null) onProgress.onProgress(progress, etaSeconds, line == null ? "" : line);
                return Unit.INSTANCE;
            }).getOut();
        } finally {
            ENGINE_FILES.readLock().unlock();
        }
    }

    public boolean cancel(String processId) {
        return YoutubeDL.getInstance().destroyProcessById(processId);
    }

    private void addProxy(YoutubeDLRequest request) throws EngineException {
        try {
            String address = ProxyAddress.from(settings.read().getNetwork(), settings.proxyPassword());
            if (!address.isEmpty()) request.addOption("--proxy", address);
        } catch (IllegalArgumentException error) {
            throw new EngineException(error.getMessage(), error);
        }
    }

    private YoutubeDLRequest baseRequest(String url) throws EngineException {
        YoutubeDLRequest request = new YoutubeDLRequest(url)
                .addOption("--no-playlist")
                .addOption("--user-agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
                        + "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36")
                .addOption("--extractor-retries", "3")
                .addOption("--retries", "3")
                .addOption("--socket-timeout", "30");

        addProxy(request);

        File cookieFile = new File(appContext.getNoBackupFilesDir(), COOKIE_FILE_NAME);
        if (cookieFile.isFile() && cookieFile.length() > 0) {
            request.addOption("--cookies", cookieFile.getAbsolutePath());
        }

        if (ExtractorOptions.isTikTokUrl(url)) {
            request.addOption("--extractor-args", "tiktok:app_info=");
        } else if (ExtractorOptions.isYouTubeUrl(url)) {
            request.addOption("--remote-components", "ejs:github");
        }
        return request;
    }

    private String ensureCurrentYtDlpInstalled() throws IOException {
        String installedVersion = readInstalledYtDlpVersion();
        if (!YtDlpVersionPolicy.shouldInstallBundled(
                installedVersion, BuildConfig.BUNDLED_YTDLP_VERSION)) {
            return installedVersion == null ? "" : installedVersion;
        }

        Log.i(TAG, "Replacing stale yt-dlp "
                + (installedVersion == null ? "unknown" : installedVersion)
                + " with bundled " + BuildConfig.BUNDLED_YTDLP_VERSION);
        installBundledYtDlp();
        String verifiedVersion = readInstalledYtDlpVersion();
        if (!BuildConfig.BUNDLED_YTDLP_VERSION.equals(verifiedVersion)) {
            throw new IllegalStateException("Bundled yt-dlp verification failed: found "
                    + (verifiedVersion == null ? "unknown" : verifiedVersion));
        }
        return verifiedVersion;
    }

    private String readInstalledYtDlpVersion() {
        try {
            String output = YoutubeDL.getInstance().execute(
                    new YoutubeDLRequest(Collections.emptyList()).addOption("--version")).getOut();
            for (String line : output.split("\\R")) {
                if (!line.trim().isEmpty()) return line.trim();
            }
        } catch (Throwable error) {
            Log.w(TAG, "Could not read the installed yt-dlp version", error);
        }
        return null;
    }

    private void installBundledYtDlp() throws IOException {
        File directory = new File(appContext.getNoBackupFilesDir(),
                YoutubeDL.baseName + "/" + YoutubeDL.ytdlpDirName);
        if (!directory.mkdirs() && !directory.isDirectory()) {
            throw new IOException("Could not create the yt-dlp directory");
        }
        File target = new File(directory, YoutubeDL.ytdlpBin);
        File temporary = new File(directory, YoutubeDL.ytdlpBin + ".new");

        try {
            try (InputStream input = appContext.getResources().openRawResource(R.raw.ytdlp);
                 FileOutputStream output = new FileOutputStream(temporary)) {
                byte[] buffer = new byte[8192];
                int count;
                while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            }
            if (temporary.length() <= 0) throw new IOException("Bundled yt-dlp resource is empty");
            if (target.exists() && !target.delete()) throw new IOException("Could not replace stale yt-dlp");
            if (!temporary.renameTo(target)) {
                copyFile(temporary, target);
                if (!temporary.delete()) throw new IOException("Could not remove temporary yt-dlp copy");
            }
        } finally {
            if (temporary.exists() && !temporary.delete()) {
                Log.w(TAG, "Could not remove " + temporary.getAbsolutePath());
            }
        }
    }

    private static void copyFile(File source, File target) throws IOException {
        try (InputStream input = new java.io.FileInputStream(source);
             FileOutputStream output = new FileOutputStream(target)) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
        }
    }

    private void registerBundledYtDlpVersionIfNeeded(String installedVersion) {
        SharedPreferences ytdlpPreferences = appContext.getSharedPreferences(
                YTDLP_PREFERENCES_NAME, Context.MODE_PRIVATE);
        if (!BuildConfig.BUNDLED_YTDLP_VERSION.equals(installedVersion)) return;

        if (installedVersion.equals(ytdlpPreferences.getString(YTDLP_VERSION_KEY, null))) return;

        ytdlpPreferences.edit()
                .putString(YTDLP_VERSION_KEY, BuildConfig.BUNDLED_YTDLP_VERSION)
                .putString(YTDLP_VERSION_NAME_KEY,
                        "yt-dlp " + BuildConfig.BUNDLED_YTDLP_VERSION)
                .apply();
        Log.i(TAG, "Using bundled yt-dlp " + BuildConfig.BUNDLED_YTDLP_VERSION);
    }

    private static String readableErrorMessage(String url, Throwable error) {
        StringBuilder details = new StringBuilder();
        for (Throwable current = error; current != null; current = current.getCause()) {
            String message = current.getMessage();
            if (message != null && !message.trim().isEmpty()) details.append(message).append('\n');
        }
        String lower = details.toString().toLowerCase(Locale.ROOT);
        if (ExtractorOptions.isTikTokUrl(url)) {
            if (lower.contains("impersonat") || lower.contains("cookies-from-browser")
                    || lower.contains("user-agent is blocked") || lower.contains("waf")
                    || lower.contains("expecting value") || lower.contains("column 1")
                    || lower.contains("unexpected response from webpage request")
                    || lower.contains("video not available")) {
                return "TikTok blocked access or this video is private/unavailable. "
                        + "Try copying the link directly from the browser or app.";
            }
        }
        if (ExtractorOptions.isFacebookUrl(url) && lower.contains("cannot parse data")) {
            return "Facebook did not expose downloadable media for this link. Public videos work best.";
        }
        if ((ExtractorOptions.isInstagramUrl(url) || ExtractorOptions.isFacebookUrl(url))
                && (lower.contains("login required") || lower.contains("requires authentication")
                || lower.contains("requested content is not available"))) {
            return "This post requires an account or is not public.";
        }
        if (lower.contains("impersonat") || lower.contains("no impersonate target")) {
            return "The site requested browser impersonation which is restricted. Please try another link.";
        }
        return ErrorMessages.explain(error.getMessage(), "Could not read this link");
    }

    static MediaInfo mediaInfoFromJson(JsonNode info, String sourceUrl) throws EngineException {
        if (info == null || !info.isObject()) {
            throw new EngineException("The site returned invalid media information");
        }
        List<FormatInput> formats = new ArrayList<>();
        JsonNode sourceFormats = info.path("formats");
        if (sourceFormats.isArray()) {
            for (JsonNode format : sourceFormats) {
                long exactSize = positiveLong(format.get("filesize"));
                long approximateSize = positiveLong(format.get("filesize_approx"));
                int width = positiveInt(format.get("width"));
                int height = positiveInt(format.get("height"));
                Long size = null;
                if (exactSize > 0) size = exactSize;
                else if (approximateSize > 0) size = approximateSize;
                formats.add(new FormatInput(
                        valueOrEmpty(textOrNull(format.get("format_id"))),
                        valueOrEmpty(textOrNull(format.get("ext"))),
                        width > 0 ? width : null,
                        height > 0 ? height : null,
                        textOrNull(format.get("vcodec")),
                        textOrNull(format.get("acodec")),
                        textOrNull(format.get("url")),
                        stringMap(format.get("http_headers")),
                        size
                ));
            }
        }
        if (formats.isEmpty()) throw new EngineException("No downloadable media was found at this link");

        String title = textOrNull(info.get("title"));
        return new MediaInfo(
                title == null || title.trim().isEmpty() ? sourceUrl : title,
                textOrNull(info.get("thumbnail")),
                FormatSelector.choices(formats, sourceUrl),
                positiveInt(info.get("duration")),
                textOrNull(info.get("uploader"))
        );
    }

    static long positiveLong(JsonNode value) {
        return value == null || !value.isNumber() || value.longValue() <= 0L
                ? 0L : value.longValue();
    }

    static int positiveInt(JsonNode value) {
        return (int) Math.min(positiveLong(value), Integer.MAX_VALUE);
    }

    private static String textOrNull(JsonNode value) {
        return value == null || value.isNull() ? null : value.asText();
    }

    private static Map<String, String> stringMap(JsonNode value) {
        if (value == null || !value.isObject()) return Collections.emptyMap();
        Map<String, String> result = new LinkedHashMap<>();
        Iterator<Map.Entry<String, JsonNode>> fields = value.fields();
        while (fields.hasNext()) {
            Map.Entry<String, JsonNode> field = fields.next();
            String text = textOrNull(field.getValue());
            if (text != null) result.put(field.getKey(), text);
        }
        return result;
    }

    private void updateEngineIfNeeded() {
        SharedPreferences preferences = appContext.getSharedPreferences(
                PREFERENCES_NAME, Context.MODE_PRIVATE);
        long now = System.currentTimeMillis();
        if (now - preferences.getLong(LAST_UPDATE_ATTEMPT, 0L) < UPDATE_INTERVAL_MS) return;

        // Everything slow or likely to fail happens before the lock, so links do not wait for it.
        String latest;
        try {
            latest = latestEngineVersion();
        } catch (IOException | RuntimeException error) {
            Log.w(TAG, "Could not look for a yt-dlp update", error);
            retryUpdateLater(preferences);
            return;
        }
        if (latest.equals(engineVersion(appContext))) {
            preferences.edit().putLong(LAST_UPDATE_ATTEMPT, now).apply();
            return;
        }

        // Downloads come first. When one is running, the next screen or download tries again.
        if (!ENGINE_FILES.writeLock().tryLock()) return;
        try {
            YoutubeDL.getInstance().updateYoutubeDL(appContext, YoutubeDL.UpdateChannel._NIGHTLY);
            preferences.edit().putLong(LAST_UPDATE_ATTEMPT, now).apply();
            Log.i(TAG, "yt-dlp is up to date: " + engineVersion(appContext));
        } catch (Throwable error) {
            Log.w(TAG, "Could not update yt-dlp", error);
            retryUpdateLater(preferences);
        } finally {
            ENGINE_FILES.writeLock().unlock();
        }
    }

    private static void retryUpdateLater(SharedPreferences preferences) {
        preferences.edit().putLong(LAST_UPDATE_ATTEMPT,
                System.currentTimeMillis() - UPDATE_INTERVAL_MS + UPDATE_RETRY_DELAY_MS).apply();
    }

    private static String latestEngineVersion() throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(LATEST_ENGINE_URL).openConnection();
        connection.setConnectTimeout(UPDATE_CHECK_TIMEOUT_MS);
        connection.setReadTimeout(UPDATE_CHECK_TIMEOUT_MS);
        try (InputStream body = connection.getInputStream()) {
            return new ObjectMapper().readTree(body).path("tag_name").asText();
        } finally {
            connection.disconnect();
        }
    }

    private static String safeOutputTitle(String title) {
        String safe = INVALID_FILE_NAME_CHARACTERS.matcher(title).replaceAll("_");
        int start = 0;
        int end = safe.length();
        while (start < end && (safe.charAt(start) == ' ' || safe.charAt(start) == '.')) start++;
        while (end > start && (safe.charAt(end - 1) == ' ' || safe.charAt(end - 1) == '.')) end--;
        safe = safe.substring(start, end);
        if (safe.length() > MAX_OUTPUT_TITLE_LENGTH) safe = safe.substring(0, MAX_OUTPUT_TITLE_LENGTH);
        return safe.isEmpty() ? "download" : safe;
    }

    private static String valueOrEmpty(String value) {
        return value == null ? "" : value;
    }

    @Override public void close() {
        backgroundExecutor.shutdownNow();
    }
}
