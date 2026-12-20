package com.gathin.tvhome;

/**
 * Pure-Java colour extraction maths for the dynamic accent mode.
 *
 * A compact Palette-equivalent: opaque pixels are grouped into 4-bit RGB buckets, each bucket is
 * scored against the vibrant / light-vibrant / dominant / muted targets, the same order and
 * white/grey/black filter as the master prompt, then the anti-washout clamp keeps bright logos
 * from glaring on a dark OLED screen. No Android imports, so it is covered by plain JVM tests.
 */
final class DynamicColors {
    private DynamicColors() { }

    static final int FALLBACK = 0xFFE84A5F;

    private static final int BINS = 4096;

    private static final class Target {
        final float minSat, maxSat, minLight, maxLight;
        final float targetSat, targetLight;
        final float satWeight, lightWeight, popWeight;

        Target(float minSat, float maxSat, float minLight, float maxLight,
               float targetSat, float targetLight,
               float satWeight, float lightWeight, float popWeight) {
            this.minSat = minSat;
            this.maxSat = maxSat;
            this.minLight = minLight;
            this.maxLight = maxLight;
            this.targetSat = targetSat;
            this.targetLight = targetLight;
            this.satWeight = satWeight;
            this.lightWeight = lightWeight;
            this.popWeight = popWeight;
        }
    }

    // Palette targets, in the prompt's candidate order.
    private static final Target VIBRANT =
            new Target(0.35f, 1.0f, 0.30f, 0.70f, 1.0f, 0.50f, 0.24f, 0.52f, 0.24f);
    private static final Target LIGHT_VIBRANT =
            new Target(0.35f, 1.0f, 0.55f, 1.0f, 1.0f, 0.74f, 0.24f, 0.52f, 0.24f);
    private static final Target DOMINANT =
            new Target(0.0f, 1.0f, 0.0f, 1.0f, 0.5f, 0.50f, 0.26f, 0.59f, 0.15f);
    private static final Target MUTED =
            new Target(0.0f, 0.40f, 0.30f, 0.70f, 0.3f, 0.50f, 0.17f, 0.55f, 0.28f);
    private static final Target[] TARGETS = {VIBRANT, LIGHT_VIBRANT, DOMINANT, MUTED};

    /**
     * Pick an OLED-safe accent from {@code argbPixels[0..length)}. Neutral-only artwork (white,
     * grey or black) returns {@code fallback} rather than inventing a hue.
     */
    static int pickAccentFromPixels(int[] argbPixels, int length, int fallback) {
        int fb = fallback | 0xFF000000;
        if (argbPixels == null || length <= 0) return fb;
        int n = Math.min(length, argbPixels.length);
        int[] count = new int[BINS];
        int[] sumR = new int[BINS];
        int[] sumG = new int[BINS];
        int[] sumB = new int[BINS];
        int opaque = 0;
        for (int i = 0; i < n; i++) {
            int p = argbPixels[i];
            if (((p >>> 24) & 0xFF) < 128) continue;
            int r = (p >> 16) & 0xFF, g = (p >> 8) & 0xFF, b = p & 0xFF;
            int bin = ((r >> 4) << 8) | ((g >> 4) << 4) | (b >> 4);
            count[bin]++;
            sumR[bin] += r;
            sumG[bin] += g;
            sumB[bin] += b;
            opaque++;
        }
        if (opaque == 0) return fb;

        int[] pop = new int[BINS];
        int[] rgb = new int[BINS];
        float[] sat = new float[BINS];
        float[] light = new float[BINS];
        float[] hsl = new float[3];
        int m = 0;
        int maxPop = 0;
        for (int bin = 0; bin < BINS; bin++) {
            int c = count[bin];
            if (c == 0) continue;
            int color = (((sumR[bin] / c) & 0xFF) << 16)
                    | (((sumG[bin] / c) & 0xFF) << 8)
                    | ((sumB[bin] / c) & 0xFF);
            rgbToHsl(color, hsl);
            rgb[m] = color;
            pop[m] = c;
            sat[m] = hsl[1];
            light[m] = hsl[2];
            if (c > maxPop) maxPop = c;
            m++;
        }
        if (m == 0) return fb;

        int selected = -1;
        for (Target target : TARGETS) {
            int index = bestForTarget(target, m, pop, maxPop, sat, light);
            if (index < 0) continue;
            // Filter pure white/grey/black and nearly-white/deep-black swatches before accepting.
            if (sat[index] >= 0.22f && light[index] >= 0.18f && light[index] <= 0.82f) {
                selected = index;
                break;
            }
        }
        if (selected < 0) return fb;
        return normalizeForOled(rgb[selected]);
    }

