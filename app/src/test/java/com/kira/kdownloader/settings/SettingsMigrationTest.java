package com.kira.kdownloader.settings;

import com.kira.kdownloader.settings.store.InMemoryKeyValueStore;

import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;

public class SettingsMigrationTest {
    @Test public void freshStoreIsStampedWithTheCurrentVersion() {
        InMemoryKeyValueStore store = new InMemoryKeyValueStore();
        SettingsMigration.migrateIfNeeded(store);
        assertEquals(SettingsKeys.CURRENT_VERSION, store.getInt(SettingsKeys.VERSION, -1));
    }

    @Test public void alreadyCurrentStoreIsLeftUnchanged() {
        Map<String, String> initial = new HashMap<>();
        initial.put(SettingsKeys.VERSION, Integer.toString(SettingsKeys.CURRENT_VERSION));
        InMemoryKeyValueStore store = new InMemoryKeyValueStore(initial);
        SettingsMigration.migrateIfNeeded(store);
        assertEquals(SettingsKeys.CURRENT_VERSION, store.getInt(SettingsKeys.VERSION, -1));
    }

    @Test public void aNewerStoreIsNotDowngraded() {
        int newer = SettingsKeys.CURRENT_VERSION + 5;
        Map<String, String> initial = new HashMap<>();
        initial.put(SettingsKeys.VERSION, Integer.toString(newer));
        InMemoryKeyValueStore store = new InMemoryKeyValueStore(initial);
        SettingsMigration.migrateIfNeeded(store);
        assertEquals(newer, store.getInt(SettingsKeys.VERSION, -1));
    }

    @Test public void versionThreeRemovesSettingsThatNeverWorkedAndKeepsTheRest() {
        Map<String, String> initial = new HashMap<>();
        initial.put(SettingsKeys.VERSION, "2");
        initial.put("subtitles.enabled", "true");
        initial.put(SettingsKeys.DL_AUDIO_FORMAT, "opus");
        InMemoryKeyValueStore store = new InMemoryKeyValueStore(initial);
        SettingsMigration.migrateIfNeeded(store);
        assertEquals(false, store.contains("subtitles.enabled"));
        assertEquals("opus", store.getString(SettingsKeys.DL_AUDIO_FORMAT, ""));
    }

    @Test public void versionFourAsksForTheProxyPasswordAgain() {
        Map<String, String> initial = new HashMap<>();
        initial.put(SettingsKeys.VERSION, "3");
        initial.put(SettingsKeys.NW_PROXY_PASSWORD_SET, "true");
        InMemoryKeyValueStore store = new InMemoryKeyValueStore(initial);
        SettingsMigration.migrateIfNeeded(store);
        assertEquals(false, store.getBoolean(SettingsKeys.NW_PROXY_PASSWORD_SET, true));
    }
}
