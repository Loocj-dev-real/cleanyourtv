package com.gathin.tvhome;

import org.junit.Test;

import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Pure-JVM checks for Stage A LauncherSettingsActivity and HomeStandbyController helpers. */
public class LauncherSettingsStageATest {

    @Test
    public void nearestDockOpacityIndexMatchesExactAndThemeValues() {
        // Exact preset chips: {100, 70, 50, 30}
        assertEquals(0, LauncherSettingsActivity.nearestDockOpacityIndex(100));
        assertEquals(1, LauncherSettingsActivity.nearestDockOpacityIndex(70));
        assertEquals(2, LauncherSettingsActivity.nearestDockOpacityIndex(50));
        assertEquals(3, LauncherSettingsActivity.nearestDockOpacityIndex(30));

        // Theme values between chips (e.g. vn-mytv-first uses 75) highlight the nearest preset.
        assertEquals(1, LauncherSettingsActivity.nearestDockOpacityIndex(75));
        assertEquals(1, LauncherSettingsActivity.nearestDockOpacityIndex(80));
        assertEquals(1, LauncherSettingsActivity.nearestDockOpacityIndex(84));
        // Exact midpoint 85 ties at diff 15 between 100 and 70; first preset (100%) wins.
        assertEquals(0, LauncherSettingsActivity.nearestDockOpacityIndex(85));
        assertEquals(0, LauncherSettingsActivity.nearestDockOpacityIndex(86));
        assertEquals(0, LauncherSettingsActivity.nearestDockOpacityIndex(120));

        assertEquals(1, LauncherSettingsActivity.nearestDockOpacityIndex(60));
        assertEquals(2, LauncherSettingsActivity.nearestDockOpacityIndex(59));
        assertEquals(2, LauncherSettingsActivity.nearestDockOpacityIndex(40));
        assertEquals(3, LauncherSettingsActivity.nearestDockOpacityIndex(39));
        assertEquals(3, LauncherSettingsActivity.nearestDockOpacityIndex(0));
    }

    @Test
    public void nearestPresetIndexHandlesEmptyNullAndArbitraryArrays() {
        assertEquals(-1, LauncherSettingsActivity.nearestPresetIndex(50, null));
        assertEquals(-1, LauncherSettingsActivity.nearestPresetIndex(50, new int[0]));

        int[] timeouts = {0, 30, 60, 120, 300};
        assertEquals(0, LauncherSettingsActivity.nearestPresetIndex(10, timeouts));
        assertEquals(1, LauncherSettingsActivity.nearestPresetIndex(40, timeouts));
        assertEquals(2, LauncherSettingsActivity.nearestPresetIndex(80, timeouts));
        assertEquals(3, LauncherSettingsActivity.nearestPresetIndex(150, timeouts));
        assertEquals(4, LauncherSettingsActivity.nearestPresetIndex(250, timeouts));
    }

    @Test
    public void setNextFocusLeftOnTreeIsNullSafe() {
        LauncherSettingsActivity.setNextFocusLeftOnTree(null, 123);
    }

    @Test
    public void standbyTimePatternAndFormatTimeHonorClockFormat() {
        assertEquals("HH:mm", HomeStandbyController.timePattern(true));
        assertEquals("h:mm a", HomeStandbyController.timePattern(false));

        TimeZone prev = TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"));

            Calendar afternoon = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
            afternoon.set(2026, Calendar.DECEMBER, 20, 14, 5, 0);
            Date afternoonDate = afternoon.getTime();
            assertEquals("14:05", HomeStandbyController.formatTime(
                    afternoonDate, ClockFormat.is24(null, "24"), Locale.US));
            assertEquals("2:05 PM", HomeStandbyController.formatTime(
                    afternoonDate, ClockFormat.is24(null, "12"), Locale.US));

            Calendar midnight = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
            midnight.set(2026, Calendar.DECEMBER, 20, 0, 5, 0);
            Date midnightDate = midnight.getTime();
            assertEquals("00:05", HomeStandbyController.formatTime(
                    midnightDate, true, Locale.US));
            assertEquals("12:05 AM", HomeStandbyController.formatTime(
                    midnightDate, false, Locale.US));
        } finally {
            TimeZone.setDefault(prev);
        }

        assertTrue(ClockFormat.is24(null, "24"));
        assertFalse(ClockFormat.is24(null, "12"));
    }
}
