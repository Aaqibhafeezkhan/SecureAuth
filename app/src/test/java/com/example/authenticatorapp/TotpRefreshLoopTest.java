package com.example.authenticatorapp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public class TotpRefreshLoopTest {
    private static final class FakeScheduler implements TotpRefreshLoop.Scheduler {
        private final List<Runnable> pending = new ArrayList<>();
        private int postCount;
        private long lastDelayMillis;

        @Override
        public boolean postDelayed(Runnable callback, long delayMillis) {
            pending.add(callback);
            postCount++;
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

        int postCount() {
            return postCount;
        }

        long lastDelayMillis() {
            return lastDelayMillis;
        }

        Runnable nextCallback() {
            return pending.isEmpty() ? null : pending.get(0);
        }

        void runNext() {
            if (pending.isEmpty()) {
                throw new AssertionError("No refresh callback is pending.");
            }
            Runnable callback = pending.remove(0);
            callback.run();
        }
    }

    @Test
    public void repeatedStartAndRefreshKeepExactlyOnePendingCallback() {
        FakeScheduler scheduler = new FakeScheduler();
        int[] updates = {0};
        TotpRefreshLoop loop = new TotpRefreshLoop(scheduler, () -> updates[0]++);

        loop.start();
        assertEquals(1, scheduler.pendingCount());
        assertEquals(TotpRefreshLoop.REFRESH_INTERVAL_MS, scheduler.lastDelayMillis());

        loop.start();
        assertEquals(1, scheduler.pendingCount());

        scheduler.runNext();
        assertEquals(1, updates[0]);
        assertEquals(1, scheduler.pendingCount());

        scheduler.runNext();
        assertEquals(2, updates[0]);
        assertEquals(1, scheduler.pendingCount());
    }

    @Test
    public void immediateSaveRefreshDoesNotScheduleAnotherCallback() {
        FakeScheduler scheduler = new FakeScheduler();
        int[] updates = {0};
        TotpRefreshLoop loop = new TotpRefreshLoop(scheduler, () -> updates[0]++);

        loop.start();
        int postsBeforeSave = scheduler.postCount();
        loop.refreshNow();

        assertEquals(1, updates[0]);
        assertEquals(postsBeforeSave, scheduler.postCount());
        assertEquals(1, scheduler.pendingCount());
    }

    @Test
    public void stopRemovesCallbackAndRestartResumesOneLoop() {
        FakeScheduler scheduler = new FakeScheduler();
        int[] updates = {0};
        TotpRefreshLoop loop = new TotpRefreshLoop(scheduler, () -> updates[0]++);

        loop.start();
        Runnable staleCallback = scheduler.nextCallback();
        loop.stop();

        assertEquals(0, scheduler.pendingCount());
        assertFalse(staleCallback == null);
        staleCallback.run();
        assertEquals(0, updates[0]);
        assertEquals(0, scheduler.pendingCount());

        loop.start();
        assertEquals(1, scheduler.pendingCount());
        scheduler.runNext();
        assertEquals(1, updates[0]);
        assertEquals(1, scheduler.pendingCount());
        assertTrue(scheduler.lastDelayMillis() == 1000L);
    }
}
