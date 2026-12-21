package com.gathin.tvhome;

/**
 * Android-free specification of the Home standby controller, shared by the controller, the system
 * DreamService and the JVM tests. All timing and pixel-shift rules live here so they cannot drift
 * between the two screensavers.
 */
final class StandbySpec {
    private StandbySpec() { }

    /** Off, 30 s, 60 s, 2 min and 5 min - the five Launcher settings choices. */
    static final int[] TIMEOUT_CHOICES = {0, 30, 60, 120, 300};
    static final int DEFAULT_TIMEOUT_SECONDS = 60;

    static final long FADE_MS = 600L;
    static final long WAKE_MS = 300L;
    static final long PALETTE_ROTATE_MS = 25_000L;
    static final long CLOCK_SHIFT_MS = 60_000L;

    static final int SHIFT_X_MAX = 130;
    static final int SHIFT_Y_MAX = 70;
    static final int OVERSCAN_MARGIN_DP = 48;

    /** Backfilmed hold duration that triggers standby from Home. */
    static final long BACK_HOLD_MS = 600L;

    static int normalizeTimeout(int seconds) {
        for (int choice : TIMEOUT_CHOICES) {
            if (choice == seconds) return choice;
        }
        return DEFAULT_TIMEOUT_SECONDS;
    }

    static long timeoutMillis(int seconds) {
        return normalizeTimeout(seconds) * 1000L;
    }

    /** Map an arbitrary integer from a Random into [-max, max] without allocating. */
    static int shift(int randomInt, int max) {
        int span = 2 * max + 1;
        int v = randomInt % span;
        if (v < 0) v += span;
        return v - max;
    }

    /**
     * Map an arbitrary integer into a shift guaranteed to keep {@code childSize} inside
     * {@code parentSize} with at least {@code marginPx} clearance on each side.
     */
    static int safeShift(int randomInt, int maxPreferred, int parentSize, int childSize, int marginPx) {
        if (parentSize <= 0 || childSize <= 0 || maxPreferred <= 0) return 0;
        int available = (parentSize - childSize) / 2 - Math.max(0, marginPx);
        if (available <= 0) return 0;
        int bound = Math.min(maxPreferred, available);
        return shift(randomInt, bound);
    }
}
