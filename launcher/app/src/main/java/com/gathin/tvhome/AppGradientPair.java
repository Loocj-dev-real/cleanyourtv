package com.gathin.tvhome;

/**
 * A pair of OLED-safe colours extracted from an app's real banner or icon.
 *
 * {@code primary} drives the focused app's glow (arc apex, dock rim, indicator dots) and the first
 * end of the organic dot-matrix gradient; {@code secondary} is a distinct hue at least 30 degrees
 * away, or the same hue shifted +48 degrees for a monochrome logo. Both colours have already passed
 * {@link DynamicColors#normalizeForOled(int)}, so no caller has to soften them again.
 */
final class AppGradientPair {
    final int primary;
    final int secondary;

    AppGradientPair(int primary, int secondary) {
        this.primary = primary | 0xFF000000;
        this.secondary = secondary | 0xFF000000;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof AppGradientPair)) return false;
        AppGradientPair p = (AppGradientPair) other;
        return primary == p.primary && secondary == p.secondary;
    }

    @Override
    public int hashCode() {
        return 31 * primary + secondary;
    }

    @Override
    public String toString() {
        return "AppGradientPair(#" + Integer.toHexString(primary) + ", #"
                + Integer.toHexString(secondary) + ")";
    }
}
