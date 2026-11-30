package org.telegram.friendsgram;

import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.AtomicFile;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

public final class SharedKeyStore {
    private static final String ALIAS = "friendsgram.shared.content.v1";
    private static final byte[] CONTEXT = ALIAS.getBytes(StandardCharsets.US_ASCII);
    private static final int IV_BYTES = 12;
    private static final int TAG_BYTES = 16;
    private static SharedContentCipher cached;

    private static AtomicFile file(Context context) {
        return new AtomicFile(new File(context.getNoBackupFilesDir(), ALIAS));
    }

    private static KeyStore loadKeyStore() throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        return store;
    }

    public static synchronized SharedContentCipher require(Context context) throws Exception {
        if (cached == null) {
            byte[] wrapped = file(context).readFully();
            SecretKey key = (SecretKey) loadKeyStore().getKey(ALIAS, null);
            if (key == null || wrapped.length != IV_BYTES + SharedContentCipher.KEY_BYTES + TAG_BYTES) {
                throw new GeneralSecurityException("Encryption Key storage is unavailable.");
            }
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BYTES * 8, wrapped, 0, IV_BYTES));
            cipher.updateAAD(CONTEXT);
            byte[] raw = cipher.doFinal(wrapped, IV_BYTES, wrapped.length - IV_BYTES);
            try {
                cached = new SharedContentCipher(raw);
            } finally {
                Arrays.fill(raw, (byte) 0);
            }
        }
        return cached;
    }

    public static boolean isConfigured(Context context) {
        try {
            require(context);
            return true;
        } catch (Exception unavailable) {
            return false;
        }
    }

    public static synchronized void save(Context context, String input) throws Exception {
        byte[] raw = SharedContentCipher.decodeKey(input);
        try {
            SharedContentCipher candidate = new SharedContentCipher(raw);
            KeyStore store = loadKeyStore();
            SecretKey key = (SecretKey) store.getKey(ALIAS, null);
            if (key == null) {
                KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
                generator.init(new KeyGenParameterSpec.Builder(ALIAS,
                        KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setKeySize(256).build());
                key = generator.generateKey();
            }
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key);
            cipher.updateAAD(CONTEXT);
            byte[] iv = cipher.getIV();
            if (iv.length != IV_BYTES) {
                throw new GeneralSecurityException("Unexpected Keystore nonce length.");
            }
            byte[] ciphertext = cipher.doFinal(raw);
            AtomicFile file = file(context);
            FileOutputStream output = file.startWrite();
            try {
                output.write(iv);
                output.write(ciphertext);
                output.getFD().sync();
                file.finishWrite(output);
            } catch (IOException failure) {
                file.failWrite(output);
                throw failure;
            }
            cached = candidate;
        } finally {
            Arrays.fill(raw, (byte) 0);
        }
    }
}
