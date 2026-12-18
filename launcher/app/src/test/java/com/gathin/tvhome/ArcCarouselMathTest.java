package com.gathin.tvhome;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class ArcCarouselMathTest {
    private static final float EPS = 1e-3f;

    @Test public void apexCardIsFullSizeSharpAndLevel() {
        ArcCarouselMath.Transform t = ArcCarouselMath.compute(0f, 260f, 27f);
        assertEquals(0f, t.offsetX, EPS);
        assertEquals(0f, t.offsetY, EPS);
        assertEquals(0f, t.rotationDeg, EPS);
        assertEquals(1f, t.scale, EPS);
        assertEquals(1f, t.alpha, EPS);
        assertEquals(10f, t.zIndex, EPS);
        assertEquals(260f, ArcCarouselMath.radiusPx(1f), EPS);
        assertEquals(27f, ArcCarouselMath.ANGLE_STEP_DEG, EPS);
    }

    @Test public void neighboursCurveDownAndShrinkSymmetrically() {
        ArcCarouselMath.Transform right = ArcCarouselMath.compute(1f, 260f, 27f);
        ArcCarouselMath.Transform left = ArcCarouselMath.compute(-1f, 260f, 27f);
        double theta = Math.toRadians(27);
        assertEquals(Math.sin(theta) * 260f, right.offsetX, EPS);
        assertEquals(-right.offsetX, left.offsetX, EPS);
        assertEquals((1 - Math.cos(theta)) * 260f * 1.18f, right.offsetY, EPS);
        assertEquals(right.offsetY, left.offsetY, EPS);
        assertEquals(0.81f, right.scale, EPS);
        assertEquals(0.58f, right.alpha, EPS);
        assertEquals(27f * 0.85f, right.rotationDeg, EPS);
        assertEquals(-right.rotationDeg, left.rotationDeg, EPS);
        assertEquals(9f, right.zIndex, EPS);
        assertTrue(right.offsetX > 0 && left.offsetX < 0);
        assertTrue(right.offsetY > 0);
    }

    @Test public void secondNeighboursFadeFurtherAndClampAtTheLimits() {
        ArcCarouselMath.Transform two = ArcCarouselMath.compute(2f, 260f, 27f);
        assertEquals(0.62f, two.scale, EPS);
        assertEquals(0.16f, two.alpha, EPS);
        assertEquals(8f, two.zIndex, EPS);
        ArcCarouselMath.Transform far = ArcCarouselMath.compute(3f, 260f, 27f);
        assertEquals(0.48f, far.scale, EPS);
        assertEquals(0f, far.alpha, EPS);
        assertEquals(7f, far.zIndex, EPS);
    }
}
