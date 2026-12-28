package com.example.authenticatorapp;

/**
 * Owns the single TOTP display-refresh callback for an activity lifecycle.
 *
 * The scheduler is injected so the callback lifecycle can be tested without
 * depending on Android's main looper.
 */
final class TotpRefreshLoop {
    static final long REFRESH_INTERVAL_MS = 1000L;

    interface Scheduler {
        boolean postDelayed(Runnable callback, long delayMillis);
        void removeCallbacks(Runnable callback);
    }

    private final Scheduler scheduler;
    private final Runnable update;
    private boolean started;

    private final Runnable callback = new Runnable() {
        @Override
        public void run() {
            if (!started) {
                return;
            }
            update.run();
            if (started && !scheduler.postDelayed(this, REFRESH_INTERVAL_MS)) {
                started = false;
            }
        }
    };

    TotpRefreshLoop(Scheduler scheduler, Runnable update) {
        if (scheduler == null || update == null) {
            throw new IllegalArgumentException("Scheduler and update callback are required.");
        }
        this.scheduler = scheduler;
        this.update = update;
    }

    void start() {
        stop();
        started = true;
        if (!scheduler.postDelayed(callback, REFRESH_INTERVAL_MS)) {
            started = false;
        }
    }

    void stop() {
        started = false;
        scheduler.removeCallbacks(callback);
    }

    /**
     * Updates the displayed code now without creating or altering the refresh loop.
     */
    void refreshNow() {
        update.run();
    }
}
