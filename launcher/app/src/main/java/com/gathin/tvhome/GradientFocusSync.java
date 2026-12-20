package com.gathin.tvhome;

/**
 * The single-source focus rule shared by the dot gradient, the dock focus rim, the indicator dots
 * and the arc apex glow: every one of them reads the primary of the same extracted pair. Kept free
 * of Android imports so the rule can be pinned by a JVM test.
 */
final class GradientFocusSync {
    private GradientFocusSync() { }

    static int focusColor(AppGradientPair pair) {
        return pair.primary | 0xFF000000;
    }

    /** Derive a calm pair from a legacy single accent (used only before the first extraction). */
    static AppGradientPair pairFor(int color) {
        return new AppGradientPair(color, DynamicColors.shiftHue(color, 48f));
    }
}
