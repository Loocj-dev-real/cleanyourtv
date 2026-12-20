package com.gathin.tvhome;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class DynamicColorsTest {
    @Test public void hslRoundTripMatchesKnownColours() {
        float[] hsl = new float[3];
        DynamicColors.rgbToHsl(0xFFFF0000, hsl);
        assertEquals(0f, hsl[0], 1e-5f);
        assertEquals(1f, hsl[1], 1e-5f);
        assertEquals(0.5f, hsl[2], 1e-5f);
        DynamicColors.rgbToHsl(0xFF00FF00, hsl);
        assertEquals(1f / 3f, hsl[0], 1e-4f);
        DynamicColors.rgbToHsl(0xFF0000FF, hsl);
        assertEquals(2f / 3f, hsl[0], 1e-4f);
        DynamicColors.rgbToHsl(0xFFFFFFFF, hsl);
        assertEquals(0f, hsl[1], 1e-5f);
        assertEquals(1f, hsl[2], 1e-5f);
        assertEquals(0xFF00FF00, 0xFF000000 | DynamicColors.hslToRgb(1f / 3f, 1f, 0.5f));
    }

    @Test public void neutralOrTransparentArtworkFallsBack() {
        int fallback = 0xFF123456;
        assertEquals(fallback, DynamicColors.pickAccentFromPixels(null, 0, fallback));
        assertEquals(fallback, DynamicColors.pickAccentFromPixels(new int[16], 16, fallback));
        int[] gray = new int[64];
        for (int i = 0; i < gray.length; i++) gray[i] = 0xFF808080;
        assertEquals(fallback, DynamicColors.pickAccentFromPixels(gray, gray.length, fallback));
        int[] white = new int[64];
        for (int i = 0; i < white.length; i++) white[i] = 0xFFFFFFFF;
        assertEquals(fallback, DynamicColors.pickAccentFromPixels(white, white.length, fallback));
        int[] transparent = new int[64];
        for (int i = 0; i < transparent.length; i++) transparent[i] = 0x00FF0000;
        assertEquals(fallback, DynamicColors.pickAccentFromPixels(transparent, transparent.length, fallback));
    }

    @Test public void saturatedArtworkKeepsItsHueWithOledSafeSaturationAndLightness() {
        int[] pixels = new int[64];
        for (int i = 0; i < pixels.length; i++) pixels[i] = 0xFFFFF000;   // bright yellow logo
        int picked = DynamicColors.pickAccentFromPixels(pixels, pixels.length, 0xFFE84A5F);
        assertEquals(0xFF, picked >>> 24);
        float[] hsl = new float[3];
        DynamicColors.rgbToHsl(picked, hsl);
        assertTrue("hue stays yellow", hsl[0] > 0.10f && hsl[0] < 0.22f);
        assertTrue("saturation clamped", hsl[1] >= 0.62f - 0.02f && hsl[1] <= 0.94f + 0.02f);
        assertTrue("lightness clamped", hsl[2] >= 0.31f && hsl[2] <= 0.56f + 0.01f);
        assertTrue("anti-washout luminance", DynamicColors.relativeLuminance(picked) <= 0.36);
    }

    @Test public void normalizeClampsSaturationAndStepsLightnessDownForBrightHues() {
        int yellow = DynamicColors.normalizeForOled(0xFFFFFF00);
        float[] hsl = new float[3];
        DynamicColors.rgbToHsl(yellow, hsl);
        assertEquals(0.94f, hsl[1], 0.02f);
        assertEquals(0.32f, hsl[2], 0.02f);
        assertTrue(DynamicColors.relativeLuminance(yellow) <= 0.36);

        int red = DynamicColors.normalizeForOled(0xFFFF0000);
        DynamicColors.rgbToHsl(red, hsl);
        assertEquals(0.94f, hsl[1], 0.02f);
        assertTrue(DynamicColors.relativeLuminance(red) <= 0.36);
    }

    @Test public void normalizeUsesThePromptSaturationFloorOfSixtyFour() {
        int muted = DynamicColors.normalizeForOled(0xFF8899AA);
        float[] hsl = new float[3];
        DynamicColors.rgbToHsl(muted, hsl);
        assertEquals(0.64f, hsl[1], 0.02f);
    }

    @Test public void softenTowardSilverKeepsHueButCalmsSaturationAndBrightens() {
        int[] samples = {0xFFFFF000, 0xFFFF0000, 0xFF1E90FF, 0xFFE84A5F};
        for (int sample : samples) {
            int soft = DynamicColors.softenTowardSilver(sample);
            assertEquals(0xFF, soft >>> 24);
            float[] original = new float[3];
            float[] hsl = new float[3];
            DynamicColors.rgbToHsl(sample, original);
            DynamicColors.rgbToHsl(soft, hsl);
            assertEquals("hue kept", original[0], hsl[0], 0.01f);
            assertTrue("softened saturation", hsl[1] <= 0.50f + 0.01f && hsl[1] > 0.05f);
            assertTrue("softened lightness", hsl[2] >= 0.52f - 0.01f && hsl[2] <= 0.72f + 0.01f);
            assertTrue("brighter than raw", hsl[2] >= original[2] - 0.01f);
        }
        int white = DynamicColors.softenTowardSilver(0xFFFFFFFF);
        float[] hsl = new float[3];
        DynamicColors.rgbToHsl(white, hsl);
        assertEquals(0f, hsl[1], 1e-4f);
        assertTrue(hsl[2] >= 0.52f);
    }

    @Test public void relativeLuminanceIsLinearizedSrgb() {
        assertEquals(0.0, DynamicColors.relativeLuminance(0xFF000000), 1e-9);
        assertEquals(1.0, DynamicColors.relativeLuminance(0xFFFFFFFF), 1e-6);
        assertEquals(0.2126, DynamicColors.relativeLuminance(0xFFFF0000), 1e-3);
        assertEquals(0.7152, DynamicColors.relativeLuminance(0xFF00FF00), 1e-3);
        assertEquals(0.0722, DynamicColors.relativeLuminance(0xFF0000FF), 1e-3);
    }
}
