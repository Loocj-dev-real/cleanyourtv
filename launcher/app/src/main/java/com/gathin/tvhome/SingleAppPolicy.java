package com.gathin.tvhome;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Policy defining which background packages may be trimmed when switching apps or boosting RAM on
 * low-RAM TVs. Allows trimming any non-protected third-party app while protecting core Android,
 * TV inputs/tuners, Bluetooth/remote, keyboard, Play Services and MyTV channel handoffs.
 */
public final class SingleAppPolicy {

    private static final String MYTV_PACKAGE = "vn.mytvnet.b2cott";
    private static final String MYTV_SHORTCUT_PREFIX = "com.antigem.ch.";

    /** Default priority set of heavy streaming/browser packages eligible for RAM trim. */
    public static final Set<String> DEFAULT_HEAVY_MEDIA = Collections.unmodifiableSet(
            new LinkedHashSet<>(Arrays.asList(
                    "vn.mytvnet.b2cott",
                    "com.google.android.youtube.tv",
                    "com.tcl.browser",
                    "net.fptplay.ottbox",
                    "vng.zing.mp3",
                    "com.hisense.odinbrowser",
                    "com.internet.tvbrowser",
                    "com.netflix.ninja",
                    "com.vieon.tv",
                    "com.viettel.tv360",
                    "vn.fimplus.tv",
                    "com.vtv.vtvgo",
                    "com.spotify.tv.android",
                    "org.xbmc.kodi",
                    "com.stremio.one",
                    "com.android.chrome"
            )));

    /** System packages that must never be killed by the cleanup policy. */
    public static final Set<String> PROTECTED_SYSTEM = Collections.unmodifiableSet(
            new LinkedHashSet<>(Arrays.asList(
                    "android",
                    "com.android.systemui",
                    "com.android.tv.settings",
                    "com.android.settings",
                    "com.android.shell",
                    "com.android.phone",
                    "com.android.bluetooth",
                    "com.android.vending",
                    "com.android.packageinstaller",
                    "com.google.android.packageinstaller",
                    "com.android.permissioncontroller",
                    "com.google.android.permissioncontroller",
                    "com.google.android.gms",
                    "com.google.android.gsf",
                    "com.google.android.tvlauncher",
                    "com.android.tvlauncher",
                    "com.android.keychain"
            )));

    /** Package prefixes kept alive for tuners, HDMI inputs, keyboards, providers and accessibility. */
    private static final List<String> PROTECTED_PREFIXES = Collections.unmodifiableList(Arrays.asList(
            "com.android.providers.",
            "com.android.inputmethod.",
            "com.google.android.inputmethod.",
            "com.google.android.tv.input",
            "com.google.android.accessibility.",
            "com.tcl.tv",
            "com.tcl.inputmethod",
            "com.mediatek.wwtv.",
            "com.mediatek.tvinput"
    ));

    private SingleAppPolicy() {
    }

    /** Returns {@code true} if {@code pkg} is one of the priority heavy media packages. */
    public static boolean isMediaPackage(String pkg) {
        return pkg != null && DEFAULT_HEAVY_MEDIA.contains(pkg);
    }

    /** Returns {@code true} if {@code pkg} is a MyTV channel shortcut wrapper package. */
    public static boolean isMyTvShortcut(String pkg) {
        return pkg != null && pkg.startsWith(MYTV_SHORTCUT_PREFIX);
    }

    /** Returns {@code true} if {@code pkg} is a protected core/input/system package. */
    public static boolean isProtectedPackage(String pkg) {
        if (pkg == null || pkg.isEmpty()) return true;
        if (PROTECTED_SYSTEM.contains(pkg)) return true;
        for (String prefix : PROTECTED_PREFIXES) {
            if (pkg.startsWith(prefix)) return true;
        }
        return false;
    }

    /** Returns {@code true} for any non-protected app activity worth tracking for exit cleanup. */
    public static boolean isTrackableApp(String pkg, String launcherPkg) {
        if (pkg == null || pkg.isEmpty()) return false;
        if (pkg.equals(launcherPkg) || isProtectedPackage(pkg) || isMyTvShortcut(pkg)) {
            return false;
        }
        return true;
    }

    /** Returns {@code true} if {@code pkg} may be killed via {@code killBackgroundProcesses()}. */
    public static boolean isKillablePackage(String pkg, String keepPkg, String launcherPkg) {
        if (pkg == null || pkg.isEmpty()) return false;
        if (pkg.equals(keepPkg) || pkg.equals(launcherPkg) || isProtectedPackage(pkg)) {
            return false;
        }
        return true;
    }

    /** Returns {@code true} for translucent overlay screens like Quick Settings that must not kill active media. */
    public static boolean isOverlayTarget(String target) {
        if (target == null) return false;
        String clean = target.trim();
        return clean.equals(".QuickSettingsActivity") || clean.endsWith("/.QuickSettingsActivity");
    }

    /**
     * Activity/component-aware overload of {@link #targetsToKillOnOpen(String, String, String)}
     * that preserves active media when launching overlay screens such as Quick Settings.
     */
    public static List<String> targetsToKillOnTarget(
            String previousMediaPkg, String nextTarget, String launcherPkg) {
        if (isOverlayTarget(nextTarget)) {
            return Collections.emptyList();
        }
        String clean = nextTarget == null ? "" : nextTarget.trim();
        String nextPkg = clean;
        if (!clean.startsWith("input:")) {
            int slash = clean.indexOf('/');
            if (slash > 0) nextPkg = clean.substring(0, slash).trim();
        }
        return targetsToKillOnOpen(previousMediaPkg, nextPkg, launcherPkg);
    }

    /**
     * Returns the package to stop when leaving {@code previousMediaPkg} for {@code nextPkg}.
     * Kills any non-protected outgoing app (not just the priority media list), while protecting
     * {@code launcherPkg}, {@link #PROTECTED_SYSTEM}, {@link #PROTECTED_PREFIXES}, {@code nextPkg},
     * and MyTV when handing off to a {@code com.antigem.ch.*} channel shortcut.
     */
    public static List<String> targetsToKillOnOpen(
            String previousMediaPkg, String nextPkg, String launcherPkg) {
        if (!isKillablePackage(previousMediaPkg, nextPkg, launcherPkg)) {
            return Collections.emptyList();
        }
        if (MYTV_PACKAGE.equals(previousMediaPkg) && isMyTvShortcut(nextPkg)) {
            return Collections.emptyList();
        }
        return Collections.singletonList(previousMediaPkg);
    }
}
