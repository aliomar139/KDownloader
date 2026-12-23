package com.kira.kdownloader.settings;

import android.content.Context;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;

import com.kira.kdownloader.settings.store.InMemorySecureStore;
import com.kira.kdownloader.settings.store.KeyValueStore;
import com.kira.kdownloader.settings.store.KeystoreSecureStore;
import com.kira.kdownloader.settings.store.SecureStore;
import com.kira.kdownloader.settings.store.SharedPreferencesKeyValueStore;

import java.util.LinkedHashMap;
import java.util.Map;

public final class SettingsRepository {
    private static final String UNSET = "\u0000__kdl_unset__";

    private final KeyValueStore store;
    private final SecureStore secure;

    public interface Transform {
        AppSettings apply(AppSettings settings);
    }

    public SettingsRepository(KeyValueStore store) {
        this(store, new InMemorySecureStore());
    }

    public SettingsRepository(KeyValueStore store, SecureStore secure) {
        this.store = store;
        this.secure = secure;
        boolean fresh = !store.contains(SettingsKeys.VERSION);
        SettingsMigration.migrateIfNeeded(store);
        if (fresh) store.edit(editor -> encode(AppSettings.DEFAULTS, new EditorSink(editor)));
    }

    /** The app's real settings, including access to the encrypted proxy password. */
    public static SettingsRepository create(Context context) {
        return new SettingsRepository(new SharedPreferencesKeyValueStore(context),
                new KeystoreSecureStore(context));
    }

    public AppSettings read() {
        AppSettings decoded = decode(new StoreSource(store));
        return decoded.withNetwork(decoded.getNetwork().withProxyPasswordSet(
                store.getBoolean(SettingsKeys.NW_PROXY_PASSWORD_SET, false)));
    }

    public LiveData<AppSettings> observe() {
        MediatorLiveData<AppSettings> result = new MediatorLiveData<>();
        result.setValue(read());
        result.addSource(store.getChanges(), ignored -> result.setValue(read()));
        return result;
    }

    public void save(AppSettings settings) {
        AppSettings clean = sanitize(settings);
        store.edit(editor -> encode(clean, new DiffEditorSink(editor)));
    }

    public void update(Transform transform) {
        save(transform.apply(read()));
    }

    public void setProxyPassword(String password) {
        boolean present = password != null && !password.isEmpty();
        if (present) secure.put(SecureKeys.PROXY_PASSWORD, password);
        else secure.remove(SecureKeys.PROXY_PASSWORD);
        store.edit(editor -> editor.putBoolean(SettingsKeys.NW_PROXY_PASSWORD_SET, present));
    }

    public String proxyPassword() {
        return secure.get(SecureKeys.PROXY_PASSWORD);
    }

    public void resetAll() {
        setProxyPassword(null);
        save(AppSettings.DEFAULTS);
    }

    public String exportToJson() {
        Map<String, String> values = new LinkedHashMap<>();
        values.put(SettingsKeys.VERSION, Integer.toString(SettingsKeys.CURRENT_VERSION));
        encode(sanitize(read()), new MapSink(values));
        return SettingsCodec.encode(values);
    }

    public ImportResult importFromJson(String json) {
        Map<String, String> map = SettingsCodec.decode(json);
        if (map == null) return new ImportResult.Failure("This file is not a valid settings export.");
        if (map.isEmpty()) return new ImportResult.Failure("The settings file is empty.");
        NetworkSettings current = read().getNetwork();
        AppSettings imported = decode(new MapSource(map));
        NetworkSettings network = imported.getNetwork();
        boolean sameProxy = network.getProxyType() == current.getProxyType()
                && network.getProxyHost().trim().equals(current.getProxyHost())
                && network.getProxyPort() == current.getProxyPort();
        // Credentials are never exported. Keep the ones on this device only for the same server,
        // or an imported file could send them to another one.
        if (!sameProxy) setProxyPassword(null);
        save(imported.withNetwork(network.withProxyUsername(
                sameProxy ? current.getProxyUsername() : "")));
        return new ImportResult.Success();
    }

    public abstract static class ImportResult {
        private ImportResult() {}

        public abstract String getMessage();

        public static final class Success extends ImportResult {
            @Override public String getMessage() { return "Settings imported"; }
        }

        public static final class Failure extends ImportResult {
            private final String reason;
            Failure(String reason) { this.reason = reason; }
            @Override public String getMessage() { return reason; }
        }
    }

