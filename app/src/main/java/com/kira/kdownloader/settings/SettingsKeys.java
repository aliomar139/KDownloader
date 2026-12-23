package com.kira.kdownloader.settings;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class SettingsKeys {
    private SettingsKeys() {}

    public static final int CURRENT_VERSION = 3;
    public static final String VERSION = "settings.version";

    public static final String DL_VIDEO_QUALITY = "download.video_quality";
    public static final String DL_AUDIO_FORMAT = "download.audio_format";

    public static final String BH_MAX_PARALLEL = "behavior.max_parallel";

    public static final String NW_ALLOWED = "network.allowed";
    public static final String NW_PROXY_TYPE = "network.proxy_type";
    public static final String NW_PROXY_HOST = "network.proxy_host";
    public static final String NW_PROXY_PORT = "network.proxy_port";
    public static final String NW_PROXY_USER = "network.proxy_user";
    public static final String NW_PROXY_PASSWORD_SET = "network.proxy_password_set";

    public static final String AP_THEME = "appearance.theme";
    public static final String AP_DYNAMIC_COLOR = "appearance.dynamic_color";
    public static final String AP_REDUCE_ANIM = "appearance.reduce_animations";
    public static final String AP_HIGH_CONTRAST = "appearance.high_contrast";

    /** Never written to an exported settings file. */
    public static final Set<String> SENSITIVE_KEYS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(NW_PROXY_USER, NW_PROXY_PASSWORD_SET)));

    /** Settings that older versions stored but that never had any effect. */
    static final List<String> REMOVED_IN_VERSION_3 = Collections.unmodifiableList(Arrays.asList(
            "download.type", "download.video_format", "download.audio_quality", "download.frame_rate",
            "download.prefer_hdr", "download.android_codecs", "download.auto_fallback",
            "download.ask_quality", "download.thumbnail", "download.embed_thumbnail",
            "download.embed_metadata", "download.preserve_date",
            "storage.folder_uri", "storage.video_folder_uri", "storage.audio_folder_uri",
            "storage.temp_folder_uri", "storage.warn_low_space", "storage.conflict",
            "storage.filename_template", "storage.max_name_length", "storage.subfolder",
            "behavior.confirm_before", "behavior.max_retry", "behavior.auto_resume",
            "behavior.resume_queue", "behavior.prevent_duplicates", "behavior.duplicate_method",
            "behavior.queue_position", "behavior.keep_awake", "behavior.pause_battery_saver",
            "behavior.pause_overheat", "behavior.retry_reconnect", "behavior.speed_limit_enabled",
            "behavior.speed_limit_kbps", "behavior.schedule_enabled", "behavior.schedule_start",
            "behavior.schedule_end", "behavior.post_action",
            "network.roaming", "network.confirm_mobile", "network.warn_mb", "network.metered_as_mobile",
            "network.pause_on_change", "network.retry_loss",
            "subtitles.enabled", "subtitles.language", "subtitles.fallback_language", "subtitles.type",
            "subtitles.format", "subtitles.embed", "subtitles.separate_files",
            "subtitles.all_languages", "subtitles.language_in_name",
            "notifications.progress", "notifications.each_complete", "notifications.all_complete",
            "notifications.failure", "notifications.sound", "notifications.vibration",
            "notifications.actions", "notifications.group",
            "appearance.language", "appearance.compact", "appearance.show_size",
            "appearance.show_speed", "appearance.show_eta",
            "history.keep", "history.retention", "history.search",
            "processing.enable", "processing.delete_source", "processing.preserve_on_fail",
            "processing.hw_accel", "processing.priority", "processing.background",
            "processing.max_temp_mb", "processing.log_level"));
}
