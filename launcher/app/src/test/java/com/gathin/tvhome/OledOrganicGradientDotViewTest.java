package com.gathin.tvhome;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** Pure-JVM checks of the organic dot field's constants, geometry and colour flow. */
public class OledOrganicGradientDotViewTest {
    private static final float EPS = 1e-4f;

    @Test public void gridAndDotGeometryMatchTheSpec() {
        assertEquals(36, OledOrganicMath.COLS);
        assertEquals(20, OledOrganicMath.ROWS);
        assertEquals(0.088f, OledOrganicMath.DOT_MIN_R_FACTOR, EPS);
        assertEquals(0.19f, OledOrganicMath.DOT_MAX_R_FACTOR, EPS);
        assertEquals(0.16f, OledOrganicMath.BASE_INTENSITY, EPS);
        assertEquals(0.03f, OledOrganicMath.SKIP_INTENSITY, EPS);
        assertEquals(0.30, OledOrganicMath.HOME_TIME_SCALE, 1e-9);
        assertEquals(0.032, OledOrganicMath.GRADIENT_ROTATION_RAD_PER_SEC, 1e-9);
        assertEquals(12, OledOrganicMath.FPS_HOME);
        assertEquals(8, OledOrganicMath.FPS_STANDBY);
        assertEquals(0.65f, OledOrganicMath.STANDBY_BRIGHTNESS, EPS);
        assertEquals(0.55f, OledOrganicMath.STANDBY_TIME_SCALE, EPS);
        assertEquals(0.36f, OledOrganicMath.SCRIM_END_FRACTION, EPS);
        assertEquals(4, OledOrganicMath.BLOB_COUNT);
        assertEquals(2, OledOrganicMath.HOLE_COUNT);
    }

    @Test public void timeIsClampedAndStandbyRunsSlower() {
        assertEquals(1d, OledOrganicMath.advanceSeconds(1d, 0L, 0L, true, 1d), 1e-9);
        assertEquals(1d, OledOrganicMath.advanceSeconds(1d, 1_000_000L, 1_000_000L, true, 1d), 1e-9);
        // a 50 ms frame advances by 0.05 s
        assertEquals(1.05, OledOrganicMath.advanceSeconds(1d, 1L, 50_000_001L, true, 1d), 1e-6);
        // a 500 ms stall is clamped to 0.08 s
        assertEquals(1.08, OledOrganicMath.advanceSeconds(1d, 1L, 500_000_001L, true, 1d), 1e-6);
        // standby's 0.55x scale
        assertEquals(1 + 0.08 * 0.55,
                OledOrganicMath.advanceSeconds(1d, 1L, 500_000_001L, true, 0.55), 1e-6);
        assertEquals(1d, OledOrganicMath.advanceSeconds(1d, 0L, 16_000_000L, false, 1d), 1e-9);
    }

    @Test public void fieldIsBoundedAndSkipsOLEDBlackDots() {
        OledOrganicMath.Frame frame = new OledOrganicMath.Frame();
        for (double t = 0; t <= 12d; t += 0.7) {
            OledOrganicMath.updateFrame(frame, t);
            int skipped = 0;
            for (int r = 0; r < OledOrganicMath.ROWS; r++) {
                float ny = (r + 0.5f) / OledOrganicMath.ROWS;
                for (int c = 0; c < OledOrganicMath.COLS; c++) {
                    float nx = (c + 0.5f) / OledOrganicMath.COLS;
                    float intensity = OledOrganicMath.intensity(nx, ny, frame);
                    assertTrue("intensity bounded: " + intensity, intensity >= 0f && intensity <= 1f);
                    float gPos = OledOrganicMath.gradientPosition(nx, ny, frame);
                    assertTrue("gradient bounded: " + gPos, gPos >= 0f && gPos <= 1f);
                    if (intensity <= OledOrganicMath.SKIP_INTENSITY) skipped++;
                }
            }
            assertTrue("a hole is carved at t=" + t, skipped > 0);
        }
    }

    @Test public void gradientAngleRotatesAtTheSpecifiedRate() {
        OledOrganicMath.Frame frame = new OledOrganicMath.Frame();
        OledOrganicMath.updateFrame(frame, 0d);
        assertEquals(1f, frame.gCos, EPS);
        assertEquals(0f, frame.gSin, EPS);
        OledOrganicMath.updateFrame(frame, 1d);
        assertEquals(Math.cos(0.032), frame.gCos, EPS);
        assertEquals(Math.sin(0.032), frame.gSin, 1e-3);
    }

    @Test public void dotsBatchIntoFixedGroups() {
        assertEquals(24, OledOrganicMath.GROUPS);
        assertEquals(0, OledOrganicMath.groupFor(0f, 0f));
        assertEquals(23, OledOrganicMath.groupFor(1f, 1f));
        assertEquals(15, OledOrganicMath.groupFor(0.5f, 0.5f));
    }
}
