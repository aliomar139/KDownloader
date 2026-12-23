package com.kira.kdownloader.settings;

import com.kira.kdownloader.settings.store.InMemoryKeyValueStore;
import com.kira.kdownloader.settings.store.InMemorySecureStore;

import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

public class SettingsRepositoryTest {
    private SettingsRepository repo() { return repo(new InMemoryKeyValueStore()); }
    private SettingsRepository repo(InMemoryKeyValueStore store) { return repo(store, new InMemorySecureStore()); }
    private SettingsRepository repo(InMemoryKeyValueStore store, InMemorySecureStore secure) { return new SettingsRepository(store, secure); }

    @Test public void freshInstallReturnsDocumentedDefaults() {
        assertEquals(AppSettings.DEFAULTS, repo().read());
    }

    @Test public void settingsPersistAcrossRepositoryRecreation() {
        InMemoryKeyValueStore store = new InMemoryKeyValueStore();
        repo(store).update(settings -> settings.withDownload(
                settings.getDownload().withVideoQuality(VideoQuality.P480).withAudioFormat(AudioFormat.OPUS)));
        AppSettings restored = repo(store).read();
        assertEquals(VideoQuality.P480, restored.getDownload().getVideoQuality());
        assertEquals(AudioFormat.OPUS, restored.getDownload().getAudioFormat());
    }

    @Test public void outOfRangeValuesAreClampedOnSave() {
        InMemoryKeyValueStore store = new InMemoryKeyValueStore();
        repo(store).update(settings -> settings
                .withBehavior(settings.getBehavior().withMaxSimultaneousDownloads(99))
                .withNetwork(settings.getNetwork().withProxyPort(99999)));
        AppSettings read = repo(store).read();
        assertEquals(5, read.getBehavior().getMaxSimultaneousDownloads());
        assertEquals(65535, read.getNetwork().getProxyPort());
    }

    @Test public void malformedStoredValueFallsBackToDefaultInsteadOfCrashing() {
        Map<String, String> initial = new HashMap<>();
        initial.put(SettingsKeys.DL_AUDIO_FORMAT, "not_a_real_format");
        initial.put(SettingsKeys.BH_MAX_PARALLEL, "not_a_number");
        AppSettings read = repo(new InMemoryKeyValueStore(initial)).read();
        assertEquals(AudioFormat.MP3, read.getDownload().getAudioFormat());
        assertEquals(2, read.getBehavior().getMaxSimultaneousDownloads());
    }

    @Test public void resetAllRestoresEveryDefault() {
        InMemoryKeyValueStore store = new InMemoryKeyValueStore();
        SettingsRepository repository = repo(store);
        repository.update(settings -> settings.withAppearance(
                settings.getAppearance().withTheme(AppTheme.DARK).withHighContrast(true)));
        assertNotEquals(AppSettings.DEFAULTS, repository.read());
        repository.resetAll();
        assertEquals(AppSettings.DEFAULTS, repository.read());
    }

    @Test public void proxyPasswordUsesSecureStorageAndNeverAppearsInTheStoreOrExport() {
        InMemoryKeyValueStore store = new InMemoryKeyValueStore();
        InMemorySecureStore secure = new InMemorySecureStore();
        SettingsRepository repository = repo(store, secure);
        repository.update(settings -> settings.withNetwork(settings.getNetwork().withProxyUsername("alice")));
        repository.setProxyPassword("s3cret-pass");
        assertEquals("s3cret-pass", repository.proxyPassword());
        assertTrue(repository.read().getNetwork().getProxyPasswordSet());
        for (String value : store.snapshot().values()) assertFalse(value.contains("s3cret-pass"));
        String json = repository.exportToJson();
        assertFalse(json.contains("s3cret-pass"));
        assertFalse(json.contains("alice"));
    }

    @Test public void exportThenImportReproducesNonSensitiveSettings() {
        InMemoryKeyValueStore source = new InMemoryKeyValueStore();
        SettingsRepository sourceRepository = repo(source);
        sourceRepository.update(settings -> settings
                .withDownload(settings.getDownload().withVideoQuality(VideoQuality.P720))
                .withBehavior(settings.getBehavior().withMaxSimultaneousDownloads(4))
                .withAppearance(settings.getAppearance().withTheme(AppTheme.LIGHT).withReduceAnimations(true)));
        InMemoryKeyValueStore target = new InMemoryKeyValueStore();
        Object result = repo(target).importFromJson(sourceRepository.exportToJson());
        assertTrue(result instanceof SettingsRepository.ImportResult.Success);
        AppSettings imported = repo(target).read();
        assertEquals(VideoQuality.P720, imported.getDownload().getVideoQuality());
        assertEquals(4, imported.getBehavior().getMaxSimultaneousDownloads());
        assertTrue(imported.getAppearance().getReduceAnimations());
    }

    @Test public void importIgnoresUnknownKeysAndRejectsMalformedFiles() {
        SettingsRepository repository = repo(new InMemoryKeyValueStore());
        assertTrue(repository.importFromJson("{\"appearance.theme\": \"dark\", \"some.future.key\": \"value\"}")
                instanceof SettingsRepository.ImportResult.Success);
        assertEquals(AppTheme.DARK, repository.read().getAppearance().getTheme());
        assertTrue(repository.importFromJson("garbage, not json") instanceof SettingsRepository.ImportResult.Failure);
    }

    @Test public void importKeepsTheProxyUsernameThatExportsLeaveOut() {
        SettingsRepository repository = repo(new InMemoryKeyValueStore());
        repository.update(settings -> settings.withNetwork(settings.getNetwork().withProxyUsername("alice")));
        repository.importFromJson(repository.exportToJson());
        assertEquals("alice", repository.read().getNetwork().getProxyUsername());
    }

    @Test public void importingAnotherProxyDoesNotSendItTheSavedCredentials() {
        SettingsRepository repository = repo(new InMemoryKeyValueStore());
        repository.update(settings -> settings.withNetwork(settings.getNetwork()
                .withProxyType(ProxyType.HTTP).withProxyHost("mine.example").withProxyPort(8080)
                .withProxyUsername("alice")));
        repository.setProxyPassword("s3cret-pass");
        String mine = repository.exportToJson();
        repository.importFromJson(mine);
        assertEquals("alice", repository.read().getNetwork().getProxyUsername());
        assertEquals("s3cret-pass", repository.proxyPassword());

        repository.importFromJson(mine.replace("mine.example", "other.example"));
        NetworkSettings network = repository.read().getNetwork();
        assertEquals("other.example", network.getProxyHost());
        assertEquals("", network.getProxyUsername());
        assertFalse(network.getProxyPasswordSet());
        assertTrue(repository.proxyPassword() == null || repository.proxyPassword().isEmpty());
    }

    @Test public void resetAlsoForgetsTheProxyPassword() {
        SettingsRepository repository = repo(new InMemoryKeyValueStore());
        repository.setProxyPassword("s3cret-pass");
        repository.resetAll();
        assertFalse(repository.read().getNetwork().getProxyPasswordSet());
        assertTrue(repository.proxyPassword() == null || repository.proxyPassword().isEmpty());
    }
}
