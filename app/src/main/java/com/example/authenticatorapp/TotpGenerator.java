package com.example.authenticatorapp;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.util.Locale;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

public final class TotpGenerator {
    private static final String BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    private static final String INVALID_SECRET = "Secret must be valid Base32";
    public static final int DEFAULT_DIGITS = 6;
    public static final long DEFAULT_PERIOD_SECONDS = 30L;
    private static final int[] SUPPORTED_DIGITS = {6, 8};
    private static final long[] SUPPORTED_PERIOD_SECONDS = {15L, 30L, 60L};

    private TotpGenerator() {}

    /** Backward-compatible six-digit, 30-second HMAC-SHA1 generation. */
    public static String generate(String secret, long timestampMillis) throws Exception {
        return generate(secret, timestampMillis, DEFAULT_DIGITS, DEFAULT_PERIOD_SECONDS);
    }

    public static String generate(String secret, long timestampMillis, int digits, long periodSeconds) throws Exception {
        if (secret == null) {
            throw new IllegalArgumentException("Secret is required");
        }
        if (!isSupportedDigits(digits)) {
            throw new IllegalArgumentException("Code length must be 6 or 8 digits");
        }
        if (!isSupportedPeriodSeconds(periodSeconds)) {
            throw new IllegalArgumentException("Period must be 15, 30, or 60 seconds");
        }
        byte[] key = decodeBase32(secret);
        long counter = Math.floorDiv(timestampMillis, periodSeconds * 1000L);
        byte[] data = ByteBuffer.allocate(8).putLong(counter).array();
        Mac mac = Mac.getInstance("HmacSHA1");
        mac.init(new SecretKeySpec(key, "HmacSHA1"));
        byte[] hash = mac.doFinal(data);
        int offset = hash[hash.length - 1] & 0x0F;
        int binary = ((hash[offset] & 0x7F) << 24)
                | ((hash[offset + 1] & 0xFF) << 16)
                | ((hash[offset + 2] & 0xFF) << 8)
                | (hash[offset + 3] & 0xFF);
        int modulus = digits == 8 ? 100_000_000 : 1_000_000;
        return String.format(Locale.US, digits == 8 ? "%08d" : "%06d", binary % modulus);
    }

    public static boolean isSupportedDigits(int digits) {
        for (int supported : SUPPORTED_DIGITS) {
            if (supported == digits) return true;
        }
        return false;
    }

    public static boolean isSupportedPeriodSeconds(long periodSeconds) {
        for (long supported : SUPPORTED_PERIOD_SECONDS) {
            if (supported == periodSeconds) return true;
        }
        return false;
    }

    public static boolean isValidSecret(String value) {
        if (value == null) {
            return false;
        }
        try {
            return decodeBase32(value).length >= 10;
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private static byte[] decodeBase32(String value) {
        String normalized = normalize(value);
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("Secret is required");
        }

        int firstPadding = normalized.indexOf('=');
        String data = firstPadding < 0 ? normalized : normalized.substring(0, firstPadding);
        if (data.isEmpty()) {
            throw new IllegalArgumentException(INVALID_SECRET);
        }
        int paddingCount = 0;
        if (firstPadding >= 0) {
            for (int index = firstPadding; index < normalized.length(); index++) {
                if (normalized.charAt(index) != '=') {
                    // Padding is allowed only as a terminal suffix.
                    throw new IllegalArgumentException(INVALID_SECRET);
                }
            }
            paddingCount = normalized.length() - firstPadding;
        }

        // Unpadded Base32 data must end on a symbol boundary: only lengths
        // leaving 0, 2, 4, 5, or 7 symbols past a multiple of 8 encode bytes.
        int remainder = data.length() % 8;
        if (remainder == 1 || remainder == 3 || remainder == 6) {
            throw new IllegalArgumentException(INVALID_SECRET);
        }
        int requiredPadding = remainder == 0 ? 0 : 8 - remainder;
        if (paddingCount != 0 && paddingCount != requiredPadding) {
            throw new IllegalArgumentException(INVALID_SECRET);
        }

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        int buffer = 0;
        int bitsLeft = 0;
        for (int index = 0; index < data.length(); index++) {
            int symbolValue = BASE32_ALPHABET.indexOf(data.charAt(index));
            if (symbolValue < 0) {
                throw new IllegalArgumentException(INVALID_SECRET);
            }
            buffer = (buffer << 5) | symbolValue;
            bitsLeft += 5;
            if (bitsLeft >= 8) {
                output.write((buffer >> (bitsLeft - 8)) & 0xFF);
                bitsLeft -= 8;
            }
        }
        if (bitsLeft > 0) {
            int mask = (1 << bitsLeft) - 1;
            if ((buffer & mask) != 0) {
                throw new IllegalArgumentException("Secret must have zero Base32 trailing bits");
            }
        }
        return output.toByteArray();
    }

    private static String normalize(String value) {
        if (value == null) {
            throw new IllegalArgumentException("Secret is required");
        }
        StringBuilder normalized = new StringBuilder(value.length());
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            // Spaces and hyphens are ignored so grouped secrets can be pasted as
            // displayed by authenticator setup screens.
            if (character == '-' || Character.isWhitespace(character)) {
                continue;
            }
            normalized.append(character);
        }
        return normalized.toString().toUpperCase(Locale.US);
    }
}
