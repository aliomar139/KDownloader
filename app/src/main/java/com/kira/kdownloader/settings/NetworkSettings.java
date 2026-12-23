package com.kira.kdownloader.settings;

import java.util.Objects;

public final class NetworkSettings {
    private final NetworkType allowedNetworks;
    private final ProxyType proxyType;
    private final String proxyHost;
    private final int proxyPort;
    private final String proxyUsername;
    private final boolean proxyPasswordSet;

    public NetworkSettings() {
        this(NetworkType.ANY, ProxyType.DISABLED, "", 0, "", false);
    }

    public NetworkSettings(NetworkType allowedNetworks, ProxyType proxyType, String proxyHost,
                           int proxyPort, String proxyUsername, boolean proxyPasswordSet) {
        this.allowedNetworks = allowedNetworks;
        this.proxyType = proxyType;
        this.proxyHost = proxyHost;
        this.proxyPort = proxyPort;
        this.proxyUsername = proxyUsername;
        this.proxyPasswordSet = proxyPasswordSet;
    }

    public NetworkType getAllowedNetworks() { return allowedNetworks; }
    public ProxyType getProxyType() { return proxyType; }
    public String getProxyHost() { return proxyHost; }
    public int getProxyPort() { return proxyPort; }
    public String getProxyUsername() { return proxyUsername; }
    public boolean getProxyPasswordSet() { return proxyPasswordSet; }

    public NetworkSettings withAllowedNetworks(NetworkType value) {
        return new NetworkSettings(value, proxyType, proxyHost,
                proxyPort, proxyUsername, proxyPasswordSet);
    }

    public NetworkSettings withProxyType(ProxyType value) {
        return new NetworkSettings(allowedNetworks, value, proxyHost,
                proxyPort, proxyUsername, proxyPasswordSet);
    }

    public NetworkSettings withProxyHost(String value) {
        return new NetworkSettings(allowedNetworks, proxyType, value,
                proxyPort, proxyUsername, proxyPasswordSet);
    }

    public NetworkSettings withProxyPort(int value) {
        return new NetworkSettings(allowedNetworks, proxyType, proxyHost,
                value, proxyUsername, proxyPasswordSet);
    }

    public NetworkSettings withProxyUsername(String value) {
        return new NetworkSettings(allowedNetworks, proxyType, proxyHost,
                proxyPort, value, proxyPasswordSet);
    }

    public NetworkSettings withProxyPasswordSet(boolean value) {
        return new NetworkSettings(allowedNetworks, proxyType, proxyHost,
                proxyPort, proxyUsername, value);
    }

    @Override public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof NetworkSettings)) return false;
        NetworkSettings that = (NetworkSettings) other;
        return allowedNetworks == that.allowedNetworks
                && proxyType == that.proxyType
                && proxyHost.equals(that.proxyHost)
                && proxyPort == that.proxyPort
                && proxyUsername.equals(that.proxyUsername)
                && proxyPasswordSet == that.proxyPasswordSet;
    }

    @Override public int hashCode() {
        return Objects.hash(allowedNetworks, proxyType, proxyHost, proxyPort,
                proxyUsername, proxyPasswordSet);
    }
}
