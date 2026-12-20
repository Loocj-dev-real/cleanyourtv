package com.gathin.tvhome;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

/** Pure-JVM checks for the gradient-pair extraction maths (no Android runtime needed). */
public class AppGradientPairTest {
    private static final float EPS = 1e-3f;

    private static int[] solid(int argb, int count) {
        int[] px = new int[count];
        for (int i = 0; i < count; i++) px[i] = argb;
        return px;
    }

    private static float hueDegrees(int color) {
        float[] hsl = new float[3];
        DynamicColors.rgbToHsl(color, hsl);
        return hsl[0] * 360f;
    }

    private static void assertOledSafe(int color) {
        float[] hsl = new float[3];
        DynamicColors.rgbToHsl(color, hsl);
        assertEquals(0xFF, color >>> 24);
        assertTrue("saturation >= 0.64, was " + hsl[1], hsl[1] >= 0.64f - 0.02f);
        assertTrue("saturation <= 0.94, was " + hsl[1], hsl[1] <= 0.94f + 0.02f);
        assertTrue("lightness <= 0.56, was " + hsl[2], hsl[2] <= 0.56f + 0.02f);
        assertTrue("luminance <= 0.36", DynamicColors.relativeLuminance(color) <= 0.36);
    }

    @Test public void twoHuesProduceADistinctGradientPair() {
        int[] px = new int[256];
        for (int i = 0; i < px.length; i++) px[i] = i < 128 ? 0xFF00D2A0 : 0xFF2B7BFF;
        AppGradientPair pair = DynamicColors.extractPairFromPixels(px, px.length, null);
        assertOledSafe(pair.primary);
        assertOledSafe(pair.secondary);
        float d = Math.abs(hueDegrees(pair.primary) - hueDegrees(pair.secondary));
        assertTrue("hues differ by at least 30 degrees, was " + d, Math.min(d, 360f - d) >= 30f - 1f);
    }

    @Test public void monochromeLogoShiftsHueByFortyEightDegrees() {
        int[] px = solid(0xFF3B82F6, 512);
        AppGradientPair pair = DynamicColors.extractPairFromPixels(px, px.length, null);
        assertOledSafe(pair.primary);
        assertOledSafe(pair.secondary);
        float d = Math.abs(hueDegrees(pair.primary) - hueDegrees(pair.secondary));
        float gap = Math.min(d, 360f - d);
        assertTrue("shifted by roughly 48 degrees, was " + gap, gap >= 44f && gap <= 52f);
        assertNotEquals(pair.primary, pair.secondary);
    }

    @Test public void neutralOrEmptyArtworkUsesTheFallback() {
        AppGradientPair fallback = new AppGradientPair(0xFF123456, 0xFF654321);
        assertEquals(fallback, DynamicColors.extractPairFromPixels(null, 0, fallback));
        assertEquals(fallback, DynamicColors.extractPairFromPixels(new int[32], 32, fallback));
        assertEquals(fallback, DynamicColors.extractPairFromPixels(solid(0xFFFFFFFF, 64), 64, fallback));
        assertEquals(fallback, DynamicColors.extractPairFromPixels(solid(0xFF808080, 64), 64, fallback));
        assertEquals(fallback, DynamicColors.extractPairFromPixels(solid(0xFF000000, 64), 64, fallback));
    }

    @Test public void shiftHueKeepsSaturationAndLightness() {
        float[] before = new float[3];
        float[] after = new float[3];
        DynamicColors.rgbToHsl(0xFF00D2A0, before);
        DynamicColors.rgbToHsl(DynamicColors.shiftHue(0xFF00D2A0, 48f), after);
        assertEquals(before[1], after[1], EPS);
        assertEquals(before[2], after[2], EPS);
        float delta = ((after[0] - before[0] + 1f) % 1f) * 360f;
        assertEquals(48f, delta, 1f);
    }

    @Test public void presetsWrapAroundAndAreDistinct() {
        assertEquals(5, OledGradientPresets.size());
        assertEquals(OledGradientPresets.CURATED[0], OledGradientPresets.get(5));
        assertEquals(OledGradientPresets.CURATED[4], OledGradientPresets.get(-1));
        for (AppGradientPair pair : OledGradientPresets.CURATED) {
            assertNotEquals(pair.primary, pair.secondary);
        }
    }
}
