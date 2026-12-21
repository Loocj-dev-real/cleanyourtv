package com.gathin.tvhome;

import android.app.ActivityManager;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Low-RAM background app reaper and 1-tap RAM & launcher-cache boost helper.
 * Without root/Shizuku, Android allows killing background processes for non-protected apps via
 * {@link ActivityManager#killBackgroundProcesses(String)} and clearing this app's own caches.
 * Never constructs a Looper Handler at class load time so plain JVM unit tests stay safe.
 */
final class RamBoost {

    static final long DELAYED_KILL_MS = 900L;

    /** Result of a 1-tap RAM boost pass. */
    static final class Result {
        final long afterFreeMb;
        final long deltaMb;
        final int killedCount;

        Result(long afterFreeMb, long deltaMb, int killedCount) {
            this.afterFreeMb = afterFreeMb;
            this.deltaMb = deltaMb;
            this.killedCount = killedCount;
        }
    }

    private static final Map<String, Runnable> PENDING_KILLS = new HashMap<>();
    private static Handler mainHandler;

    private RamBoost() {
    }

    /**
     * Kills background processes for all installed non-protected third-party apps (plus priority
     * heavy media packages, except {@code keepPkg} and self), clears the launcher's internal cache
     * directories and colour cache, and reports resulting free RAM.
     */
    static Result boost(Context ctx, String keepPkg) {
        long beforeMb = Math.max(0L, MemInfo.availableMb());
        if (ctx == null) {
            return new Result(beforeMb, 0L, 0);
        }
        String launcherPkg = ctx.getPackageName();
        List<String> targets = boostTargets(ctx, keepPkg, launcherPkg);
        ActivityManager am = ctx.getSystemService(ActivityManager.class);
        Set<String> beforeRunning = runningPackages(am);
        if (am != null) {
            for (String pkg : targets) {
                killPackage(am, pkg);
            }
        }
        clearInternalCache(ctx.getCacheDir());
        clearInternalCache(ctx.getCodeCacheDir());
        DynamicAppGradientExtractor.trimCache();
        long afterMb = Math.max(0L, MemInfo.availableMb());
        int killed = computeKilledCount(targets, beforeRunning, launcherPkg);
        return new Result(afterMb, Math.max(0L, afterMb - beforeMb), killed);
    }

    /** Runs {@link #boost(Context, String)} and displays the summary toast. */
    static Result boostAndToast(Context ctx, String keepPkg) {
        Result result = boost(ctx, keepPkg);
        if (ctx != null) {
            Toast.makeText(ctx,
                    ctx.getString(R.string.ram_boost_done,
                            result.killedCount, result.afterFreeMb, result.deltaMb),
                    Toast.LENGTH_SHORT).show();
        }
        return result;
    }

    /**
     * Reaps {@code previousPkg} immediately when switching apps or returning Home, clears the
     * launcher's own cache, and schedules one follow-up kill at {@link #DELAYED_KILL_MS} once
     * Android moves the outgoing task into cached state.
     */
    static void killPreviousMediaDelayed(Context ctx, String previousPkg, String nextPkg) {
        if (ctx == null) return;
        List<String> targets = SingleAppPolicy.targetsToKillOnTarget(
                previousPkg, nextPkg, ctx.getPackageName());
        if (targets.isEmpty()) return;
        Context appCtx = ctx.getApplicationContext() != null ? ctx.getApplicationContext() : ctx;
        ActivityManager am = appCtx.getSystemService(ActivityManager.class);
        Handler handler = getMainHandler();
        for (String pkg : targets) {
            if (am != null) killPackage(am, pkg);
            scheduleDelayedKill(handler, appCtx, pkg);
        }
        if (appCtx.getPackageName().equals(nextPkg)) {
            clearInternalCache(appCtx.getCacheDir());
        }
    }

    /** Returns priority heavy media packages eligible to be trimmed during a manual boost. */
    static List<String> boostTargets(String keepPkg, String launcherPkg) {
        return collectBoostTargets(SingleAppPolicy.DEFAULT_HEAVY_MEDIA, keepPkg, launcherPkg);
    }

    /**
     * Returns every installed non-protected third-party app (plus {@link SingleAppPolicy#DEFAULT_HEAVY_MEDIA})
     * eligible to be killed during a manual boost.
     */
    static List<String> boostTargets(Context ctx, String keepPkg, String launcherPkg) {
        LinkedHashSet<String> candidates = new LinkedHashSet<>(SingleAppPolicy.DEFAULT_HEAVY_MEDIA);
        if (ctx != null) {
            try {
                PackageManager pm = ctx.getPackageManager();
                List<ApplicationInfo> apps = pm.getInstalledApplications(0);
                if (apps != null) {
                    for (ApplicationInfo info : apps) {
                        if (info == null || info.packageName == null) continue;
                        boolean isUserApp = (info.flags & ApplicationInfo.FLAG_SYSTEM) == 0
                                || (info.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0;
                        if (isUserApp) candidates.add(info.packageName);
                    }
                }
            } catch (RuntimeException ignored) {
                // Keep priority list when package enumeration is restricted.
            }
        }
        return collectBoostTargets(candidates, keepPkg, launcherPkg);
    }

    static List<String> collectBoostTargets(
            Iterable<String> candidates, String keepPkg, String launcherPkg) {
        if (candidates == null) return Collections.emptyList();
        Set<String> out = new LinkedHashSet<>();
        for (String pkg : candidates) {
            if (SingleAppPolicy.isKillablePackage(pkg, keepPkg, launcherPkg)) {
                out.add(pkg);
            }
        }
        return out.isEmpty() ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(out));
    }

    /**
     * Counts targeted packages present in {@code beforeRunning} when non-launcher processes are visible;
     * when Android restricts {@code getRunningAppProcesses()} to self, falls back to {@code targets.size()}.
     */
    static int computeKilledCount(
            List<String> targets, Set<String> beforeRunning, String launcherPkg) {
        if (targets == null || targets.isEmpty()) return 0;
        boolean seesOtherApps = false;
        if (beforeRunning != null) {
            for (String pkg : beforeRunning) {
                if (pkg != null && !pkg.isEmpty() && !pkg.equals(launcherPkg)) {
                    seesOtherApps = true;
                    break;
                }
            }
        }
        if (!seesOtherApps) return targets.size();
        int count = 0;
        for (String pkg : targets) {
            if (beforeRunning.contains(pkg)) count++;
        }
        return count;
    }

    /** Deletes all children inside {@code cacheDir} without deleting {@code cacheDir} itself. */
    static boolean clearInternalCache(File cacheDir) {
        if (cacheDir == null || !cacheDir.exists() || !cacheDir.isDirectory()) return false;
        File[] children = cacheDir.listFiles();
        if (children == null) return true;
        boolean ok = true;
        for (File child : children) {
            if (!deleteRecursively(child)) ok = false;
        }
        return ok;
    }

    private static boolean deleteRecursively(File file) {
        if (file == null) return true;
        if (file.isDirectory() && !Files.isSymbolicLink(file.toPath())) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) {
                    deleteRecursively(child);
                }
            }
        }
        return file.delete();
    }

    private static Set<String> runningPackages(ActivityManager am) {
        if (am == null) return Collections.emptySet();
        List<ActivityManager.RunningAppProcessInfo> procs;
        try {
            procs = am.getRunningAppProcesses();
        } catch (RuntimeException ignored) {
            return Collections.emptySet();
        }
        if (procs == null || procs.isEmpty()) return Collections.emptySet();
        Set<String> pkgs = new HashSet<>();
        for (ActivityManager.RunningAppProcessInfo proc : procs) {
            if (proc == null) continue;
            if (proc.pkgList != null) {
                Collections.addAll(pkgs, proc.pkgList);
            } else if (proc.processName != null) {
                pkgs.add(proc.processName);
            }
        }
        return pkgs;
    }

    private static void killPackage(ActivityManager am, String pkg) {
        try {
            am.killBackgroundProcesses(pkg);
        } catch (RuntimeException ignored) {
        }
    }

    private static synchronized Handler getMainHandler() {
        if (mainHandler == null) {
            mainHandler = new Handler(Looper.getMainLooper());
        }
        return mainHandler;
    }

    private static void scheduleDelayedKill(Handler handler, Context appCtx, String pkg) {
        synchronized (PENDING_KILLS) {
            Runnable existing = PENDING_KILLS.remove(pkg);
            if (existing != null) handler.removeCallbacks(existing);
            final Runnable[] ref = new Runnable[1];
            ref[0] = () -> {
                synchronized (PENDING_KILLS) {
                    if (PENDING_KILLS.get(pkg) == ref[0]) {
                        PENDING_KILLS.remove(pkg);
                    }
                }
                ActivityManager am = appCtx.getSystemService(ActivityManager.class);
                if (am != null) killPackage(am, pkg);
            };
            PENDING_KILLS.put(pkg, ref[0]);
            handler.postDelayed(ref[0], DELAYED_KILL_MS);
        }
    }
}
