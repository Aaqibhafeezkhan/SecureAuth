package com.example.authenticatorapp;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

public final class SecureStorage {
    private static final String KEYSTORE = "AndroidKeyStore";
    private static final String KEY_ALIAS = "secureauth_totp_key";
    private static final String PREFS = "secureauth_accounts";
    private static final String SECRET = "secret";
    private static final String ACCOUNT = "account";
    private static final String IV = "iv";
    private static final String DIGITS = "digits";
    private static final String PERIOD_SECONDS = "period_seconds";

    private SecureStorage() { }

    private static SecretKey getKey() throws Exception {
        KeyStore keyStore = KeyStore.getInstance(KEYSTORE);
        keyStore.load(null);
        if (keyStore.containsAlias(KEY_ALIAS)) {
            return ((KeyStore.SecretKeyEntry) keyStore.getEntry(KEY_ALIAS, null)).getSecretKey();
        }
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE);
        generator.init(new KeyGenParameterSpec.Builder(KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setKeySize(256)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build());
        return generator.generateKey();
    }

    public static void save(Context context, String account, String secret) throws Exception {
        save(context, account, secret, TotpGenerator.DEFAULT_DIGITS, TotpGenerator.DEFAULT_PERIOD_SECONDS);
    }

    public static void save(Context context, String account, String secret, int digits, long periodSeconds) throws Exception {
        if (!TotpGenerator.isSupportedDigits(digits)) {
            throw new IllegalArgumentException("Code length must be 6 or 8 digits");
        }
        if (!TotpGenerator.isSupportedPeriodSeconds(periodSeconds)) {
            throw new IllegalArgumentException("Period must be 15, 30, or 60 seconds");
        }
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, getKey());
        byte[] iv = cipher.getIV();
        byte[] encrypted = cipher.doFinal(secret.getBytes(StandardCharsets.UTF_8));
        boolean saved = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(SECRET, Base64.encodeToString(encrypted, Base64.NO_WRAP))
                .putString(ACCOUNT, account)
                .putString(IV, Base64.encodeToString(iv, Base64.NO_WRAP))
                .putInt(DIGITS, digits)
                .putLong(PERIOD_SECONDS, periodSeconds)
                .commit();
        if (!saved) {
            throw new IllegalStateException("Could not persist encrypted account");
        }
    }

    public static String loadSecret(Context context) throws Exception {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String encrypted = prefs.getString(SECRET, null);
        String ivEncoded = prefs.getString(IV, null);
        if (encrypted == null || ivEncoded == null) return null;
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, getKey(), new GCMParameterSpec(128, Base64.decode(ivEncoded, Base64.NO_WRAP)));
        return new String(cipher.doFinal(Base64.decode(encrypted, Base64.NO_WRAP)), StandardCharsets.UTF_8);
    }

    public static String loadAccount(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(ACCOUNT, "");
    }

    public static int loadDigits(Context context) {
        SharedPreferences preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        try {
            int digits = preferences.getInt(DIGITS, TotpGenerator.DEFAULT_DIGITS);
            return TotpGenerator.isSupportedDigits(digits) ? digits : TotpGenerator.DEFAULT_DIGITS;
        } catch (ClassCastException exception) {
            return TotpGenerator.DEFAULT_DIGITS;
        }
    }

    public static long loadPeriodSeconds(Context context) {
        SharedPreferences preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        try {
            long period = preferences.getLong(PERIOD_SECONDS, TotpGenerator.DEFAULT_PERIOD_SECONDS);
            return TotpGenerator.isSupportedPeriodSeconds(period) ? period : TotpGenerator.DEFAULT_PERIOD_SECONDS;
        } catch (ClassCastException exception) {
            return TotpGenerator.DEFAULT_PERIOD_SECONDS;
        }
    }

    public static void clear(Context context) throws Exception {
        boolean cleared = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().commit();
        if (!cleared) {
            throw new IllegalStateException("Could not clear encrypted account data");
        }
        KeyStore keyStore = KeyStore.getInstance(KEYSTORE);
        keyStore.load(null);
        if (keyStore.containsAlias(KEY_ALIAS)) {
            keyStore.deleteEntry(KEY_ALIAS);
        }
    }
}