    private static AppSettings sanitize(AppSettings settings) {
        BehaviorSettings behavior = settings.getBehavior();
        NetworkSettings network = settings.getNetwork();
        return settings
                .withBehavior(behavior.withMaxSimultaneousDownloads(
                        clamp(behavior.getMaxSimultaneousDownloads(), 1, 5)))
                .withNetwork(network
                        .withProxyHost(network.getProxyHost().trim())
                        .withProxyPort(clamp(network.getProxyPort(), 0, 65535)));
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static AppSettings decode(Source source) {
        return new AppSettings(
                new DownloadSettings(
                        source.option(SettingsKeys.DL_VIDEO_QUALITY, VideoQuality.values(), VideoQuality.BEST),
                        source.option(SettingsKeys.DL_AUDIO_FORMAT, AudioFormat.values(), AudioFormat.MP3)),
                new BehaviorSettings(source.integer(SettingsKeys.BH_MAX_PARALLEL, 2)),
                new NetworkSettings(
                        source.option(SettingsKeys.NW_ALLOWED, NetworkType.values(), NetworkType.ANY),
                        source.option(SettingsKeys.NW_PROXY_TYPE, ProxyType.values(), ProxyType.DISABLED),
                        source.str(SettingsKeys.NW_PROXY_HOST, ""),
                        source.integer(SettingsKeys.NW_PROXY_PORT, 0),
                        source.str(SettingsKeys.NW_PROXY_USER, ""),
                        false),
                new AppearanceSettings(
                        source.option(SettingsKeys.AP_THEME, AppTheme.values(), AppTheme.SYSTEM),
                        source.bool(SettingsKeys.AP_DYNAMIC_COLOR, false),
                        source.bool(SettingsKeys.AP_REDUCE_ANIM, false),
                        source.bool(SettingsKeys.AP_HIGH_CONTRAST, false)));
    }

    private static void encode(AppSettings settings, Sink sink) {
        sink.str(SettingsKeys.DL_VIDEO_QUALITY, settings.getDownload().getVideoQuality().getKey());
        sink.str(SettingsKeys.DL_AUDIO_FORMAT, settings.getDownload().getAudioFormat().getKey());

        sink.integer(SettingsKeys.BH_MAX_PARALLEL, settings.getBehavior().getMaxSimultaneousDownloads());

        NetworkSettings network = settings.getNetwork();
        sink.str(SettingsKeys.NW_ALLOWED, network.getAllowedNetworks().getKey());
        sink.str(SettingsKeys.NW_PROXY_TYPE, network.getProxyType().getKey());
        sink.str(SettingsKeys.NW_PROXY_HOST, network.getProxyHost());
        sink.integer(SettingsKeys.NW_PROXY_PORT, network.getProxyPort());
        sink.str(SettingsKeys.NW_PROXY_USER, network.getProxyUsername());

        AppearanceSettings appearance = settings.getAppearance();
        sink.str(SettingsKeys.AP_THEME, appearance.getTheme().getKey());
        sink.bool(SettingsKeys.AP_DYNAMIC_COLOR, appearance.getDynamicColor());
        sink.bool(SettingsKeys.AP_REDUCE_ANIM, appearance.getReduceAnimations());
        sink.bool(SettingsKeys.AP_HIGH_CONTRAST, appearance.getHighContrast());
    }

    private interface Source {
        String str(String key, String fallback);
        int integer(String key, int fallback);
        boolean bool(String key, boolean fallback);

        default <T extends Enum<T> & SettingOption> T option(String key, T[] values, T fallback) {
            return SettingsOptions.optionFromKey(values, str(key, fallback.getKey()), fallback);
        }
    }

    private static final class StoreSource implements Source {
        private final KeyValueStore store;
        StoreSource(KeyValueStore store) { this.store = store; }
        @Override public String str(String key, String fallback) { return store.getString(key, fallback); }
        @Override public int integer(String key, int fallback) { return store.getInt(key, fallback); }
        @Override public boolean bool(String key, boolean fallback) { return store.getBoolean(key, fallback); }
    }

    private static final class MapSource implements Source {
        private final Map<String, String> map;
        MapSource(Map<String, String> map) { this.map = map; }

        @Override public String str(String key, String fallback) {
            String value = map.get(key);
            return value == null ? fallback : value;
        }

        @Override public int integer(String key, int fallback) {
            try {
                return Integer.parseInt(str(key, Integer.toString(fallback)));
            } catch (NumberFormatException error) {
                return fallback;
            }
        }

        @Override public boolean bool(String key, boolean fallback) {
            String value = map.get(key);
            if ("true".equals(value)) return true;
            if ("false".equals(value)) return false;
            return fallback;
        }
    }

    private interface Sink {
        void str(String key, String value);
        void integer(String key, int value);
        void bool(String key, boolean value);
    }

    private static final class EditorSink implements Sink {
        private final KeyValueStore.Editor editor;
        EditorSink(KeyValueStore.Editor editor) { this.editor = editor; }
        @Override public void str(String key, String value) { editor.putString(key, value); }
        @Override public void integer(String key, int value) { editor.putInt(key, value); }
        @Override public void bool(String key, boolean value) { editor.putBoolean(key, value); }
    }

    /** Writes only what changed, so observers are not woken for nothing. */
    private final class DiffEditorSink implements Sink {
        private final KeyValueStore.Editor editor;
        DiffEditorSink(KeyValueStore.Editor editor) { this.editor = editor; }

        @Override public void str(String key, String value) {
            if (!store.getString(key, UNSET).equals(value)) editor.putString(key, value);
        }

        @Override public void integer(String key, int value) {
            if (store.getInt(key, Integer.MIN_VALUE) != value) editor.putInt(key, value);
        }

        @Override public void bool(String key, boolean value) {
            if (store.getBoolean(key, !value) != value) editor.putBoolean(key, value);
        }
    }

    private static final class MapSink implements Sink {
        private final Map<String, String> map;
        MapSink(Map<String, String> map) { this.map = map; }
        @Override public void str(String key, String value) { map.put(key, value); }
        @Override public void integer(String key, int value) { map.put(key, Integer.toString(value)); }
        @Override public void bool(String key, boolean value) { map.put(key, Boolean.toString(value)); }
    }
}
