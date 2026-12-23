package com.kira.kdownloader.settings.store;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;

@RunWith(AndroidJUnit4.class)
public class KeystoreSecureStoreTest {
    // Its own file, so a password saved in the installed app is left alone.
    private static final String FILE = "keystore_secrets_test";
    private Context context;
    private SharedPreferences raw;
    private KeystoreSecureStore store;

    @Before public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        raw = context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
        store = new KeystoreSecureStore(context, FILE);
    }

    @After public void tearDown() {
        // Waits for pending writes, which would otherwise bring the file back.
        raw.edit().clear().commit();
        context.deleteSharedPreferences(FILE);
    }

    @Test public void readsBackWhatItStored() {
        store.put("password", "p\u00e4ss w\u00f6rd \u2713");
        assertEquals("p\u00e4ss w\u00f6rd \u2713", new KeystoreSecureStore(context, FILE).get("password"));
    }

    @Test public void neverWritesTheSameOrThePlainText() {
        store.put("password", "secret");
        String first = raw.getString("password", "");
        store.put("password", "secret");
        assertFalse(first.contains("secret"));
        assertNotEquals(first, raw.getString("password", ""));
    }

    @Test public void rejectsDamagedAndSwappedValues() {
        store.put("password", "secret");
        String value = raw.getString("password", "");
        raw.edit().putString("other", value).putString("password", "AAAA").commit();
        assertNull(store.get("other"));
        assertNull(store.get("password"));
    }

    @Test public void forgetsARemovedValue() {
        store.put("password", "secret");
        store.remove("password");
        assertNull(store.get("password"));
        assertFalse(store.contains("password"));
    }
}
