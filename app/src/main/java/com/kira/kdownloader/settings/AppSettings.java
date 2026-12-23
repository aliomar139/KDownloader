package com.kira.kdownloader.settings;

import java.util.Objects;

public final class AppSettings {
    public static final AppSettings DEFAULTS = new AppSettings();

    private final DownloadSettings download;
    private final BehaviorSettings behavior;
    private final NetworkSettings network;
    private final AppearanceSettings appearance;

    public AppSettings() {
        this(new DownloadSettings(), new BehaviorSettings(), new NetworkSettings(), new AppearanceSettings());
    }

    public AppSettings(DownloadSettings download, BehaviorSettings behavior,
                       NetworkSettings network, AppearanceSettings appearance) {
        this.download = download;
        this.behavior = behavior;
        this.network = network;
        this.appearance = appearance;
    }

    public DownloadSettings getDownload() { return download; }
    public BehaviorSettings getBehavior() { return behavior; }
    public NetworkSettings getNetwork() { return network; }
    public AppearanceSettings getAppearance() { return appearance; }

    public AppSettings withDownload(DownloadSettings value) {
        return new AppSettings(value, behavior, network, appearance);
    }

    public AppSettings withBehavior(BehaviorSettings value) {
        return new AppSettings(download, value, network, appearance);
    }

    public AppSettings withNetwork(NetworkSettings value) {
        return new AppSettings(download, behavior, value, appearance);
    }

    public AppSettings withAppearance(AppearanceSettings value) {
        return new AppSettings(download, behavior, network, value);
    }

    @Override public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof AppSettings)) return false;
        AppSettings that = (AppSettings) other;
        return download.equals(that.download)
                && behavior.equals(that.behavior)
                && network.equals(that.network)
                && appearance.equals(that.appearance);
    }

    @Override public int hashCode() {
        return Objects.hash(download, behavior, network, appearance);
    }
}
