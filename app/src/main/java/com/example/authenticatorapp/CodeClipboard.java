package com.example.authenticatorapp;

/**
 * Copies the current TOTP code and clears it from the clipboard when it expires.
 *
 * <p>The clipboard and scheduler are injected so the expiry behaviour can be
 * tested without Android. The copied code is only ever held in memory here;
 * it is never logged or persisted.
 */
final class CodeClipboard {
    static final long CODE_PERIOD_MS = 30_000L;

    interface Clipboard {
        /** Returns the current clipboard text, or {@code null} if there is none. */
        String read();

        void write(String text);

        void clear();
    }

    private final Clipboard clipboard;
    private final TotpRefreshLoop.Scheduler scheduler;
    private String copiedCode;
    private Runnable pendingClear;

    CodeClipboard(Clipboard clipboard, TotpRefreshLoop.Scheduler scheduler) {
        if (clipboard == null || scheduler == null) {
            throw new IllegalArgumentException("Clipboard and scheduler are required.");
        }
        this.clipboard = clipboard;
        this.scheduler = scheduler;
    }

    static boolean isValidCode(String code) {
        if (code == null || code.length() != 6) {
            return false;
        }
        for (int i = 0; i < code.length(); i++) {
            if (!Character.isDigit(code.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    /** Milliseconds from {@code nowMillis} until the current 30s code window ends. */
    static long millisUntilExpiry(long nowMillis) {
        long intoWindow = Math.floorMod(nowMillis, CODE_PERIOD_MS);
        return CODE_PERIOD_MS - intoWindow;
    }

    /**
     * Copies {@code code} and schedules its removal at the end of its window.
     *
     * @return {@code false} without touching the clipboard if the code is not a
     *     six-digit TOTP value or the clipboard write fails.
     */
    boolean copy(String code, long nowMillis) {
        if (!isValidCode(code)) {
            return false;
        }
        try {
            clipboard.write(code);
        } catch (RuntimeException e) {
            return false;
        }
        cancelPendingClear();
        copiedCode = code;
        final String codeToClear = code;
        pendingClear = () -> {
            pendingClear = null;
            clearIfStillOurs(codeToClear);
        };
        if (!scheduler.postDelayed(pendingClear, millisUntilExpiry(nowMillis))) {
            pendingClear = null;
        }
        return true;
    }

    /** Clears the clipboard now, but only if it still holds the code we copied. */
    void clearIfOurs() {
        cancelPendingClear();
        if (copiedCode != null) {
            clearIfStillOurs(copiedCode);
        }
    }

    /**
     * Activity teardown: the scheduled expiry may never run once the
     * activity (and its handler callbacks) are gone, so clear our clip
     * safely now instead of dropping the pending clear. Newer clipboard
     * content is left untouched, as with expiry.
     */
    void teardown() {
        clearIfOurs();
    }

    private void clearIfStillOurs(String code) {
        try {
            // Never overwrite clipboard content the user copied after our code.
            if (code.equals(clipboard.read())) {
                clipboard.clear();
            }
        } catch (RuntimeException e) {
            // Clipboard unavailable; there is nothing safe left to do.
        } finally {
            if (code.equals(copiedCode)) {
                copiedCode = null;
            }
        }
    }

    private void cancelPendingClear() {
        if (pendingClear != null) {
            scheduler.removeCallbacks(pendingClear);
            pendingClear = null;
        }
    }
}
