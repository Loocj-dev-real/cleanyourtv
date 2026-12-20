package com.gathin.tvhome;

import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Extracts a calm two-colour gradient from every installed app's real banner or icon, with no
 * hardcoded package table. The banner is preferred and the launcher icon is the fallback; artwork is
 * rendered into a 64x64 bitmap and the swatches are split by {@link DynamicColors}. Results are
 * cached by package name in a 64-entry LRU, invalidated when the package is installed, replaced or
 * changed, and trimmed back to 16 entries under memory pressure. The eviction policy lives in
 * {@link GradientPairCache} so JVM tests can pin it. Extraction runs off the UI thread and reports on it.
 */
final class DynamicAppGradientExtractor {
    private DynamicAppGradientExtractor() { }

    interface Callback {
        void onGradient(String pkg, AppGradientPair pair);
    }

    private static final int ART_SIZE = 64;

    private static final GradientPairCache CACHE = new GradientPairCache();
    private static final Map<String, Integer> VERSIONS = new HashMap<>();
    private static final Map<String, Pending> WAITERS = new HashMap<>();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private static final class Pending {
        final int version;
        final List<Callback> callbacks = new ArrayList<>(2);
        Pending(int version) { this.version = version; }
    }

    private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "tvhome-gradient-extractor");
        t.setDaemon(true);
        return t;
    });

    /** Cached pair, or null when the package still needs extraction. */
    static AppGradientPair cached(String pkg) {
        if (pkg == null || pkg.isEmpty()) return null;
        synchronized (CACHE) {
            return CACHE.get(pkg);
        }
    }

    /** Fallback pair, useful before the first extraction finishes. */
    static AppGradientPair fallback() {
        return OledGradientPresets.fallback();
    }

    /** Ask for an app's pair; {@code callback} runs on the main thread with the resolved colours. */
    static void request(Context context, String pkg, Callback callback) {
        if (pkg == null || pkg.isEmpty() || callback == null) return;
        AppGradientPair hit = cached(pkg);
        if (hit != null) {
            callback.onGradient(pkg, hit);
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
            AppGradientPair pair = extract(app, pkg);
            // An invalidation while extracting makes this result stale: the next request re-reads the artwork.
            boolean current = version(pkg) == reqVersion;
            if (current) {
                synchronized (CACHE) {
                    CACHE.put(pkg, pair);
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
                for (int i = 0; i < callbacks.size(); i++) {
                    callbacks.get(i).onGradient(pkg, pair);
                }
            });
        });
    }

    /** Drop one package's cached pair (ACTION_PACKAGE_ADDED / ACTION_PACKAGE_REPLACED). */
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
        CACHE.trimToSize();
    }

    static int cacheSize() {
        synchronized (CACHE) {
            return CACHE.size();
        }
    }

    private static AppGradientPair extract(Context context, String pkg) {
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
            if (drawable == null) return fallback();
            bmp = Bitmap.createBitmap(ART_SIZE, ART_SIZE, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bmp);
            Drawable copy = drawable.getConstantState() != null
                    ? drawable.getConstantState().newDrawable().mutate() : drawable;
            copy.setBounds(0, 0, ART_SIZE, ART_SIZE);
            copy.draw(canvas);
            int[] px = new int[ART_SIZE * ART_SIZE];
            bmp.getPixels(px, 0, ART_SIZE, 0, 0, ART_SIZE, ART_SIZE);
            return DynamicColors.extractPairFromPixels(px, px.length, fallback());
        } catch (Throwable ignored) {
            return fallback();
        } finally {
            if (bmp != null) {
                try {
                    bmp.recycle();
                } catch (Exception ignored) {
                    // nothing left to do
                }
            }
        }
    }
}
