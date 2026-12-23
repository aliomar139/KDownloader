package com.kira.kdownloader.settings;

public enum VideoQuality implements SettingOption {
    BEST("best", "Best available", Integer.MAX_VALUE),
    P1080("1080", "1080p", 1080),
    P720("720", "720p", 720),
    P480("480", "480p", 480),
    P360("360", "360p", 360);

    private final String key;
    private final String label;
    private final int maxLines;

    VideoQuality(String key, String label, int maxLines) {
        this.key = key;
        this.label = label;
        this.maxLines = maxLines;
    }

    public String getKey() { return key; }
    public String getLabel() { return label; }

    /** The highest quality this option accepts, as a number of lines. */
    public int getMaxLines() { return maxLines; }
}
