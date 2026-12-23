package com.kira.kdownloader.settings;

import java.util.Objects;

public final class DownloadSettings {
    private final VideoQuality videoQuality;
    private final AudioFormat audioFormat;

    public DownloadSettings() {
        this(VideoQuality.BEST, AudioFormat.MP3);
    }

    public DownloadSettings(VideoQuality videoQuality, AudioFormat audioFormat) {
        this.videoQuality = videoQuality;
        this.audioFormat = audioFormat;
    }

    public VideoQuality getVideoQuality() { return videoQuality; }
    public AudioFormat getAudioFormat() { return audioFormat; }

    public DownloadSettings withVideoQuality(VideoQuality value) {
        return new DownloadSettings(value, audioFormat);
    }

    public DownloadSettings withAudioFormat(AudioFormat value) {
        return new DownloadSettings(videoQuality, value);
    }

    @Override public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof DownloadSettings)) return false;
        DownloadSettings that = (DownloadSettings) other;
        return videoQuality == that.videoQuality
                && audioFormat == that.audioFormat;
    }

    @Override public int hashCode() {
        return Objects.hash(videoQuality, audioFormat);
    }
}
