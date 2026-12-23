package com.kira.kdownloader.settings;

import java.util.Objects;

public final class AppearanceSettings {
    private final AppTheme theme;
    private final boolean dynamicColor;
    private final boolean reduceAnimations;
    private final boolean highContrast;

    public AppearanceSettings() {
        this(AppTheme.SYSTEM, false, false, false);
    }

    public AppearanceSettings(AppTheme theme, boolean dynamicColor, boolean reduceAnimations,
                              boolean highContrast) {
        this.theme = theme;
        this.dynamicColor = dynamicColor;
        this.reduceAnimations = reduceAnimations;
        this.highContrast = highContrast;
    }

    public AppTheme getTheme() { return theme; }
    public boolean getDynamicColor() { return dynamicColor; }
    public boolean getReduceAnimations() { return reduceAnimations; }
    public boolean getHighContrast() { return highContrast; }

    public AppearanceSettings withTheme(AppTheme value) {
        return new AppearanceSettings(value, dynamicColor, reduceAnimations, highContrast);
    }

    public AppearanceSettings withDynamicColor(boolean value) {
        return new AppearanceSettings(theme, value, reduceAnimations, highContrast);
    }

    public AppearanceSettings withReduceAnimations(boolean value) {
        return new AppearanceSettings(theme, dynamicColor, value, highContrast);
    }

    public AppearanceSettings withHighContrast(boolean value) {
        return new AppearanceSettings(theme, dynamicColor, reduceAnimations, value);
    }

    @Override public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof AppearanceSettings)) return false;
        AppearanceSettings that = (AppearanceSettings) other;
        return theme == that.theme
                && dynamicColor == that.dynamicColor
                && reduceAnimations == that.reduceAnimations
                && highContrast == that.highContrast;
    }

    @Override public int hashCode() {
        return Objects.hash(theme, dynamicColor, reduceAnimations, highContrast);
    }
}