    private static int bestForTarget(Target target, int m, int[] pop, int maxPop,
                                     float[] sat, float[] light) {
        int best = -1;
        double bestScore = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < m; i++) {
            float s = sat[i], l = light[i];
            if (s < target.minSat || s > target.maxSat || l < target.minLight || l > target.maxLight) continue;
            double score = 0.0;
            if (target.satWeight > 0f) score += target.satWeight * (1.0 - Math.abs(s - target.targetSat));
            if (target.lightWeight > 0f) score += target.lightWeight * (1.0 - Math.abs(l - target.targetLight));
            if (target.popWeight > 0f) score += target.popWeight * (pop[i] / (double) maxPop);
            if (score > bestScore) {
                bestScore = score;
                best = i;
            }
        }
        return best;
    }

    /**
     * Extract an OLED-safe gradient pair from opaque artwork pixels using the same bucketed
     * Palette-equivalent as {@link #pickAccentFromPixels}: vibrant &rarr; light-vibrant &rarr;
     * dominant for the primary, then the most populous distinct swatch at least 30 degrees away for
     * the secondary. A monochrome logo (no distinct hue) shifts the primary hue by +48 degrees.
     * Neutral-only or transparent artwork returns {@code fallback} unchanged.
     */
    static AppGradientPair extractPairFromPixels(int[] argbPixels, int length,
                                                  AppGradientPair fallback) {
        AppGradientPair fb = fallback != null ? fallback : fallbackPair();
        if (argbPixels == null || length <= 0) return fb;
        int n = Math.min(length, argbPixels.length);
        int[] count = new int[BINS];
        int[] sumR = new int[BINS];
        int[] sumG = new int[BINS];
        int[] sumB = new int[BINS];
        int opaque = 0;
        for (int i = 0; i < n; i++) {
            int p = argbPixels[i];
            if (((p >>> 24) & 0xFF) < 128) continue;
            int r = (p >> 16) & 0xFF, g = (p >> 8) & 0xFF, b = p & 0xFF;
            int bin = ((r >> 4) << 8) | ((g >> 4) << 4) | (b >> 4);
            count[bin]++;
            sumR[bin] += r;
            sumG[bin] += g;
            sumB[bin] += b;
            opaque++;
        }
        if (opaque == 0) return fb;

        int[] pop = new int[BINS];
        int[] rgb = new int[BINS];
        float[] sat = new float[BINS];
        float[] light = new float[BINS];
        float[] hueDeg = new float[BINS];
        float[] hsl = new float[3];
        int m = 0, maxPop = 0;
        for (int bin = 0; bin < BINS; bin++) {
            int c = count[bin];
            if (c == 0) continue;
            int color = (((sumR[bin] / c) & 0xFF) << 16)
                    | (((sumG[bin] / c) & 0xFF) << 8)
                    | ((sumB[bin] / c) & 0xFF);
            rgbToHsl(color, hsl);
            // The prompt's swatch filter: drop pure white/grey/black and near-extremes.
            if (hsl[1] < 0.22f || hsl[2] < 0.16f || hsl[2] > 0.84f) continue;
            rgb[m] = color;
            pop[m] = c;
            sat[m] = hsl[1];
            light[m] = hsl[2];
            hueDeg[m] = hsl[0] * 360f;
            if (c > maxPop) maxPop = c;
            m++;
        }
        if (m == 0) return fb;

        int primaryIdx = -1;
        Target[] pairTargets = {VIBRANT, LIGHT_VIBRANT, DOMINANT};
        for (Target target : pairTargets) {
            int idx = bestForTarget(target, m, pop, maxPop, sat, light);
            if (idx >= 0) {
                primaryIdx = idx;
                break;
            }
        }
        if (primaryIdx < 0) return fb;

        int primary = normalizeForOled(rgb[primaryIdx]);
        float[] pHsl = new float[3];
        rgbToHsl(primary, pHsl);
        float pHue = pHsl[0] * 360f;

        int secondaryIdx = -1;
        for (int i = 0; i < m; i++) {
            if (i == primaryIdx) continue;
            float d = Math.abs(hueDeg[i] - pHue);
            if (d > 180f) d = 360f - d;
            if (d >= 30f) {
                secondaryIdx = i;
                break;
            }
        }
        int secondary;
        if (secondaryIdx >= 0) {
            secondary = normalizeForOled(rgb[secondaryIdx]);
        } else {
            secondary = normalizeForOled(shiftHue(primary, 48f));
        }
        return new AppGradientPair(primary, secondary);
    }

    /** Rotate a colour's hue by {@code deltaDegrees}, keeping its saturation and lightness. */
    static int shiftHue(int color, float deltaDegrees) {
        float[] hsl = new float[3];
        rgbToHsl(color, hsl);
        float h = (((hsl[0] * 360f + deltaDegrees) % 360f) + 360f) % 360f / 360f;
        return 0xFF000000 | hslToRgb(h, hsl[1], hsl[2]);
    }

    /** A calm coral pair used before the first real artwork is read. */
    static AppGradientPair fallbackPair() {
        return new AppGradientPair(normalizeForOled(FALLBACK),
                normalizeForOled(shiftHue(FALLBACK, 48f)));
    }

    /**
     * Anti-washout clamp: saturation 0.64..0.94, lightness 0.42..0.56, then step lightness down
     * 0.04 towards 0.32 while relative luminance stays above 0.36 (at most 6 steps).
     */
    static int normalizeForOled(int color) {
        float[] hsl = new float[3];
        rgbToHsl(color, hsl);
        hsl[1] = clamp(hsl[1], 0.64f, 0.94f);
        hsl[2] = clamp(hsl[2], 0.42f, 0.56f);
        int out = hslToRgb(hsl[0], hsl[1], hsl[2]);
        int guard = 0;
        while (relativeLuminance(out) > 0.36 && guard < 6) {
            hsl[2] = Math.max(0.32f, hsl[2] - 0.04f);
            out = hslToRgb(hsl[0], hsl[1], hsl[2]);
            guard++;
        }
        return 0xFF000000 | (out & 0xFFFFFF);
    }

    /**
     * Tone a raw dynamic accent down toward silver-white: the app's hue survives but saturation
     * drops to a pastel range and lightness rises to a soft silver sheen, so the wave, dock rim,
     * indicator dots and arc glow stay calm on a dark OLED screen instead of glaring.
     */
    static int softenTowardSilver(int color) {
        float[] hsl = new float[3];
        rgbToHsl(color, hsl);
        hsl[1] = Math.min(hsl[1] * 0.60f, 0.50f);
        hsl[2] = clamp(hsl[2] + (0.72f - hsl[2]) * 0.42f, 0.52f, 0.72f);
        return 0xFF000000 | hslToRgb(hsl[0], hsl[1], hsl[2]);
    }

    /** Linearized-sRGB relative luminance used by the anti-washout guard. */
    static double relativeLuminance(int color) {
        double r = linearize(((color >> 16) & 0xFF) / 255.0);
        double g = linearize(((color >> 8) & 0xFF) / 255.0);
        double b = linearize((color & 0xFF) / 255.0);
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    private static double linearize(double c) {
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    /** RGB int -> HSL (hue 0..1, saturation 0..1, lightness 0..1), stored in {@code out}. */
    static void rgbToHsl(int color, float[] out) {
        float r = ((color >> 16) & 0xFF) / 255f;
        float g = ((color >> 8) & 0xFF) / 255f;
        float b = (color & 0xFF) / 255f;
        float max = Math.max(r, Math.max(g, b));
        float min = Math.min(r, Math.min(g, b));
        float h, s;
        float l = (max + min) * 0.5f;
        if (max == min) {
            h = 0f;
            s = 0f;
        } else {
            float d = max - min;
            s = l > 0.5f ? d / (2f - max - min) : d / (max + min);
            if (max == r) h = (g - b) / d + (g < b ? 6f : 0f);
            else if (max == g) h = (b - r) / d + 2f;
            else h = (r - g) / d + 4f;
            h /= 6f;
        }
        out[0] = h;
        out[1] = s;
        out[2] = l;
    }

    /** HSL (hue 0..1, saturation/lightness 0..1) -> opaque RGB int. */
    static int hslToRgb(float h, float s, float l) {
        float r, g, b;
        if (s == 0f) {
            r = g = b = l;
        } else {
            float q = l < 0.5f ? l * (1f + s) : l + s - l * s;
            float p = 2f * l - q;
            r = hue2rgb(p, q, h + 1f / 3f);
            g = hue2rgb(p, q, h);
            b = hue2rgb(p, q, h - 1f / 3f);
        }
        int ir = clamp((int) Math.round(r * 255f), 0, 255);
        int ig = clamp((int) Math.round(g * 255f), 0, 255);
        int ib = clamp((int) Math.round(b * 255f), 0, 255);
        return (ir << 16) | (ig << 8) | ib;
    }

    private static float hue2rgb(float p, float q, float t) {
        if (t < 0f) t += 1f;
        if (t > 1f) t -= 1f;
        if (t < 1f / 6f) return p + (q - p) * 6f * t;
        if (t < 1f / 2f) return q;
        if (t < 2f / 3f) return p + (q - p) * (2f / 3f - t) * 6f;
        return p;
    }

    private static float clamp(float v, float low, float high) {
        return v < low ? low : (v > high ? high : v);
    }

    private static int clamp(int v, int low, int high) {
        return v < low ? low : (v > high ? high : v);
    }
}
