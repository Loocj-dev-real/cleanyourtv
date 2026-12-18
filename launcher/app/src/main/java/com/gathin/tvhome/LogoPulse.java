package com.gathin.tvhome;

/** Cheap breathing animation for the hero logo. Off by default, and never on under reduced motion. */
final class LogoPulse {
    private LogoPulse() { }

    static boolean enabled(boolean pulse, boolean reducedMotion) {
        return pulse && !reducedMotion;
    }

    static long durationMs() {
        return 1600L;
    }
}
