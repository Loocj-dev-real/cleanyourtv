package com.gathin.tvhome;

/**
 * Pure-Java maths for the OLED flowing dot-matrix background.
 *
 * Kept free of Android imports so the wave formula, the time accumulation clamp and the
 * anti-washout colour rules can be checked in plain JVM tests.
 *
 * The backdrop is a slow crossing of two ribbons plus a narrow diagonal glint that travels across
 * the screen every few seconds. The second ribbon and the glint are what make the field feel alive
 * without a flash or a jump. {@link Frame} folds each ribbon into a column term and a row term and
 * adds them with the sine addition identity, so per-dot work is only multiplies and one sqrt: no
 * trig and no pow inside the 52x30 loop. That keeps a 1 GB TV at a steady frame rate.
 */
final class OledWave {
    private OledWave() { }

    static final int COLS = 52;
    static final int ROWS = 30;
    static final int BACKGROUND = 0xFF050608;
    static final int FALLBACK_ACCENT = 0xFFE84A5F;
    static final long IDLE_TIMEOUT_MS = 45_000L;
    static final double MAX_FRAME_SECONDS = 0.05;

    /** Full reference formula; the view uses {@link Frame}, which answers nearly the same values. */
    static double crest(double nx, double ny, double t) {
        double u = (nx - 0.5) * 2.0;
        double v = (ny - 0.5) * 2.0;
        double warpX = 0.55 * Math.sin(v * 1.9 + t * 0.43) + 0.28 * Math.cos(u * 1.4 - t * 0.271);
        double warpY = 0.50 * Math.cos(u * 1.8 - t * 0.347) + 0.25 * Math.sin(v * 1.5 + t * 0.561);
        double warp2 = 0.36 * Math.sin(u * 2.05 + t * 0.33) + 0.28 * Math.cos(v * 1.65 - t * 0.27);

        double phase = (u + warpX) * 1.65 - (v + warpY) * 1.35 - t * 0.78;
        double ribbon = Math.pow(0.5 + 0.5 * Math.sin(phase), 2.4);

        double phase2 = (v * 1.75 - u * 1.05) + warp2 * 1.25 + t * 0.52;
        double ribbon2 = Math.pow(0.5 + 0.5 * Math.sin(phase2), 3.2);
        double base = ribbon + ribbon2 * (0.40 + 0.25 * ribbon);
        base *= 0.92 + 0.10 * Math.sin(t * 0.37);
        if (base > 1.0) base = 1.0;

        double band = Math.sin((nx * 1.25 + ny * 0.85) * Math.PI - t * 0.85);
        double b2 = band * band;
        double b4 = b2 * b2;
        double b8 = b4 * b4;
        double glint = b8 * b8;
        double value = base + glint * (0.18 + 0.42 * base);
        return value > 1.0 ? 1.0 : value;
    }

    /** Damp the wave behind the left text block (clock, date, app name) so it stays crisp. */
    static float dampedCrest(double nx, double ny, double crest) {
        double value = nx < 0.42 && ny < 0.62 ? crest * 0.58 : crest;
        return (float) value;
    }

    static float dotRadius(float minR, float maxR, float crest) {
        return minR + (maxR - minR) * crest;
    }

    /** Dot colour for the current crest and synced accent colour; pure ints, no allocations. */
    static int dotColor(float crest, int accentColor) {
        int midGray = (int) (18f + 62f * crest);
        float mix = (crest - 0.18f) / 0.82f;
        if (mix < 0f) mix = 0f;
        else if (mix > 1f) mix = 1f;
        int ar = (accentColor >> 16) & 0xFF;
        int ag = (accentColor >> 8) & 0xFF;
        int ab = accentColor & 0xFF;
        int cr = clampChannel((int) (midGray * (1f - mix) + ar * mix));
        int cg = clampChannel((int) (midGray * (1f - mix) + ag * mix));
        int cb = clampChannel((int) (midGray * (1f - mix) + ab * mix));
        return 0xFF000000 | (cr << 16) | (cg << 8) | cb;
    }

    private static int clampChannel(int v) {
        return v < 0 ? 0 : (v > 255 ? 255 : v);
    }

    /**
     * Advance the accumulated phase by one frame, clamped to [0, 0.05] s, or leave it unchanged
     * while paused. Keeping the accumulated value is what lets resume continue without a phase jump.
     */
    static double advanceSeconds(double accumulatedSeconds, long lastFrameNanos, long nowNanos, boolean animating) {
        if (!animating || lastFrameNanos == 0L) return accumulatedSeconds;
        double dt = (nowNanos - lastFrameNanos) * 1e-9;
        if (dt < 0.0) dt = 0.0;
        if (dt > MAX_FRAME_SECONDS) dt = MAX_FRAME_SECONDS;
        return accumulatedSeconds + dt;
    }

