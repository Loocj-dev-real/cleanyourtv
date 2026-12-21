package com.gathin.tvhome;

import org.junit.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** Pure-JVM checks for {@link StandbySpec} timeout normalization, duration, and pixel-shift bounds. */
public class StandbySpecTest {

    @Test
    public void constantsMatchSharedStandbyAndDreamContract() {
        assertArrayEquals(new int[]{0, 30, 60, 120, 300}, StandbySpec.TIMEOUT_CHOICES);
        assertEquals(60, StandbySpec.DEFAULT_TIMEOUT_SECONDS);
        assertEquals(600L, StandbySpec.FADE_MS);
        assertEquals(300L, StandbySpec.WAKE_MS);
        assertEquals(25_000L, StandbySpec.PALETTE_ROTATE_MS);
        assertEquals(60_000L, StandbySpec.CLOCK_SHIFT_MS);
        assertEquals(130, StandbySpec.SHIFT_X_MAX);
        assertEquals(70, StandbySpec.SHIFT_Y_MAX);
        assertEquals(600L, StandbySpec.BACK_HOLD_MS);
    }

    @Test
    public void normalizeTimeoutKeepsSupportedChoicesAndDefaultsInvalidValuesToSixty() {
        for (int choice : StandbySpec.TIMEOUT_CHOICES) {
            assertEquals(choice, StandbySpec.normalizeTimeout(choice));
        }

        int[] invalid = {
                -300, -60, -1, 1, 15, 29, 31, 45, 59, 61, 90, 119, 121, 180, 299, 301, 600,
                Integer.MIN_VALUE, Integer.MAX_VALUE
        };
        for (int value : invalid) {
            assertEquals("Expected default 60 for " + value,
                    StandbySpec.DEFAULT_TIMEOUT_SECONDS, StandbySpec.normalizeTimeout(value));
        }
    }

    @Test
    public void timeoutMillisConvertsNormalizedSecondsToMilliseconds() {
        assertEquals(0L, StandbySpec.timeoutMillis(0));
        assertEquals(30_000L, StandbySpec.timeoutMillis(30));
        assertEquals(60_000L, StandbySpec.timeoutMillis(60));
        assertEquals(120_000L, StandbySpec.timeoutMillis(120));
        assertEquals(300_000L, StandbySpec.timeoutMillis(300));

        assertEquals(60_000L, StandbySpec.timeoutMillis(-1));
        assertEquals(60_000L, StandbySpec.timeoutMillis(45));
        assertEquals(60_000L, StandbySpec.timeoutMillis(999));
    }

    @Test
    public void shiftAlwaysRemainsWithinInclusiveNegativeToPositiveMaxBounds() {
        int[] samples = {
                Integer.MIN_VALUE, Integer.MIN_VALUE + 1, -10_000, -261, -260, -131, -130, -1,
                0, 1, 70, 130, 131, 260, 261, 10_000, Integer.MAX_VALUE - 1, Integer.MAX_VALUE
        };
        int[] maxes = {0, 1, StandbySpec.SHIFT_Y_MAX, StandbySpec.SHIFT_X_MAX};
        for (int max : maxes) {
            for (int sample : samples) {
                int shifted = StandbySpec.shift(sample, max);
                assertTrue("shift(" + sample + ", " + max + ")=" + shifted + " < -" + max,
                        shifted >= -max);
                assertTrue("shift(" + sample + ", " + max + ")=" + shifted + " > " + max,
                        shifted <= max);
            }
        }
    }

    @Test
    public void shiftCoversEntireRangeAcrossConsecutiveIntegers() {
        int max = StandbySpec.SHIFT_Y_MAX;
        int span = 2 * max + 1;
        Set<Integer> seen = new HashSet<>();
        for (int i = -span; i < span; i++) {
            seen.add(StandbySpec.shift(i, max));
        }
        assertEquals(span, seen.size());
        assertTrue(seen.contains(-max));
        assertTrue(seen.contains(0));
        assertTrue(seen.contains(max));
    }

    @Test
    public void safeShiftNeverMovesChildOutsideParentMinusOverscanMargin() {
        int parentW = 1280, childW = 360, margin = 96;
        int maxAllowedX = (parentW - childW) / 2 - margin;
        int effectiveX = Math.min(StandbySpec.SHIFT_X_MAX, maxAllowedX);
        for (int i = -500; i <= 500; i += 7) {
            int sx = StandbySpec.safeShift(i, StandbySpec.SHIFT_X_MAX, parentW, childW, margin);
            assertTrue("sx=" + sx, Math.abs(sx) <= effectiveX);
        }

        // Narrow screen / wide clock text clamps strictly below SHIFT_X_MAX.
        int tightParent = 420, wideChild = 300, tightMargin = 40;
        for (int i = -100; i <= 100; i++) {
            int sx = StandbySpec.safeShift(i, StandbySpec.SHIFT_X_MAX, tightParent, wideChild, tightMargin);
            assertTrue("tight sx=" + sx, Math.abs(sx) <= 20);
        }

        // Unmeasured views or zero slack return 0 instead of pushing text off-screen.
        assertEquals(0, StandbySpec.safeShift(42, StandbySpec.SHIFT_X_MAX, 0, 200, 48));
        assertEquals(0, StandbySpec.safeShift(42, StandbySpec.SHIFT_X_MAX, 300, 320, 48));
        assertEquals(0, StandbySpec.safeShift(42, StandbySpec.SHIFT_X_MAX, 400, 320, 50));
    }
}
