package com.gathin.tvhome;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** The arc's transform maths and its one-source focus-colour rule. */
public class ArcFocusSyncTest {
    @Test public void apexIsLargestSharpestAndHighest() {
        ArcCarouselMath.Transform apex = ArcCarouselMath.compute(0f, 260f, 27f);
        ArcCarouselMath.Transform near = ArcCarouselMath.compute(1f, 260f, 27f);
        ArcCarouselMath.Transform far = ArcCarouselMath.compute(2f, 260f, 27f);
        assertEquals(1f, apex.scale, 1e-4f);
        assertEquals(1f, apex.alpha, 1e-4f);
        assertTrue(apex.scale > near.scale && near.scale > far.scale);
        assertTrue(apex.alpha > near.alpha && near.alpha > far.alpha);
        assertTrue(apex.zIndex > near.zIndex && near.zIndex > far.zIndex);
        assertTrue(near.offsetY > 0f && far.offsetY > near.offsetY);
    }

    @Test public void everyFocusSurfaceReadsTheSamePrimary() {
        AppGradientPair pair = new AppGradientPair(0xFF00D2A0, 0xFF2B7BFF);
        assertEquals(pair.primary, GradientFocusSync.focusColor(pair));
        assertEquals(pair.primary | 0xFF000000, GradientFocusSync.focusColor(pair));

        AppGradientPair derived = GradientFocusSync.pairFor(0xFF3B82F6);
        assertEquals(0xFF3B82F6, derived.primary);
        float[] p = new float[3];
        float[] s = new float[3];
        DynamicColors.rgbToHsl(derived.primary, p);
        DynamicColors.rgbToHsl(derived.secondary, s);
        float gap = Math.abs(p[0] * 360f - s[0] * 360f);
        assertEquals(48f, Math.min(gap, 360f - gap), 1f);
    }
}
