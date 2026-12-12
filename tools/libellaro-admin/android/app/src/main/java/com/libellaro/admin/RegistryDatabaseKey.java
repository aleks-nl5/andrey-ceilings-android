package com.libellaro.admin;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.io.File;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.SecureRandom;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Same wrapping pattern as the client DatabaseKeyManager, with independent
 * Admin names. No password-derived database key; no plaintext key on disk.
 * The portable LBREGIS1 backup is the cross-installation recovery path.
 */
final class RegistryDatabaseKey {
    static final String NAME = "admin-registry-encrypted-test.db";
    private static final String LEGACY = "admin-registry-test.db";
    private static final String ALIAS = "libellaro_admin_registry_test_wrapping_v1";
    private static final String PREFS = "admin_registry_key_v1";
    private static final String WRAPPED = "wrapped_passphrase";
    private static final String KEYSTORE = "AndroidKeyStore";
    private RegistryDatabaseKey() {}

    static final class LegacyRegistry extends IllegalStateException {
        LegacyRegistry() { super("Legacy TEST registry requires explicit encrypted backup and restore"); }
    }

    private static boolean files(Context context, String name) {
        File file = context.getDatabasePath(name);
        return file.exists() || new File(file.getPath()+"-journal").exists()
                || new File(file.getPath()+"-wal").exists() || new File(file.getPath()+"-shm").exists();
    }

    static synchronized byte[] open(Context context) throws Exception {
        System.loadLibrary("sqlcipher");
        // Never open the old plaintext file using SQLCipher or silently
        // create a second empty registry beside existing records.
        if (files(context, LEGACY)) throw new LegacyRegistry();
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String existing = prefs.getString(WRAPPED, null);
        boolean hasFiles = files(context, NAME);
        KeyStore store = KeyStore.getInstance(KEYSTORE);
        store.load(null);
        SecretKey wrapping = (SecretKey) store.getKey(ALIAS, null);
        if (existing != null) {
            // Missing DB, key or malformed ciphertext is recovery-required.
            // Never replace a lost key or recreate an empty DB silently.
            if (!context.getDatabasePath(NAME).isFile() || wrapping == null || existing.length() != 80)
                throw new GeneralSecurityException("Registry recovery required");
            byte[] combined = Base64.decode(existing, Base64.NO_WRAP);
            if (combined.length != 60 || !Base64.encodeToString(combined, Base64.NO_WRAP).equals(existing))
                throw new GeneralSecurityException("Invalid wrapped registry key");
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, wrapping, new GCMParameterSpec(128, combined, 0, 12));
            byte[] result = cipher.doFinal(combined, 12, 48);
            if (result.length != 32) {
                Arrays.fill(result, (byte)0);
                throw new GeneralSecurityException("Invalid registry key");
            }
            return result;
        }
        if (hasFiles) throw new GeneralSecurityException("Existing registry key missing");
        if (wrapping == null) {
            KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE);
            generator.init(new KeyGenParameterSpec.Builder(ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setRandomizedEncryptionRequired(true).setKeySize(256).build());
            wrapping = generator.generateKey();
        }
        byte[] plain = new byte[32];
        new SecureRandom().nextBytes(plain);
        boolean success = false;
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, wrapping);
            byte[] iv = cipher.getIV();
            byte[] encrypted = cipher.doFinal(plain);
            if (iv.length != 12 || encrypted.length != 48)
                throw new GeneralSecurityException("Unexpected wrapping format");
            byte[] combined = new byte[60];
            System.arraycopy(iv, 0, combined, 0, 12);
            System.arraycopy(encrypted, 0, combined, 12, 48);
            if (!prefs.edit().putString(WRAPPED, Base64.encodeToString(combined, Base64.NO_WRAP)).commit())
                throw new GeneralSecurityException("Registry key persistence failed");
            // If interrupted between key commit and file creation, fail closed
            // on next launch. Explicit backup recovery, never silent reset.
            success = true;
            return plain;
        } finally {
            if (!success) Arrays.fill(plain, (byte)0);
        }
    }
}
