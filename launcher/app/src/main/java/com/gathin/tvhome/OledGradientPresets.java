package com.gathin.tvhome;

/**
 * A small, curated set of gentle gradient pairs shared by the Home backdrop and the system
 * screensaver while an app has no artwork yet (or while the screensaver rotates its palette).
 * The colours are written as literal ARGB ints so this class stays free of Android imports and can
 * be checked in plain JVM tests.
 */
final class OledGradientPresets {
    private OledGradientPresets() { }

    static final AppGradientPair[] CURATED = {
            new AppGradientPair(0xFF00D2A0, 0xFF2B7BFF),
            new AppGradientPair(0xFF2ED573, 0xFFECCC68),
            new AppGradientPair(0xFFFF6B81, 0xFF706FD3),
            new AppGradientPair(0xFF00A8FF, 0xFF9C88FF),
            new AppGradientPair(0xFFFFA502, 0xFF1E90FF)
    };

    static AppGradientPair get(int index) {
        int n = CURATED.length;
        int i = index % n;
        if (i < 0) i += n;
        return CURATED[i];
    }

    static int size() {
        return CURATED.length;
    }

    /** Fallback used by the extractor before any real artwork has been read. */
    static AppGradientPair fallback() {
        return CURATED[0];
    }
}
