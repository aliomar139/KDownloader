package com.kira.kdownloader.settings.store;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import android.util.Log;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Encrypts values with a key that never leaves the Android Keystore. */
public final class KeystoreSecureStore implements SecureStore {
    private static final String TAG = "KeystoreSecureStore";
    private static final String DEFAULT_FILE = "keystore_secrets";
    private static final String KEYSTORE = "AndroidKeyStore";
    private static final String KEY_ALIAS = "kdownloader_secrets";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;

    private final SharedPreferences preferences;

    public KeystoreSecureStore(Context context) { this(context, DEFAULT_FILE); }

    KeystoreSecureStore(Context context, String fileName) {
        preferences = context.getApplicationContext().getSharedPreferences(fileName, Context.MODE_PRIVATE);
    }

    @Override public void put(String key, String value) {
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, secretKey());
            // Ties the value to its name, so stored values cannot be swapped.
            cipher.updateAAD(key.getBytes(StandardCharsets.UTF_8));
            byte[] encrypted = cipher.doFinal(value.getBytes(StandardCharsets.UTF_8));
            // The Keystore picks a new random IV every time. It is not secret, so it goes in front.
            byte[] stored = Arrays.copyOf(cipher.getIV(), IV_BYTES + encrypted.length);
            System.arraycopy(encrypted, 0, stored, IV_BYTES, encrypted.length);
            preferences.edit().putString(key, Base64.encodeToString(stored, Base64.NO_WRAP)).apply();
        } catch (GeneralSecurityException | IOException | RuntimeException error) {
            Log.w(TAG, "Could not store secret", error);
        }
    }

    /** Returns null when nothing is stored, or when it can no longer be decrypted. */
    @Override public String get(String key) {
        String encoded = preferences.getString(key, null);
        if (encoded == null) return null;
        try {
            byte[] stored = Base64.decode(encoded, Base64.NO_WRAP);
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, secretKey(), new GCMParameterSpec(TAG_BITS, stored, 0, IV_BYTES));
            cipher.updateAAD(key.getBytes(StandardCharsets.UTF_8));
            return new String(cipher.doFinal(stored, IV_BYTES, stored.length - IV_BYTES), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IOException | RuntimeException error) {
            Log.w(TAG, "Could not read secret", error);
            return null;
        }
    }

    @Override public boolean contains(String key) { return preferences.contains(key); }

    @Override public void remove(String key) { preferences.edit().remove(key).apply(); }

    private static synchronized SecretKey secretKey() throws GeneralSecurityException, IOException {
        KeyStore keyStore = KeyStore.getInstance(KEYSTORE);
        keyStore.load(null);
        SecretKey existing = (SecretKey) keyStore.getKey(KEY_ALIAS, null);
        if (existing != null) return existing;

        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE);
        generator.init(new KeyGenParameterSpec.Builder(KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setKeySize(256)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build());
        return generator.generateKey();
    }
}
