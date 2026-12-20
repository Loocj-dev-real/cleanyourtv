package com.gathin.tvhome;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/**
 * Organic OLED dot-matrix backdrop (oled_dot_matrix): a pure black canvas with a 52x29 field of
 * hairline dots that flow in every direction. Four metaballs and two shape-shifting OLED holes on
 * irrational Lissajous paths stir the field, and a primary&rarr;secondary spatial gradient slowly
 * rotates across it. Dots are pre-batched into fixed buffers by brightness and gradient position:
 * {@code onDraw} allocates nothing and issues at most {@link OledOrganicMath#GROUPS} draw calls.
 *
 * The same view is reused by the Home standby overlay and the system DreamService; standby only
 * lowers the frame rate, brightness and time scale, and drops the left text-protection scrim.
 */
public class OledOrganicGradientDotView extends View {

    /** Notified on every interpolated frame so all focus surfaces move as one colour source. */
    interface OnGradientUpdated {
        void onGradientUpdated(int primary, int secondary);
    }

    private static final ArgbEvaluator EVALUATOR = new ArgbEvaluator();

    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint leftScrimPaint = new Paint();
    private final OledOrganicMath.Frame frame = new OledOrganicMath.Frame();

    private final float[][] groupPoints = new float[OledOrganicMath.GROUPS][OledOrganicMath.COLS * OledOrganicMath.ROWS * 2];
    private final int[] groupCount = new int[OledOrganicMath.GROUPS];
    private final int[] groupColor = new int[OledOrganicMath.GROUPS];
    private final float[] groupWidth = new float[OledOrganicMath.GROUPS];

    private float cellW;
    private float cellH;
    private float minR;
    private float maxR;

    private int primaryColor = OledGradientPresets.fallback().primary;
    private int secondaryColor = OledGradientPresets.fallback().secondary;
    private ValueAnimator colorAnimator;
    private OnGradientUpdated gradientListener;

    private boolean standby;
    private int targetFps = OledOrganicMath.FPS_HOME;
    private float brightnessScale = 1f;
    private double timeScale = 1d;

    private boolean active = true;
    private boolean isAnimating;
    private double accumulatedTimeSec;
    private long lastFrameNanos;

    private final Runnable frameRunnable = () -> {
        if (isAnimating && getVisibility() == VISIBLE) invalidate();
    };

