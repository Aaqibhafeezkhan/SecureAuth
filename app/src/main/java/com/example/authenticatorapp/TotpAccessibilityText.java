package com.example.authenticatorapp;

/**
 * Builds the text TalkBack reads for the TOTP code and its remaining validity.
 * Kept free of Android types so it can be covered by JVM unit tests.
 */
final class TotpAccessibilityText {
    private TotpAccessibilityText() {
    }

    /**
     * Reads the code digit by digit as one value, so leading zeros are
     * preserved instead of the code being spoken as a single number.
     */
    static String codeDescription(String code) {
        if (code == null || code.isEmpty() || !isAllDigits(code)) {
            return "No authenticator code available";
        }
        StringBuilder description = new StringBuilder("Authenticator code");
        for (int i = 0; i < code.length(); i++) {
            description.append(' ').append(code.charAt(i));
        }
        return description.toString();
    }

    static String remainingDescription(long remainingSeconds) {
        if (remainingSeconds <= 0) {
            return "Code is refreshing";
        }
        return "Code refreshes in " + remainingSeconds
                + (remainingSeconds == 1 ? " second" : " seconds");
    }

    /**
     * A new code is announced only when it actually changes at a time-step
     * boundary, never on every one-second timer tick and not for the first
     * code shown after launch (TalkBack can read that one on focus).
     */
    static boolean shouldAnnounceNewCode(String previousCode, String newCode) {
        return previousCode != null && newCode != null && isAllDigits(newCode)
                && !previousCode.equals(newCode);
    }

    private static boolean isAllDigits(String value) {
        for (int i = 0; i < value.length(); i++) {
            if (!Character.isDigit(value.charAt(i))) {
                return false;
            }
        }
        return true;
    }
}
