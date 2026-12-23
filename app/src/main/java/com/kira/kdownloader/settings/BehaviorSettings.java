package com.kira.kdownloader.settings;

import java.util.Objects;

public final class BehaviorSettings {
    private final int maxSimultaneousDownloads;

    public BehaviorSettings() {
        this(2);
    }

    public BehaviorSettings(int maxSimultaneousDownloads) {
        this.maxSimultaneousDownloads = maxSimultaneousDownloads;
    }

    public int getMaxSimultaneousDownloads() { return maxSimultaneousDownloads; }

    public BehaviorSettings withMaxSimultaneousDownloads(int value) {
        return new BehaviorSettings(value);
    }

    @Override public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof BehaviorSettings)) return false;
        BehaviorSettings that = (BehaviorSettings) other;
        return maxSimultaneousDownloads == that.maxSimultaneousDownloads;
    }

    @Override public int hashCode() {
        return Objects.hash(maxSimultaneousDownloads);
    }
}
