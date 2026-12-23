package com.kira.kdownloader.settings;

public enum NetworkType implements SettingOption {
    WIFI_ONLY("wifi", "Wi-Fi only"), ANY("any", "Any network");
    private final String key; private final String label;
    NetworkType(String key, String label) { this.key = key; this.label = label; }
    public String getKey() { return key; } public String getLabel() { return label; }
}
