package com.gathin.tvhome;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** Pure-JVM checks for {@link OledOrganicMath} grid dimensions, clamping, holes, and standby scaling. */
public class OledOrganicMathTest {
    private static final float EPS = 1e-5f;

    @Test
    public void gridDimensionsAndRadiusOrderMatchSpec() {
        assertEquals(36, OledOrganicMath.COLS);
        assertEquals(20, OledOrganicMath.ROWS);
        assertEquals(36 * 20, OledOrganicMath.COLS * OledOrganicMath.ROWS);
        assertEquals(12, OledOrganicMath.FPS_HOME);
        assertEquals(8, OledOrganicMath.FPS_STANDBY);
        assertTrue(OledOrganicMath.HOME_TIME_SCALE > 0d && OledOrganicMath.HOME_TIME_SCALE < 0.5d);
        assertTrue(OledOrganicMath.DOT_MIN_R_FACTOR > 0f);
        assertTrue(OledOrganicMath.DOT_MAX_R_FACTOR > OledOrganicMath.DOT_MIN_R_FACTOR);
        assertTrue(OledOrganicMath.SKIP_INTENSITY > 0f);
        assertTrue(OledOrganicMath.SKIP_INTENSITY < OledOrganicMath.BASE_INTENSITY);
    }

    @Test
    public void clampAndSmoothstepAreBoundedAndMonotonic() {
        assertEquals(0.2f, OledOrganicMath.clamp(-1f, 0.2f, 0.8f), EPS);
        assertEquals(0.5f, OledOrganicMath.clamp(0.5f, 0.2f, 0.8f), EPS);
        assertEquals(0.8f, OledOrganicMath.clamp(2f, 0.2f, 0.8f), EPS);

        assertEquals(0f, OledOrganicMath.smoothstep(-0.5f), EPS);
        assertEquals(0f, OledOrganicMath.smoothstep(0f), EPS);
        assertEquals(0.5f, OledOrganicMath.smoothstep(0.5f), EPS);
        assertEquals(1f, OledOrganicMath.smoothstep(1f), EPS);
        assertEquals(1f, OledOrganicMath.smoothstep(1.5f), EPS);

        float prev = 0f;
        for (int i = 0; i <= 20; i++) {
            float cur = OledOrganicMath.smoothstep(i / 20f);
            assertTrue(cur >= prev);
            prev = cur;
        }
    }

    @Test
    public void advanceSecondsGuardsClockSkewAndScalesStandbyTime() {
        // Backward timestamp delta must not rewind accumulated animation time.
        assertEquals(5.0, OledOrganicMath.advanceSeconds(5.0, 100_000_000L, 50_000_000L, true, 1.0), 1e-9);
        assertEquals(5.0, OledOrganicMath.advanceSeconds(5.0, -1L, 50_000_000L, true, 1.0), 1e-9);
        assertEquals(5.0, OledOrganicMath.advanceSeconds(5.0, 10_000_000L, 30_000_000L, false, 1.0), 1e-9);

        double homeTime = 0.0;
        double standbyTime = 0.0;
        for (int i = 0; i < 10; i++) {
            long from = 1_000_000L + i * 40_000_000L;
            long to = from + 40_000_000L; // 40 ms (< MAX_FRAME_SECONDS 80 ms)
            homeTime = OledOrganicMath.advanceSeconds(homeTime, from, to, true, 1.0);
            standbyTime = OledOrganicMath.advanceSeconds(standbyTime, from, to, true, OledOrganicMath.STANDBY_TIME_SCALE);
        }
        assertEquals(0.40, homeTime, 1e-6);
        assertEquals(0.40 * OledOrganicMath.STANDBY_TIME_SCALE, standbyTime, 1e-6);
    }

    @Test
    public void holeCentresFallBelowSkipIntensityForOledBlack() {
        OledOrganicMath.Frame frame = new OledOrganicMath.Frame();
        for (double t = 0.0; t <= 15.0; t += 1.25) {
            OledOrganicMath.updateFrame(frame, t);
            for (int h = 0; h < OledOrganicMath.HOLE_COUNT; h++) {
                float centreIntensity = OledOrganicMath.intensity(frame.holeX[h], frame.holeY[h], frame);
                assertTrue("hole " + h + " centre intensity=" + centreIntensity + " should be <= SKIP_INTENSITY",
                        centreIntensity <= OledOrganicMath.SKIP_INTENSITY);
            }
        }
    }

    @Test
    public void groupForClampsExtremeInputsIntoValidBucketRange() {
        assertEquals(0, OledOrganicMath.groupFor(-1f, -1f));
        assertEquals(OledOrganicMath.GROUPS - 1, OledOrganicMath.groupFor(2f, 2f));
        assertEquals(OledOrganicMath.COLOR_BANDS - 1, OledOrganicMath.groupFor(0f, 1f));
        assertEquals((OledOrganicMath.INTENSITY_LEVELS - 1) * OledOrganicMath.COLOR_BANDS,
                OledOrganicMath.groupFor(1f, 0f));
    }
}
