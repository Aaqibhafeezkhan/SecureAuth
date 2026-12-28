package com.example.authenticatorapp;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.util.Locale;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

public final class TotpGenerator {
    private static final String BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    private static final String INVALID_SECRET = "Secret must be valid Base32";

    private TotpGenerator() {}

    public static String generate(String secret, long timestampMillis) throws Exception {
        if (secret == null) {
            throw new IllegalArgumentException("Secret is required");
        }
        byte[] key = decodeBase32(secret);
        long counter = timestampMillis / 1000L / 30L;
        byte[] data = ByteBuffer.allocate(8).putLong(counter).array();
        Mac mac = Mac.getInstance("HmacSHA1");
        mac.init(new SecretKeySpec(key, "HmacSHA1"));
        byte[] hash = mac.doFinal(data);
        int offset = hash[hash.length - 1] & 0x0F;
        int binary = ((hash[offset] & 0x7F) << 24)
                | ((hash[offset + 1] & 0xFF) << 16)
                | ((hash[offset + 2] & 0xFF) << 8)
                | (hash[offset + 3] & 0xFF);
        return String.format(java.util.Locale.US, "%06d", binary % 1_000_000);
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
