package com.gathin.tvhome;

import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Extracts every installed app's dominant accent from its real artwork, with no hardcoded package
 * table. Results are cached by package name in a 64-entry LRU and invalidated when the package is
 * installed, replaced or forgotten; extraction runs off the UI thread and reports back on it.
 */
final class DynamicAppColorExtractor {
    private DynamicAppColorExtractor() { }

    interface Callback {
        void onColor(String pkg, int color);
    }

    private static final LruCache<String, Integer> CACHE = new LruCache<>(64);
    private static final Map<String, Integer> VERSIONS = new HashMap<>();
    private static final Map<String, Pending> WAITERS = new HashMap<>();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final class Pending {
        final int version;
        final List<Callback> callbacks = new ArrayList<>(2);
        Pending(int version) { this.version = version; }
    }
    private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "tvhome-app-colors");
        t.setDaemon(true);
        return t;
    });

    /** Cached accent, or null when the package still needs extraction. */
    static Integer cached(String pkg) {
        if (pkg == null || pkg.isEmpty()) return null;
        synchronized (CACHE) {
            return CACHE.get(pkg);
        }
    }

    /** Current fallback accent; never null, useful before the first extraction finishes. */
    static int fallback() {
        return DynamicColors.FALLBACK;
    }

    /** Ask for an app's accent; {@code callback} runs on the main thread with the resolved colour. */
    static void request(Context context, String pkg, Callback callback) {
        if (pkg == null || pkg.isEmpty() || callback == null) return;
        Integer hit = cached(pkg);
        if (hit != null) {
            callback.onColor(pkg, hit);
            return;
        }
        final Context app = context.getApplicationContext();
        final int reqVersion = version(pkg);
        final Pending pending;
        boolean first;
        synchronized (WAITERS) {
            Pending existing = WAITERS.get(pkg);
            if (existing == null || existing.version != reqVersion) {
                existing = new Pending(reqVersion);
                WAITERS.put(pkg, existing);
                first = true;
            } else {
                first = false;
            }
            existing.callbacks.add(callback);
            pending = existing;
        }
        if (!first) return;
        IO.execute(() -> {
            int color = extract(app, pkg);
            // An invalidation while extracting makes this result stale: the new request re-reads the artwork.
            boolean current = version(pkg) == reqVersion;
            if (current) {
                synchronized (CACHE) {
                    CACHE.put(pkg, color);
                }
            }
            final List<Callback> callbacks = new ArrayList<>(2);
            synchronized (WAITERS) {
                if (WAITERS.get(pkg) == pending) {
                    WAITERS.remove(pkg);
                    callbacks.addAll(pending.callbacks);
                }
            }
            if (!current || callbacks.isEmpty()) return;
            MAIN.post(() -> {
                for (int i = 0; i < callbacks.size(); i++) callbacks.get(i).onColor(pkg, color);
            });
        });
    }

    /** Drop one package's cached accent (ACTION_PACKAGE_ADDED / ACTION_PACKAGE_REPLACED). */
    static void invalidate(String pkg) {
        if (pkg == null || pkg.isEmpty()) return;
        synchronized (VERSIONS) {
            Integer old = VERSIONS.get(pkg);
            VERSIONS.put(pkg, old == null ? 1 : old + 1);
        }
        synchronized (CACHE) {
            CACHE.remove(pkg);
        }
    }

    private static int version(String pkg) {
        synchronized (VERSIONS) {
            Integer v = VERSIONS.get(pkg);
            return v == null ? 0 : v;
        }
    }

    /** Release most of the cache under memory pressure, keeping the most recent entries. */
    static void trimCache() {
        synchronized (CACHE) {
            CACHE.trimToSize(16);
        }
    }

    private static int extract(Context context, String pkg) {
        Bitmap bmp = null;
        try {
            PackageManager pm = context.getPackageManager();
            Drawable drawable = null;
            try {
                drawable = pm.getApplicationBanner(pkg);
            } catch (Exception ignored) {
                // fall through to the launcher icon
            }
            if (drawable == null) {
                try {
                    drawable = pm.getApplicationIcon(pkg);
                } catch (Exception ignored) {
                    drawable = null;
                }
            }
            if (drawable == null) return DynamicColors.FALLBACK;
            bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bmp);
            Drawable copy = drawable.getConstantState() != null
                    ? drawable.getConstantState().newDrawable().mutate() : drawable;
            copy.setBounds(0, 0, 64, 64);
            copy.draw(canvas);
            int[] px = new int[64 * 64];
            bmp.getPixels(px, 0, 64, 0, 0, 64, 64);
            return DynamicColors.pickAccentFromPixels(px, px.length, DynamicColors.FALLBACK);
        } catch (Throwable ignored) {
            return DynamicColors.FALLBACK;
        } finally {
            if (bmp != null) {
                try {
                    bmp.recycle();
                } catch (Exception ignored) {
                }
            }
        }
    }
}
