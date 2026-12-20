package com.gathin.tvhome;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Android-free least-recently-used cache for extracted gradient pairs. Keeping the eviction policy
 * here (rather than inside an Android {@code LruCache}) lets plain JVM tests pin the 64-entry cap,
 * invalidation and the trim-to-16 rule that {@link DynamicAppGradientExtractor} relies on.
 */
final class GradientPairCache {
    static final int MAX_ENTRIES = 64;
    static final int TRIM_TO = 16;

    private final LinkedHashMap<String, AppGradientPair> entries =
            new LinkedHashMap<String, AppGradientPair>(MAX_ENTRIES, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, AppGradientPair> eldest) {
                    return size() > MAX_ENTRIES;
                }
            };

    synchronized AppGradientPair get(String pkg) {
        return entries.get(pkg);
    }

    synchronized void put(String pkg, AppGradientPair pair) {
        entries.put(pkg, pair);
    }

    synchronized AppGradientPair remove(String pkg) {
        return entries.remove(pkg);
    }

    /** Drop the least-recently-used entries until at most {@link #TRIM_TO} remain. */
    synchronized void trimToSize() {
        while (entries.size() > TRIM_TO) {
            String eldest = entries.keySet().iterator().next();
            entries.remove(eldest);
        }
    }

    synchronized int size() {
        return entries.size();
    }
}