    /**
     * Per-frame cache for the two ribbons and the glint. Each phase is split into a column term and
     * a row term; {@link #update(double)} builds their sines and cosines, then {@link #crest(int,
     * int, double)} only combines them. No allocations after construction.
     */
    static final class Frame {
        private final float[] sinPCol = new float[COLS];
        private final float[] cosPCol = new float[COLS];
        private final float[] sinQCol = new float[COLS];
        private final float[] cosQCol = new float[COLS];
        private final float[] sinPRow = new float[ROWS];
        private final float[] cosPRow = new float[ROWS];
        private final float[] sinQRow = new float[ROWS];
        private final float[] cosQRow = new float[ROWS];
        private final float[] glintSinCol = new float[COLS];
        private final float[] glintCosCol = new float[COLS];
        private final float[] glintSinRow = new float[ROWS];
        private final float[] glintCosRow = new float[ROWS];
        private float breath;

        Frame() {
            // The glint's column term never depends on time, so build it once.
            for (int c = 0; c < COLS; c++) {
                double nx = c / (double) COLS;
                double a = nx * 1.25 * Math.PI;
                glintSinCol[c] = (float) Math.sin(a);
                glintCosCol[c] = (float) Math.cos(a);
            }
        }

        void update(double t) {
            // Primary ribbon: phase = Pcol(c,t) + Prow(r,t).
            // Ribbon 2:    phase2 = Qcol(c,t) + Qrow(r,t).
            for (int c = 0; c < COLS; c++) {
                double u = (c / (double) COLS - 0.5) * 2.0;
                double warpXCol = 1.65 * 0.28 * Math.cos(u * 1.4 - t * 0.271);
                double warpYCol = 1.35 * 0.50 * Math.cos(u * 1.8 - t * 0.347);
                double pcol = u * 1.65 + warpXCol - warpYCol;
                double warp2Col = 1.25 * 0.36 * Math.sin(u * 2.05 + t * 0.33);
                double qcol = -u * 1.05 + warp2Col;
                sinPCol[c] = (float) Math.sin(pcol);
                cosPCol[c] = (float) Math.cos(pcol);
                sinQCol[c] = (float) Math.sin(qcol);
                cosQCol[c] = (float) Math.cos(qcol);
            }
            double glintTime = t * 0.85;
            for (int r = 0; r < ROWS; r++) {
                double v = (r / (double) ROWS - 0.5) * 2.0;
                double warpXRow = 1.65 * 0.55 * Math.sin(v * 1.9 + t * 0.43);
                double warpYRow = 1.35 * 0.25 * Math.sin(v * 1.5 + t * 0.561);
                double prow = warpXRow - v * 1.35 - warpYRow - t * 0.78;
                double warp2Row = 1.25 * 0.28 * Math.cos(v * 1.65 - t * 0.27);
                double qrow = v * 1.75 + warp2Row + t * 0.52;
                sinPRow[r] = (float) Math.sin(prow);
                cosPRow[r] = (float) Math.cos(prow);
                sinQRow[r] = (float) Math.sin(qrow);
                cosQRow[r] = (float) Math.cos(qrow);

                double ny = r / (double) ROWS;
                double b = ny * 0.85 * Math.PI - glintTime;
                glintSinRow[r] = (float) Math.sin(b);
                glintCosRow[r] = (float) Math.cos(b);
            }
            breath = (float) (0.92 + 0.10 * Math.sin(t * 0.37));
        }

        float crest(int c, int r, double t) {
            float sin1 = sinPCol[c] * cosPRow[r] + cosPCol[c] * sinPRow[r];
            float s1 = 0.5f + 0.5f * sin1;
            float ribbon = s1 * s1 * (float) Math.sqrt(s1); // ~s^2.5, far cheaper than Math.pow
            float sin2 = sinQCol[c] * cosQRow[r] + cosQCol[c] * sinQRow[r];
            float s2 = 0.5f + 0.5f * sin2;
            float ribbon2 = s2 * s2 * s2; // ~s^3 (reference 3.2)
            float base = ribbon + ribbon2 * (0.40f + 0.25f * ribbon);
            base *= breath;
            if (base > 1f) base = 1f;

            float band = glintSinCol[c] * glintCosRow[r] + glintCosCol[c] * glintSinRow[r];
            float g2 = band * band;
            float g4 = g2 * g2;
            float g8 = g4 * g4;
            float glint = g8 * g8;
            float value = base + glint * (0.18f + 0.42f * base);
            return value > 1f ? 1f : value;
        }
    }
}
