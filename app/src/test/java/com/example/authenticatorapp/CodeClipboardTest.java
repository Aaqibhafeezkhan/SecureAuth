package com.example.authenticatorapp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public class CodeClipboardTest {
    private static final class FakeClipboard implements CodeClipboard.Clipboard {
        private String text;
        private boolean failWrites;

        @Override
        public String read() {
            return text;
        }

        @Override
        public void write(String newText) {
            if (failWrites) {
                throw new IllegalStateException("clipboard unavailable");
            }
            text = newText;
        }

        @Override
        public void clear() {
            text = null;
        }
    }

    private static final class FakeScheduler implements TotpRefreshLoop.Scheduler {
        private final List<Runnable> pending = new ArrayList<>();
        private long lastDelayMillis = -1L;

        @Override
        public boolean postDelayed(Runnable callback, long delayMillis) {
            pending.add(callback);
            lastDelayMillis = delayMillis;
            return true;
        }

        @Override
        public void removeCallbacks(Runnable callback) {
            pending.removeIf(pendingCallback -> pendingCallback == callback);
        }

        int pendingCount() {
            return pending.size();
        }

        long lastDelayMillis() {
            return lastDelayMillis;
        }

        void runAll() {
            List<Runnable> due = new ArrayList<>(pending);
            pending.clear();
            for (Runnable callback : due) {
                callback.run();
            }
        }
    }

    @Test
    public void copyWritesOnlyTheCodeAndSchedulesClearAtWindowEnd() {
        FakeClipboard clipboard = new FakeClipboard();
        FakeScheduler scheduler = new FakeScheduler();
        CodeClipboard codeClipboard = new CodeClipboard(clipboard, scheduler);

        // 10s into a 30s window: the code expires in 20s.
        assertTrue(codeClipboard.copy("123456", 40_000L));

        assertEquals("123456", clipboard.read());
        assertEquals(1, scheduler.pendingCount());
        assertEquals(20_000L, scheduler.lastDelayMillis());
    }

    @Test
    public void expiryClearsClipboardStillHoldingOurCode() {
        FakeClipboard clipboard = new FakeClipboard();
        FakeScheduler scheduler = new FakeScheduler();
        CodeClipboard codeClipboard = new CodeClipboard(clipboard, scheduler);

        assertTrue(codeClipboard.copy("123456", 0L));
        scheduler.runAll();

        assertNull(clipboard.read());
    }

    @Test
    public void expiryKeepsNewerClipboardContent() {
        FakeClipboard clipboard = new FakeClipboard();
        FakeScheduler scheduler = new FakeScheduler();
        CodeClipboard codeClipboard = new CodeClipboard(clipboard, scheduler);

        assertTrue(codeClipboard.copy("123456", 0L));
        clipboard.write("something the user copied afterwards");
        scheduler.runAll();

        assertEquals("something the user copied afterwards", clipboard.read());
    }

    @Test
    public void invalidCodesAreRejectedWithoutTouchingClipboard() {
        FakeClipboard clipboard = new FakeClipboard();
        clipboard.write("keep me");
        FakeScheduler scheduler = new FakeScheduler();
        CodeClipboard codeClipboard = new CodeClipboard(clipboard, scheduler);

        assertFalse(codeClipboard.copy(null, 0L));
        assertFalse(codeClipboard.copy("------", 0L));
        assertFalse(codeClipboard.copy("12345", 0L));
        assertFalse(codeClipboard.copy("1234567", 0L));
        assertFalse(codeClipboard.copy("Invalid secret", 0L));

        assertEquals("keep me", clipboard.read());
        assertEquals(0, scheduler.pendingCount());
    }

    @Test
    public void acceptsEightDigitCodesAndExpiresThemAtConfiguredWindowEnd() {
        FakeClipboard clipboard = new FakeClipboard();
        FakeScheduler scheduler = new FakeScheduler();
        CodeClipboard codeClipboard = new CodeClipboard(clipboard, scheduler);

        assertTrue(codeClipboard.copy("12345678", 45_000L, 60L));
        assertEquals("12345678", clipboard.read());
        assertEquals(1, scheduler.pendingCount());
        assertEquals(15_000L, scheduler.lastDelayMillis());
        scheduler.runAll();
        assertNull(clipboard.read());
    }

    @Test
    public void rejectsUnsupportedPeriodAndKeepsSixDigitDefaultCompatibility() {
        FakeClipboard clipboard = new FakeClipboard();
        FakeScheduler scheduler = new FakeScheduler();
        CodeClipboard codeClipboard = new CodeClipboard(clipboard, scheduler);

        assertFalse(codeClipboard.copy("12345678", 0L, 45L));
        assertTrue(codeClipboard.copy("123456", 0L));
        assertEquals(CodeClipboard.CODE_PERIOD_MS, scheduler.lastDelayMillis());
        assertFalse(CodeClipboard.isValidCode("1234567"));
        assertFalse(CodeClipboard.isValidCode("123456789"));
    }

    @Test
    public void clipboardFailureIsReportedAndNothingIsScheduled() {
        FakeClipboard clipboard = new FakeClipboard();
        clipboard.failWrites = true;
        FakeScheduler scheduler = new FakeScheduler();
        CodeClipboard codeClipboard = new CodeClipboard(clipboard, scheduler);

        assertFalse(codeClipboard.copy("123456", 0L));
        assertEquals(0, scheduler.pendingCount());
    }

    @Test
    public void secondCopySupersedesTheFirstScheduledClear() {
        FakeClipboard clipboard = new FakeClipboard();
        FakeScheduler scheduler = new FakeScheduler();
        CodeClipboard codeClipboard = new CodeClipboard(clipboard, scheduler);

        assertTrue(codeClipboard.copy("111111", 0L));
        assertTrue(codeClipboard.copy("222222", 30_000L));

        assertEquals("222222", clipboard.read());
        assertEquals(1, scheduler.pendingCount());

        scheduler.runAll();
        assertNull(clipboard.read());
    }

    @Test
    public void clearIfOursRemovesOurCodeButNotReplacementContent() {
        FakeClipboard clipboard = new FakeClipboard();
        FakeScheduler scheduler = new FakeScheduler();
        CodeClipboard codeClipboard = new CodeClipboard(clipboard, scheduler);

        assertTrue(codeClipboard.copy("123456", 0L));
        codeClipboard.clearIfOurs();
        assertNull(clipboard.read());
        assertEquals(0, scheduler.pendingCount());

        assertTrue(codeClipboard.copy("654321", 0L));
        clipboard.write("replacement");
        codeClipboard.clearIfOurs();
        assertEquals("replacement", clipboard.read());
    }

    @Test
    public void teardownClearsOurCodeAndCancelsTheScheduledClear() {
        FakeClipboard clipboard = new FakeClipboard();
        FakeScheduler scheduler = new FakeScheduler();
        CodeClipboard codeClipboard = new CodeClipboard(clipboard, scheduler);

        assertTrue(codeClipboard.copy("123456", 0L));
        // Activity destroyed before the 30s window ends: the scheduled
        // expiry will never run, so teardown must clear the clip itself.
        codeClipboard.teardown();

        assertNull(clipboard.read());
        assertEquals(0, scheduler.pendingCount());
    }

    @Test
    public void teardownKeepsNewerClipboardContent() {
        FakeClipboard clipboard = new FakeClipboard();
        FakeScheduler scheduler = new FakeScheduler();
        CodeClipboard codeClipboard = new CodeClipboard(clipboard, scheduler);

        assertTrue(codeClipboard.copy("123456", 0L));
        clipboard.write("something the user copied afterwards");
        codeClipboard.teardown();

        assertEquals("something the user copied afterwards", clipboard.read());
        assertEquals(0, scheduler.pendingCount());
    }

    @Test
    public void millisUntilExpiryTracksTheThirtySecondWindow() {
        assertEquals(30_000L, CodeClipboard.millisUntilExpiry(0L));
        assertEquals(1L, CodeClipboard.millisUntilExpiry(29_999L));
        assertEquals(30_000L, CodeClipboard.millisUntilExpiry(30_000L));
        assertEquals(15_000L, CodeClipboard.millisUntilExpiry(45_000L));
    }
}
