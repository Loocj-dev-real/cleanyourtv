package com.gathin.tvhome;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

/**
 * Full-screen pure-code OLED flowing dot-matrix backdrop (oled_dot_matrix).
 *
 * A sharp 52x30 dot grid on deep OLED black, with two crossing domain-warped sine ribbons and a
 * slow diagonal glint in the focused app's accent. Paints, the left scrim shader and the banded
 * point buffers are built once; onDraw allocates nothing. Dots are batched by brightness band and
 * drawn with drawPoints, which turns 1560 per-frame circle calls into 16 batched calls so the
 * backdrop stays smooth on a 1 GB TV. The animation pauses when Home loses focus/window focus and
 * after 45 s without remote input, keeping the accumulated phase so it resumes on the same curve
 * instead of jumping.
 */
public class OledDotMatrixView extends View {

    private static final int COLS = OledWave.COLS;
    private static final int ROWS = OledWave.ROWS;
    private static final long IDLE_TIMEOUT_MS = OledWave.IDLE_TIMEOUT_MS;
    private static final int BANDS = 16;
    private static final int MAX_POINTS = COLS * ROWS * 2;

    private final Paint pointPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint leftScrimPaint = new Paint();
    private final int bgColor = OledWave.BACKGROUND;
    private final OledWave.Frame waveFrame = new OledWave.Frame();

    /** One preallocated x,y buffer per brightness band; bandCounts counts floats, not points. */
    private final float[][] bandPoints = new float[BANDS][MAX_POINTS];
    private final int[] bandCounts = new int[BANDS];
    private final int[] bandColors = new int[BANDS];
    private final float[] bandWidths = new float[BANDS];

    private float cellW;
    private float cellH;
    private float minR;
    private float maxR;

    private int accentColor = DynamicColors.FALLBACK;
    /** Activity resumed (MainActivity onResume/onPause); window focus is tracked separately by the view. */
    private boolean active = true;
    private boolean isAnimating;
    private double accumulatedTimeSec;
    private long lastFrameNanos;

    private final Runnable idleFreeze = this::pauseAnimation;

    public OledDotMatrixView(Context context, AttributeSet attrs) {
        super(context, attrs);
        pointPaint.setStyle(Paint.Style.STROKE);
        pointPaint.setStrokeCap(Paint.Cap.ROUND);
        leftScrimPaint.setStyle(Paint.Style.FILL);
        setFocusable(false);
        setClickable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void setAccentColor(int color) {
        int rgb = color | 0xFF000000;
        if (rgb == accentColor) return;
        accentColor = rgb;
        rebuildBandStyles();
        if (!isAnimating) invalidate();
    }

    /** Sidebar text protection: a narrow left-only scrim, leaving the dot wave right of it crisp. */
    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w <= 0 || h <= 0) {
            cellW = cellH = minR = maxR = 0f;
            leftScrimPaint.setShader(null);
            return;
        }
        cellW = w / (float) COLS;
        cellH = h / (float) ROWS;
        float minCell = Math.min(cellW, cellH);
        minR = minCell * 0.075f;
        maxR = minCell * 0.225f;
        rebuildBandStyles();
        leftScrimPaint.setShader(new LinearGradient(
                0f, 0f, w * 0.36f, 0f,
                new int[]{0xCD050608, 0x73050608, 0x00050608},
                new float[]{0f, 0.55f, 1f},
                Shader.TileMode.CLAMP));
    }

    /** One colour and stroke width per band: band centre crest drives both. */
    private void rebuildBandStyles() {
        for (int i = 0; i < BANDS; i++) {
            float crest = (i + 0.5f) / BANDS;
            bandColors[i] = OledWave.dotColor(crest, accentColor);
            bandWidths[i] = 2f * OledWave.dotRadius(minR, maxR, crest);
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        lastFrameNanos = System.nanoTime();
        removeCallbacks(idleFreeze);
        // The window focus callback starts the loop once Home is actually in front.
        if (active && hasWindowFocus()) resumeAnimation();
    }

    @Override
    protected void onDetachedFromWindow() {
        pauseAnimation();
        removeCallbacks(idleFreeze);
        super.onDetachedFromWindow();
    }

    @Override
    public void onWindowFocusChanged(boolean hasWindowFocus) {
        super.onWindowFocusChanged(hasWindowFocus);
        if (hasWindowFocus && active) resumeAnimation();
        else pauseAnimation();
    }

    /** MainActivity onResume/onPause: a resumed but unfocused Home (a dialog) stays frozen. */
    void setActive(boolean on) {
        active = on;
        if (on && hasWindowFocus()) resumeAnimation();
        else pauseAnimation();
    }

    void pauseAnimation() {
        if (!isAnimating) {
            removeCallbacks(idleFreeze);
            return;
        }
        isAnimating = false;
        lastFrameNanos = 0L;
        removeCallbacks(idleFreeze);
    }

    void resumeAnimation() {
        if (isAnimating || !active || !hasWindowFocus()) return;
        isAnimating = true;
        lastFrameNanos = System.nanoTime();
        removeCallbacks(idleFreeze);
        postDelayed(idleFreeze, IDLE_TIMEOUT_MS);
        postInvalidateOnAnimation();
    }

    /** A remote key/D-pad press wakes the wave and restarts the 45 s idle countdown. */
    void onUserInteraction() {
        removeCallbacks(idleFreeze);
        if (!active || !hasWindowFocus()) return;
        if (!isAnimating) resumeAnimation();
        else postDelayed(idleFreeze, IDLE_TIMEOUT_MS);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawColor(bgColor);
        if (cellW <= 0f || cellH <= 0f) return;

        if (isAnimating && lastFrameNanos != 0L) {
            long now = System.nanoTime();
            accumulatedTimeSec = OledWave.advanceSeconds(accumulatedTimeSec, lastFrameNanos, now, true);
            lastFrameNanos = now;
        }
        final double t = accumulatedTimeSec;
        waveFrame.update(t);
        for (int i = 0; i < BANDS; i++) bandCounts[i] = 0;

        for (int r = 0; r < ROWS; r++) {
            double ny = r / (double) ROWS;
            float cy = (r + 0.5f) * cellH;
            for (int c = 0; c < COLS; c++) {
                double nx = c / (double) COLS;
                float cx = (c + 0.5f) * cellW;
                float crest = OledWave.dampedCrest(nx, ny, waveFrame.crest(c, r, t));
                int band = (int) (crest * BANDS);
                if (band < 0) band = 0;
                else if (band >= BANDS) band = BANDS - 1;
                int idx = bandCounts[band];
                float[] pts = bandPoints[band];
                pts[idx] = cx;
                pts[idx + 1] = cy;
                bandCounts[band] = idx + 2;
            }
        }
        for (int i = 0; i < BANDS; i++) {
            int count = bandCounts[i];
            if (count == 0) continue;
            pointPaint.setColor(bandColors[i]);
            pointPaint.setStrokeWidth(bandWidths[i]);
            canvas.drawPoints(bandPoints[i], 0, count, pointPaint);
        }

        if (leftScrimPaint.getShader() != null) {
            canvas.drawRect(0f, 0f, getWidth() * 0.36f, getHeight(), leftScrimPaint);
        }

        if (isAnimating) postInvalidateOnAnimation();
    }
}
