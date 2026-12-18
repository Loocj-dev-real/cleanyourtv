package com.gathin.tvhome;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class DockWindowTest {
    @Test public void slidingStopsAtTheLastDockApp() {
        assertEquals(0, DockWindow.slidesMax(5, 5));
        assertEquals(6, DockWindow.slidesMax(11, 5));
        assertEquals(0, DockWindow.slidesMax(2, 5));
    }

    @Test public void slidesAreClampedToTheDockCollection() {
        assertEquals(0, DockWindow.clampSlides(-1, 11, 5));
        assertEquals(6, DockWindow.clampSlides(99, 11, 5));
        assertEquals(3, DockWindow.clampSlides(3, 11, 5));
    }

    @Test public void advanceAndRetreatStopAtBothEnds() {
        assertTrue(DockWindow.canAdvance(0, 11, 5));
        assertTrue(DockWindow.canAdvance(5, 11, 5));
        assertFalse(DockWindow.canAdvance(6, 11, 5));
        assertFalse(DockWindow.canRetreat(0));
        assertTrue(DockWindow.canRetreat(1));
    }

    @Test public void focusStaysOnTheEdgeTheWindowMovesTowards() {
        assertEquals(4, DockWindow.focusSlot(5, true));
        assertEquals(0, DockWindow.focusSlot(5, false));
    }

    @Test public void rotationMovesOneAppBetweenTheEndsWithoutReorderingTheRest() {
        List<String> apps = new ArrayList<>(Arrays.asList("A", "B", "C", "D", "E"));
        DockWindow.rotate(apps, true, 5);
        assertEquals(Arrays.asList("B", "C", "D", "E", "A"), apps);
        DockWindow.rotate(apps, true, 5);
        assertEquals(Arrays.asList("C", "D", "E", "A", "B"), apps);
        DockWindow.rotate(apps, false, 5);
        assertEquals(Arrays.asList("B", "C", "D", "E", "A"), apps);
    }

    @Test public void rotationDoesNothingOnASingleAppOrAShortDock() {
        List<String> apps = new ArrayList<>(Arrays.asList("A", "B", "C"));
        DockWindow.rotate(apps, true, 1);
        assertEquals(Arrays.asList("A", "B", "C"), apps);
        DockWindow.rotate(apps, true, 9);
        assertEquals(Arrays.asList("A", "B", "C"), apps);
    }
}
