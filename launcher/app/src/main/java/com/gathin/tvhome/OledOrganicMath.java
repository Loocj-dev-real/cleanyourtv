package com.gathin.tvhome;

/**
 * Android-free maths for the organic OLED dot-matrix backdrop. Keeping the field, the morphing
 * holes and the rotating spatial gradient here lets plain JVM tests pin the constants and the
 * geometry while the view itself only batches draw calls.
 *
 * Four metaballs and two shape-shifting holes drift on irrational-frequency Lissajous paths; nested
 * sine/cosine noise stirs the field; the primary&rarr;secondary gradient angle rotates slowly. The
 * field never repeats on a one-way wave, and a dot is skipped entirely when its intensity falls to
 * the OLED-black threshold, so the Mali GPU draws fewer points.
 */
final class OledOrganicMath {
    private OledOrganicMath() { }

    static final int COLS = 36;
    static final int ROWS = 20;

    static final float DOT_MIN_R_FACTOR = 0.088f;
    static final float DOT_MAX_R_FACTOR = 0.19f;
    static final float BASE_INTENSITY = 0.16f;
    static final float SKIP_INTENSITY = 0.03f;

    /** Calm drift scale (~3.3x slower than the original 52x29@24fps field). */
    static final double HOME_TIME_SCALE = 0.30;
    /** radians per second of the spatial gradient's slow rotation */
    static final double GRADIENT_ROTATION_RAD_PER_SEC = 0.032;
    static final int FPS_HOME = 12;
    static final int FPS_STANDBY = 8;
    static final float STANDBY_BRIGHTNESS = 0.65f;
    static final float STANDBY_TIME_SCALE = 0.55f;
    static final float SCRIM_END_FRACTION = 0.36f;

    static final int BLOB_COUNT = 4;
    static final int HOLE_COUNT = 2;
    static final int INTENSITY_LEVELS = 4;
    static final int COLOR_BANDS = 6;
    static final int GROUPS = INTENSITY_LEVELS * COLOR_BANDS;
    static final double MAX_FRAME_SECONDS = 0.08;

    /** Precomputed centres for one frame; reused every onDraw so nothing is allocated there. */
    static final class Frame {
        final float[] blobX = new float[BLOB_COUNT];
        final float[] blobY = new float[BLOB_COUNT];
        final float[] holeX = new float[HOLE_COUNT];
        final float[] holeY = new float[HOLE_COUNT];
        float t;
        float gCos;
        float gSin;
    }

    /** Accumulate a clamped delta of seconds, scaled for standby's slower flow. */
    static double advanceSeconds(double previous, long fromNanos, long toNanos,
                                 boolean running, double timeScale) {
        if (!running || fromNanos <= 0L) return previous;
        double dt = (toNanos - fromNanos) * 1e-9;
        if (dt < 0d) dt = 0d;
        if (dt > MAX_FRAME_SECONDS) dt = MAX_FRAME_SECONDS;
        return previous + dt * timeScale;
    }

