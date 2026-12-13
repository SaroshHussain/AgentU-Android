package com.agentu.app.data.remote;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Encrypts the backend bearer with a key protected by Android Keystore. */
public final class RemoteSessionStorage {

    private static final String PREFERENCES = "agentu_remote_session";
    private static final String TOKEN = "encrypted_bearer";
    private static final String KEYSTORE = "AndroidKeyStore";
    private static final String KEY_ALIAS = "com.agentu.app.remote-session.v1";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int IV_BYTES = 12;

    private RemoteSessionStorage() {
    }

    public static void save(Context context, String token) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("A non-empty session token is required");
        }
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, key());
            byte[] encrypted = cipher.doFinal(token.getBytes(StandardCharsets.UTF_8));
            byte[] value = ByteBuffer.allocate(cipher.getIV().length + encrypted.length)
                    .put(cipher.getIV()).put(encrypted).array();
            if (!preferences(context).edit().putString(TOKEN, Base64.encodeToString(value, Base64.NO_WRAP)).commit()) {
                throw new IllegalStateException("Could not save the encrypted session");
            }
        } catch (GeneralSecurityException failure) {
            throw new IllegalStateException("Could not encrypt the backend session", failure);
        }
    }

    public static String load(Context context) {
        String encoded = preferences(context).getString(TOKEN, null);
        if (encoded == null) {
            return null;
        }
        try {
            byte[] value = Base64.decode(encoded, Base64.NO_WRAP);
            if (value.length <= IV_BYTES) {
                throw new GeneralSecurityException("Stored session data is incomplete");
            }
            ByteBuffer buffer = ByteBuffer.wrap(value);
            byte[] iv = new byte[IV_BYTES];
            buffer.get(iv);
            byte[] ciphertext = new byte[buffer.remaining()];
            buffer.get(ciphertext);
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, iv));
            String token = new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8);
            return token.isBlank() ? null : token;
        } catch (GeneralSecurityException | IllegalArgumentException failure) {
            throw new IllegalStateException("Could not decrypt the saved backend session", failure);
        }
    }

    public static void clear(Context context) {
        if (!preferences(context).edit().remove(TOKEN).commit()) {
            throw new IllegalStateException("Could not clear the saved backend session");
        }
        try {
            KeyStore store = KeyStore.getInstance(KEYSTORE);
            store.load(null);
            if (store.containsAlias(KEY_ALIAS)) {
                store.deleteEntry(KEY_ALIAS);
            }
        } catch (GeneralSecurityException | java.io.IOException failure) {
            throw new IllegalStateException("Could not remove the saved session key", failure);
        }
    }

    private static SecretKey key() throws GeneralSecurityException {
        KeyStore store = KeyStore.getInstance(KEYSTORE);
        try {
            store.load(null);
            if (store.containsAlias(KEY_ALIAS)) {
                return (SecretKey) store.getKey(KEY_ALIAS, null);
            }
            KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE);
            generator.init(new KeyGenParameterSpec.Builder(KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setRandomizedEncryptionRequired(true)
                    .build());
            return generator.generateKey();
        } catch (java.io.IOException failure) {
            throw new GeneralSecurityException("Could not access Android Keystore", failure);
        }
    }

    private static SharedPreferences preferences(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE);
    }
}
