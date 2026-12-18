package com.gathin.tvhome;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

public class OledWaveTest {
    @Test public void gridAndBackgroundMatchTheMasterPrompt() {
        assertEquals(52, OledWave.COLS);
        assertEquals(30, OledWave.ROWS);
        assertEquals(0xFF050608, OledWave.BACKGROUND);
        assertEquals(45_000L, OledWave.IDLE_TIMEOUT_MS);
    }

    @Test public void crestStaysBoundedAndMovesOverTime() {
        for (int r = 0; r <= 30; r += 5) {
            for (int c = 0; c <= 52; c += 4) {
                for (double t = 0; t < 30; t += 4.7) {
                    double v = OledWave.crest(c / 52.0, r / 30.0, t);
                    assertTrue(v >= 0.0 && v <= 1.0);
                }
            }
        }
        double first = OledWave.crest(0.63, 0.41, 2.0);
        double later = OledWave.crest(0.63, 0.41, 4.5);
        assertNotEquals("the field must not be frozen", first, later, 1e-4);
    }

    @Test public void frameCacheMatchesTheReferenceFormula() {
        OledWave.Frame frame = new OledWave.Frame();
        for (double t : new double[]{0.0, 3.7, 11.2, 29.5}) {
            frame.update(t);
            for (int r = 0; r < OledWave.ROWS; r += 3) {
                for (int c = 0; c < OledWave.COLS; c += 5) {
                    double expected = OledWave.crest(c / (double) OledWave.COLS,
                            r / (double) OledWave.ROWS, t);
                    // The fast frame swaps pow(…, 2.4) for a multiply+sqrt and pow(…, 3.2) for a cube.
                    assertEquals(expected, frame.crest(c, r, t), 0.06);
                }
            }
        }
    }

    @Test public void leftTextBlockDampsOnlyThatCorner() {
        assertEquals(0.58f, OledWave.dampedCrest(0.20, 0.30, 1f), 1e-6);
        assertEquals(1f, OledWave.dampedCrest(0.50, 0.30, 1f), 1e-6);
        assertEquals(1f, OledWave.dampedCrest(0.20, 0.80, 1f), 1e-6);
    }

    @Test public void dotRadiusAndColourBlendFromGrayToAccent() {
        assertEquals(0.075f, OledWave.dotRadius(0.075f, 0.225f, 0f), 1e-6);
        assertEquals(0.225f, OledWave.dotRadius(0.075f, 0.225f, 1f), 1e-6);
        assertEquals(0xFF121212, OledWave.dotColor(0f, 0xFFE84A5F));
        assertEquals(0xFFE84A5F, OledWave.dotColor(1f, 0xFFE84A5F));
        // Below the mix threshold the dots stay neutral gray shared by all three channels.
        int neutral = OledWave.dotColor(0.10f, 0xFFE84A5F);
        assertEquals(0xFF, (neutral >>> 24) & 0xFF);
        assertEquals((neutral >> 16) & 0xFF, (neutral >> 8) & 0xFF);
        assertEquals((neutral >> 8) & 0xFF, neutral & 0xFF);
    }

    @Test public void phaseAdvancesWithClampAndStaysPutWhilePaused() {
        assertEquals(1.51, OledWave.advanceSeconds(1.5, 100, 100 + 10_000_000L, true), 1e-9);
        assertEquals(1.55, OledWave.advanceSeconds(1.5, 100, 100 + 5_000_000_000L, true), 1e-9);
        assertEquals(1.5, OledWave.advanceSeconds(1.5, 500, 100, true), 1e-9);
        assertEquals(1.5, OledWave.advanceSeconds(1.5, 100, 200_000_000L, false), 1e-9);
        assertEquals(1.5, OledWave.advanceSeconds(1.5, 0L, 200_000_000L, true), 1e-9);
    }
}