    public OledOrganicGradientDotView(Context context, AttributeSet attrs) {
        super(context, attrs);
        dotPaint.setStyle(Paint.Style.STROKE);
        dotPaint.setStrokeCap(Paint.Cap.ROUND);
        leftScrimPaint.setStyle(Paint.Style.FILL);
        setFocusable(false);
        setClickable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void setOnGradientUpdated(OnGradientUpdated listener) {
        gradientListener = listener;
    }

    /** Apply a pair immediately, without animating (initial state and standby settle). */
    void setGradientPair(AppGradientPair pair) {
        cancelGradientAnimation();
        primaryColor = pair.primary;
        secondaryColor = pair.secondary;
        fireGradientUpdated();
        if (getVisibility() == VISIBLE) invalidate();
    }

    /** Backward-compatible single-colour entry point: the second colour is a +48 degree hue shift. */
    void setAccentColor(int color) {
        setGradientPair(new AppGradientPair(color, DynamicColors.shiftHue(color, 48f)));
    }

    /** Cross-fade to a new pair in {@code durationMs}; the update listener drives every synced surface. */
    void animateToGradient(AppGradientPair target, long durationMs) {
        cancelGradientAnimation();
        final int fromP = primaryColor;
        final int fromS = secondaryColor;
        if (durationMs <= 1L) {
            primaryColor = target.primary;
            secondaryColor = target.secondary;
            fireGradientUpdated();
            if (getVisibility() == VISIBLE) invalidate();
            return;
        }
        ValueAnimator anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(durationMs);
        anim.setInterpolator(new DecelerateInterpolator());
        anim.addUpdateListener(a -> {
            float f = (Float) a.getAnimatedValue();
            primaryColor = (Integer) EVALUATOR.evaluate(f, fromP, target.primary);
            secondaryColor = (Integer) EVALUATOR.evaluate(f, fromS, target.secondary);
            fireGradientUpdated();
            if (getVisibility() == VISIBLE) invalidate();
        });
        colorAnimator = anim;
        anim.start();
    }

    /** Stop a colour cross-fade; MainActivity settles onto its target pair afterwards. */
    void cancelGradientAnimation() {
        if (colorAnimator != null) {
            ValueAnimator anim = colorAnimator;
            colorAnimator = null;
            anim.cancel();
        }
    }

    private void fireGradientUpdated() {
        if (gradientListener != null) gradientListener.onGradientUpdated(primaryColor, secondaryColor);
    }

    /** Standby: 18 fps, 65% brightness, 0.55x time and no left scrim. */
    void setStandbyVisualMode(boolean enabled) {
        standby = enabled;
        targetFps = enabled ? OledOrganicMath.FPS_STANDBY : OledOrganicMath.FPS_HOME;
        brightnessScale = enabled ? OledOrganicMath.STANDBY_BRIGHTNESS : 1f;
        timeScale = enabled ? OledOrganicMath.STANDBY_TIME_SCALE : 1d;
        if (getVisibility() == VISIBLE) invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w <= 0 || h <= 0) {
            cellW = cellH = minR = maxR = 0f;
            leftScrimPaint.setShader(null);
            return;
        }
        cellW = w / (float) OledOrganicMath.COLS;
        cellH = h / (float) OledOrganicMath.ROWS;
        float minCell = Math.min(cellW, cellH);
        minR = minCell * OledOrganicMath.DOT_MIN_R_FACTOR;
        maxR = minCell * OledOrganicMath.DOT_MAX_R_FACTOR;
        leftScrimPaint.setShader(new LinearGradient(
                0f, 0f, w * OledOrganicMath.SCRIM_END_FRACTION, 0f,
                new int[]{0xBE000000, 0x58000000, 0x00000000},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        lastFrameNanos = System.nanoTime();
        if (active && hasWindowFocus() && getVisibility() == VISIBLE) resumeAnimation();
    }

    @Override
    protected void onDetachedFromWindow() {
        pauseAnimation();
        cancelGradientAnimation();
        super.onDetachedFromWindow();
    }

    @Override
    public void onWindowFocusChanged(boolean hasWindowFocus) {
        super.onWindowFocusChanged(hasWindowFocus);
        if (hasWindowFocus && active) resumeAnimation();
        else pauseAnimation();
    }

    void setActive(boolean on) {
        active = on;
        if (on && hasWindowFocus()) resumeAnimation();
        else pauseAnimation();
    }

    void pauseAnimation() {
        isAnimating = false;
        lastFrameNanos = 0L;
        removeCallbacks(frameRunnable);
    }

    void resumeAnimation() {
        if (isAnimating || !active || !hasWindowFocus()) return;
        isAnimating = true;
        lastFrameNanos = System.nanoTime();
        if (getVisibility() == VISIBLE) invalidate();
    }

    /** A remote key wakes the field and restarts its clock without a jump in phase. */
    void onUserInteraction() {
        if (!active || !hasWindowFocus()) return;
        if (!isAnimating) resumeAnimation();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawColor(Color.BLACK);
        if (cellW <= 0f || cellH <= 0f) return;

        long now = System.nanoTime();
        accumulatedTimeSec = OledOrganicMath.advanceSeconds(
                accumulatedTimeSec, lastFrameNanos, now, isAnimating, timeScale);
        lastFrameNanos = now;
        OledOrganicMath.updateFrame(frame, accumulatedTimeSec);

        for (int i = 0; i < OledOrganicMath.GROUPS; i++) groupCount[i] = 0;

        for (int r = 0; r < OledOrganicMath.ROWS; r++) {
            float ny = (r + 0.5f) / OledOrganicMath.ROWS;
            float cy = (r + 0.5f) * cellH;
            for (int c = 0; c < OledOrganicMath.COLS; c++) {
                float nx = (c + 0.5f) / OledOrganicMath.COLS;
                float intensity = OledOrganicMath.intensity(nx, ny, frame);
                if (intensity <= OledOrganicMath.SKIP_INTENSITY) continue;
                float gPos = OledOrganicMath.gradientPosition(nx, ny, frame);
                int group = OledOrganicMath.groupFor(intensity, gPos);
                int idx = groupCount[group];
                float[] pts = groupPoints[group];
                pts[idx] = (c + 0.5f) * cellW;
                pts[idx + 1] = cy;
                groupCount[group] = idx + 2;
            }
        }

        int pR = Color.red(primaryColor), pG = Color.green(primaryColor), pB = Color.blue(primaryColor);
        int sR = Color.red(secondaryColor), sG = Color.green(secondaryColor), sB = Color.blue(secondaryColor);
        for (int g = 0; g < OledOrganicMath.GROUPS; g++) {
            int count = groupCount[g];
            if (count == 0) continue;
            int bi = g / OledOrganicMath.COLOR_BANDS;
            int ci = g % OledOrganicMath.COLOR_BANDS;
            float strength = ((bi + 0.5f) / OledOrganicMath.INTENSITY_LEVELS) * brightnessScale;
            float gPos = (ci + 0.5f) / OledOrganicMath.COLOR_BANDS;
            groupColor[g] = 0xFF000000
                    | (mix(pR, sR, gPos, strength) << 16)
                    | (mix(pG, sG, gPos, strength) << 8)
                    | mix(pB, sB, gPos, strength);
            groupWidth[g] = 2f * (minR + (maxR - minR)
                    * ((bi + 0.5f) / OledOrganicMath.INTENSITY_LEVELS));
            dotPaint.setColor(groupColor[g]);
            dotPaint.setStrokeWidth(groupWidth[g]);
            canvas.drawPoints(groupPoints[g], 0, count, dotPaint);
        }

        if (!standby && leftScrimPaint.getShader() != null) {
            canvas.drawRect(0f, 0f, getWidth() * OledOrganicMath.SCRIM_END_FRACTION,
                    getHeight(), leftScrimPaint);
        }

        if (isAnimating && getVisibility() == VISIBLE) {
            postDelayed(frameRunnable, 1000L / Math.max(12, Math.min(60, targetFps)));
        }
    }

    private static int mix(int from, int to, float position, float strength) {
        float v = (from * (1f - position) + to * position) * strength;
        int i = (int) v;
        return i < 0 ? 0 : (i > 255 ? 255 : i);
    }
}
