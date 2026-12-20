package com.gathin.tvhome;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

/** The extractor's cache policy: 64-entry LRU, per-package invalidation and trim back to 16. */
public class GradientPairCacheTest {
    private static AppGradientPair pair(int color) {
        return new AppGradientPair(color, DynamicColors.shiftHue(color, 48f));
    }

    @Test public void capEvictsTheLeastRecentlyUsedEntry() {
        GradientPairCache cache = new GradientPairCache();
        for (int i = 0; i < GradientPairCache.MAX_ENTRIES; i++) {
            cache.put("pkg" + i, pair(0xFF00D2A0 + i));
        }
        assertEquals(GradientPairCache.MAX_ENTRIES, cache.size());
        // Touch the oldest so the next insertion evicts pkg1, not pkg0.
        assertEquals(pair(0xFF00D2A0), cache.get("pkg0"));
        cache.put("new", pair(0xFF2B7BFF));
        assertEquals(GradientPairCache.MAX_ENTRIES, cache.size());
        assertEquals(pair(0xFF00D2A0), cache.get("pkg0"));
        assertNull(cache.get("pkg1"));
    }

    @Test public void invalidateRemovesOnlyTheNamedPackage() {
        GradientPairCache cache = new GradientPairCache();
        cache.put("a", pair(0xFF00D2A0));
        cache.put("b", pair(0xFF2B7BFF));
        cache.remove("a");
        assertNull(cache.get("a"));
        assertEquals(pair(0xFF2B7BFF), cache.get("b"));
        assertEquals(1, cache.size());
    }

    @Test public void trimKeepsTheSixteenMostRecentEntries() {
        GradientPairCache cache = new GradientPairCache();
        for (int i = 0; i < GradientPairCache.MAX_ENTRIES; i++) {
            cache.put("pkg" + i, pair(0xFF00D2A0 + i));
        }
        cache.trimToSize();
        assertEquals(GradientPairCache.TRIM_TO, cache.size());
        for (int i = GradientPairCache.MAX_ENTRIES - GradientPairCache.TRIM_TO;
             i < GradientPairCache.MAX_ENTRIES; i++) {
            assertEquals(pair(0xFF00D2A0 + i), cache.get("pkg" + i));
        }
        assertNull(cache.get("pkg0"));
    }
}