    static float clamp(float v, float lo, float hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    static float smoothstep(float x) {
        float v = clamp(x, 0f, 1f);
        return v * v * (3f - 2f * v);
    }

    /** Fill the reusable frame with the four blobs, two holes and the gradient rotation for time t. */
    static void updateFrame(Frame f, double t) {
        float tf = (float) t;
        f.t = tf;
        f.blobX[0] = (float) (0.50 + 0.42 * Math.sin(t * 0.2317 + 0.4));
        f.blobY[0] = (float) (0.50 + 0.38 * Math.cos(t * 0.3141 + 1.1));
        f.blobX[1] = (float) (0.50 + 0.44 * Math.cos(t * 0.2921 + 2.1));
        f.blobY[1] = (float) (0.50 + 0.40 * Math.sin(t * 0.2178 + 0.7));
        f.blobX[2] = (float) (0.50 + 0.38 * Math.sin(t * 0.4142 + 4.2));
        f.blobY[2] = (float) (0.50 + 0.42 * Math.cos(t * 0.2718 + 3.4));
        f.blobX[3] = (float) (0.50 + 0.43 * Math.cos(t * 0.1918 + 5.1));
        f.blobY[3] = (float) (0.50 + 0.36 * Math.sin(t * 0.4112 + 1.8));
        f.holeX[0] = (float) (0.50 + 0.16 * Math.sin(t * 0.2317 + 0.8));
        f.holeY[0] = (float) (0.50 + 0.13 * Math.cos(t * 0.2921 + 1.9));
        f.holeX[1] = (float) (0.50 + 0.40 * Math.cos(t * 0.1918 + 3.7));
        f.holeY[1] = (float) (0.50 + 0.34 * Math.sin(t * 0.2718 + 0.5));
        f.gCos = (float) Math.cos(t * GRADIENT_ROTATION_RAD_PER_SEC);
        f.gSin = (float) Math.sin(t * GRADIENT_ROTATION_RAD_PER_SEC);
    }

    /** Combined field intensity for a normalised grid position, including the two OLED holes. */
    static float intensity(float nx, float ny, Frame f) {
        float energy = 0f;
        for (int i = 0; i < BLOB_COUNT; i++) {
            float dx = (nx - f.blobX[i]) * 1.55f;
            float dy = ny - f.blobY[i];
            energy += 0.095f / (dx * dx + dy * dy + 0.075f);
        }
        double ripple = 0.22 * Math.sin(nx * 5.2 + Math.cos(ny * 4.1 + f.t * 0.48) + f.t * 0.31)
                + 0.18 * Math.cos(ny * 5.6 - Math.sin(nx * 3.8 - f.t * 0.39) + f.t * 0.27);
        float raw = clamp((float) (energy + ripple - 0.85) / 1.35f, 0f, 1f);
        float glow = smoothstep(raw);

        float mask = 1f;
        for (int i = 0; i < HOLE_COUNT; i++) {
            float dx = (nx - f.holeX[i]) * 1.78f;
            float dy = ny - f.holeY[i];
            double ang = Math.atan2(dy, dx);
            double r = Math.sqrt(dx * dx + dy * dy);
            double rad = i == 0
                    ? 0.27 + 0.042 * Math.sin(3.0 * ang + f.t * 0.65)
                            + 0.028 * Math.cos(2.0 * ang - f.t * 0.45)
                    : 0.18 + 0.032 * Math.cos(3.0 * ang - f.t * 0.55);
            float hole = smoothstep(clamp((float) ((r - rad) / (i == 0 ? 0.12 : 0.11)), 0f, 1f));
            mask *= hole;
        }
        return (BASE_INTENSITY + (1f - BASE_INTENSITY) * glow) * mask;
    }

    /** Position along the rotating primary&rarr;secondary spatial gradient, 0..1. */
    static float gradientPosition(float nx, float ny, Frame f) {
        float warp = (float) (0.14 * Math.sin(nx * 3.4 - f.t * 0.25)
                * Math.cos(ny * 3.1 + f.t * 0.21));
        return clamp(0.5f + (nx - 0.5f) * f.gCos + (ny - 0.5f) * f.gSin + warp, 0f, 1f);
    }

    /** Which preallocated point buffer a dot with these values is batched into. */
    static int groupFor(float intensity, float gradientPosition) {
        int bi = (int) (intensity * INTENSITY_LEVELS);
        if (bi < 0) bi = 0;
        else if (bi >= INTENSITY_LEVELS) bi = INTENSITY_LEVELS - 1;
        int ci = (int) (gradientPosition * COLOR_BANDS);
        if (ci < 0) ci = 0;
        else if (ci >= COLOR_BANDS) ci = COLOR_BANDS - 1;
        return bi * COLOR_BANDS + ci;
    }
}
