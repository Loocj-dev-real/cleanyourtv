package com.gathin.tvhome;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class LogoPulseTest {
    @Test public void pulseIsOffByDefaultAndYieldsToReducedMotion() {
        assertTrue(LogoPulse.enabled(true, false));
        assertFalse(LogoPulse.enabled(true, true));
        assertFalse(LogoPulse.enabled(false, false));
    }

    @Test public void pulseIsSlowEnoughToStayCheap() {
        assertEquals(1600L, LogoPulse.durationMs());
    }
}
