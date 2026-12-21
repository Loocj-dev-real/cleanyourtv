package com.gathin.tvhome;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Circular-arc hero logo carousel (arc_carousel).
 *
 * The focused app's logo sits at the apex (offset 0, scale 1, alpha 1) with a thin accent rim and
 * glow; its neighbours at -2..+2 curve down along the arc, shrink and fade. A D-pad focus move
 * animates the whole arc smoothly in either direction. Artwork is pre-rendered bitmaps and onDraw
 * allocates nothing.
 */
public class ArcCarouselView extends View {

    private static final int MAX_SLOTS = 10;
    private static final float VISIBLE_MARGIN = 2.38f;
    private static final long FOCUS_ANIM_MS = 300L;

    private static final DecelerateInterpolator EASE = new DecelerateInterpolator(1.5f);

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bitmapPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF artDst = new RectF();

    private final float density;
    private final float radiusPx;
    private final float baseW;
    private final float baseH;
    private final float pad;
    private final float corner;
    private final float artW;
    private final float artH;

    private AppAdapter adapter;
    private int focusedPosition = -1;
    private float displayedPosition = 0f;
    private float targetPosition = 0f;
    private ValueAnimator focusAnimator;
    private long focusAnimMs = FOCUS_ANIM_MS;

    private int accentColor = DynamicColors.FALLBACK;
    /** The focused app's extracted pair; only its primary drives the apex glow and crisp rim. */
    private AppGradientPair gradientPair = OledGradientPresets.fallback();
    private final Map<String, Bitmap> artCache = new HashMap<>();
    private final int[] slotIndex = new int[MAX_SLOTS];
    private final String[] slotKey = new String[MAX_SLOTS];
    private final Bitmap[] slotBitmap = new Bitmap[MAX_SLOTS];
    private int slotCount;

    public ArcCarouselView(Context context, AttributeSet attrs) {
        super(context, attrs);
        density = context.getResources().getDisplayMetrics().density;
        radiusPx = ArcCarouselMath.radiusPx(density);
        baseW = 155f * density;
        baseH = 88f * density;
        pad = 6f * density;
        corner = 12f * density;
        artW = Math.max(1f, baseW - 2f * pad);
        artH = Math.max(1f, baseH - 2f * pad);

        fillPaint.setStyle(Paint.Style.FILL);
        rimPaint.setStyle(Paint.Style.STROKE);
        glowPaint.setStyle(Paint.Style.STROKE);
        bitmapPaint.setFilterBitmap(true);
        setFocusable(false);
        setClickable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void bindAdapter(AppAdapter a) {
        adapter = a;
        clearArtCache();
        focusedPosition = -1;
        slotCount = 0;
        displayedPosition = targetPosition = 0f;
        cancelFocusAnimator();
    }

    void setAnimateDuration(long durationMs) {
        focusAnimMs = Math.max(1L, durationMs);
    }

    void setAccentColor(int color) {
        int rgb = color | 0xFF000000;
        if (rgb == accentColor) return;
        accentColor = rgb;
        if (getVisibility() == VISIBLE) invalidate();
    }

    /** Sync from the one focus-colour source: the primary feeds the apex glow and rim. */
    void setGradientPair(AppGradientPair pair) {
        gradientPair = pair;
        setAccentColor(pair.primary);
    }

    AppGradientPair getGradientPair() {
        return gradientPair;
    }

    void setShown(boolean shown) {
        int want = shown ? VISIBLE : GONE;
        if (getVisibility() == want) return;
        setVisibility(want);
        if (shown && slotCount > 0) invalidate();
    }

    /** Adapter reloaded (install/update/removal): refresh artwork and keep the current focus index. */
    void onAdapterChanged() {
        clearArtCache();
        if (adapter == null) return;
        int count = adapter.appCount();
        if (count <= 0) {
            focusedPosition = -1;
            targetPosition = displayedPosition = 0f;
            slotCount = 0;
            cancelFocusAnimator();
            invalidate();
            return;
        }
        int pos = focusedPosition >= 0 ? Math.min(focusedPosition, count - 1) : 0;
        focusedPosition = pos;
        targetPosition = displayedPosition = pos;
        cancelFocusAnimator();
        if (getVisibility() == VISIBLE) rebuildSlots(pos, pos);
        invalidate();
    }

    void setFocusedPosition(int position, boolean animate) {
        if (adapter == null) return;
        int count = adapter.appCount();
        if (position < 0 || position >= count) return;
        if (position == focusedPosition && position == targetPosition && slotCount > 0) return;
        focusedPosition = position;
        float from = displayedPosition;
        float to = position;
        cancelFocusAnimator();
        if (!animate || Math.abs(to - from) > 3.01f || Math.abs(to - from) < 0.001f) {
            displayedPosition = to;
            targetPosition = to;
            rebuildSlots(to, to);
            invalidate();
            return;
        }
        targetPosition = to;
        rebuildSlots(Math.min(from, to), Math.max(from, to));
        final ValueAnimator anim = ValueAnimator.ofFloat(from, to);
        anim.setDuration(focusAnimMs);
        anim.setInterpolator(EASE);
        anim.addUpdateListener(a -> {
            displayedPosition = (Float) a.getAnimatedValue();
            if (getVisibility() == VISIBLE) invalidate();
        });
        anim.addListener(new AnimatorListenerAdapter() {
            private boolean canceled;

            @Override public void onAnimationCancel(Animator animation) {
                canceled = true;
            }

            @Override public void onAnimationEnd(Animator animation) {
                if (focusAnimator == animation) focusAnimator = null;
                if (canceled) return;
                displayedPosition = targetPosition;
                rebuildSlots(displayedPosition, displayedPosition);
                if (getVisibility() == VISIBLE) invalidate();
            }
        });
        focusAnimator = anim;
        anim.start();
    }

    /** A remote key/D-pad press; the carousel is static between focus moves so only a live move wakes. */
    void onUserInteraction() {
        if (getVisibility() == VISIBLE && slotCount > 0 && focusAnimator == null) {
            // Nothing continuously animates while idle; this hook lets MainActivity wake both views together.
        }
    }

    void pauseAnimation() {
        cancelFocusAnimator();
        displayedPosition = targetPosition;
        if (adapter != null && focusedPosition >= 0) {
            rebuildSlots(displayedPosition, displayedPosition);
            invalidate();
        }
    }

    void resumeAnimation() {
        if (getVisibility() == VISIBLE) {
            if (slotCount == 0 && adapter != null && adapter.appCount() > 0 && focusedPosition >= 0) {
                rebuildSlots(displayedPosition, displayedPosition);
            }
            if (slotCount > 0) invalidate();
        }
    }

    boolean hasSlots() {
        return slotCount > 0;
    }

    int cachedArtCount() {
        return artCache.size();
    }

    void trimMemory() {
        cancelFocusAnimator();
        displayedPosition = targetPosition;
        clearArtCache();
        slotCount = 0;
        invalidate();
    }

    private void cancelFocusAnimator() {
        if (focusAnimator != null) {
            ValueAnimator anim = focusAnimator;
            focusAnimator = null;
            anim.cancel();
        }
    }

    private void clearArtCache() {
        for (int i = 0; i < MAX_SLOTS; i++) {
            slotIndex[i] = 0;
            slotKey[i] = null;
            slotBitmap[i] = null;
        }
        slotCount = 0;
        for (Bitmap b : artCache.values()) {
            if (b != null && !b.isRecycled()) b.recycle();
        }
        artCache.clear();
    }

    private void rebuildSlots(float minPos, float maxPos) {
        if (adapter == null) {
            clearArtCache();
            return;
        }
        int count = adapter.appCount();
        if (count <= 0) {
            clearArtCache();
            return;
        }
        int lo = Math.max(0, (int) Math.ceil(minPos - VISIBLE_MARGIN));
        int hi = Math.min(count - 1, (int) Math.floor(maxPos + VISIBLE_MARGIN));
        if (hi - lo + 1 > MAX_SLOTS) hi = lo + MAX_SLOTS - 1;
        int n = 0;
        if (hi >= lo) {
            for (int idx = lo; idx <= hi; idx++) {
                String key = adapter.keyAt(idx);
                Bitmap bmp = key == null ? null : bitmapFor(idx, key);
                slotIndex[n] = idx;
                slotKey[n] = key;
                slotBitmap[n] = bmp;
                n++;
            }
        }
        for (int i = n; i < MAX_SLOTS; i++) {
            slotIndex[i] = 0;
            slotKey[i] = null;
            slotBitmap[i] = null;
        }
        slotCount = n;

        if (!artCache.isEmpty()) {
            Iterator<Map.Entry<String, Bitmap>> it = artCache.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<String, Bitmap> e = it.next();
                boolean used = false;
                for (int i = 0; i < slotCount; i++) {
                    if (e.getKey().equals(slotKey[i])) {
                        used = true;
                        break;
                    }
                }
                if (!used) {
                    Bitmap b = e.getValue();
                    it.remove();
                    if (b != null && !b.isRecycled()) b.recycle();
                }
            }
        }
    }

    private Bitmap bitmapFor(int index, String key) {
        Bitmap cached = artCache.get(key);
        if (cached != null && !cached.isRecycled()) return cached;
        Drawable d = adapter.artworkAt(index);
        if (d == null) return null;
        try {
            if (d.getConstantState() != null) {
                d = d.getConstantState().newDrawable(getResources()).mutate();
            }
        } catch (Exception ignored) {
            // draw the original when it cannot be copied
        }
        int bw = Math.max(1, Math.round(artW));
        int bh = Math.max(1, Math.round(artH));
        Bitmap bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        int iw = d.getIntrinsicWidth();
        int ih = d.getIntrinsicHeight();
        if (iw <= 0 || ih <= 0) {
            d.setBounds(0, 0, bw, bh);
        } else {
            float scale = Math.min(bw / (float) iw, bh / (float) ih);
            int dw = Math.max(1, Math.round(iw * scale));
            int dh = Math.max(1, Math.round(ih * scale));
            int left = (bw - dw) / 2;
            int top = (bh - dh) / 2;
            d.setBounds(left, top, left + dw, top + dh);
        }
        d.draw(c);
        artCache.put(key, bmp);
        return bmp;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (adapter == null || slotCount == 0) return;
        float cx = getWidth() * 0.72f;
        float cy = getHeight() * 0.35f;
        for (int pass = 0; pass < 3; pass++) {
            for (int i = 0; i < slotCount; i++) {
                Bitmap bmp = slotBitmap[i];
                if (bmp == null || bmp.isRecycled()) continue;
                float rel = slotIndex[i] - displayedPosition;
                float absRel = Math.abs(rel);
                if (absRel > VISIBLE_MARGIN) continue;
                int band = absRel > 1.25f ? 0 : (absRel > 0.35f ? 1 : 2);
                if (band != pass) continue;
                drawCard(canvas, bmp, rel, cx, cy);
            }
        }
    }

    private void drawCard(Canvas canvas, Bitmap bmp, float rel, float cx, float cy) {
        float scale = ArcCarouselMath.scale(rel);
        float alpha = ArcCarouselMath.alpha(rel);
        if (alpha <= 0.001f) return;
        float absRel = Math.abs(rel);
        // The apex card grows a little so the focused logo reads as the hero, not another bead.
        float focus = Math.max(0f, 1f - absRel);
        scale *= 1f + 0.09f * focus * focus;
        float offsetX = ArcCarouselMath.offsetX(rel, radiusPx, ArcCarouselMath.ANGLE_STEP_DEG);
        float offsetY = ArcCarouselMath.offsetY(rel, radiusPx, ArcCarouselMath.ANGLE_STEP_DEG);
        float rotation = ArcCarouselMath.rotationDeg(rel, ArcCarouselMath.ANGLE_STEP_DEG);

        canvas.save();
        canvas.translate(cx + offsetX, cy + offsetY);
        canvas.rotate(rotation);
        canvas.scale(scale, scale);

        float hw = baseW * 0.5f;
        float hh = baseH * 0.5f;
        int accent = accentColor & 0xFFFFFF;

        // Thin accent halo around the apex logo, fading out towards the neighbours.
        if (absRel < 0.85f) {
            float glowFocus = 1f - absRel / 0.85f;
            int a0 = Math.round(alpha * glowFocus * 0x70);
            for (int ring = 0; ring < 3; ring++) {
                float expand = (2.5f + ring * 3.5f) * density;
                int ra = Math.round(a0 * (1f - ring * 0.26f));
                glowPaint.setColor((ra << 24) | accent);
                glowPaint.setStrokeWidth((ring == 0 ? 2.6f : 2.0f) * density);
                canvas.drawRoundRect(-hw - expand, -hh - expand, hw + expand, hh + expand,
                        corner + expand, corner + expand, glowPaint);
            }
        }

        // Dark glass card: fully opaque at the apex so the dot field never shows through the logo.
        int fillAlpha = Math.round(alpha * (absRel < 0.45f ? 0xFF : 0xE0));
        fillPaint.setColor((fillAlpha << 24) | 0x0B101D);
        canvas.drawRoundRect(-hw, -hh, hw, hh, corner, corner, fillPaint);

        // Pre-rendered artwork, fit-centered in the card with padding.
        artDst.set(-hw + pad, -hh + pad, hw - pad, hh - pad);
        bitmapPaint.setAlpha(Math.round(alpha * 255f));
        canvas.drawBitmap(bmp, null, artDst, bitmapPaint);

        // Crisp rim: bright accent at the apex, fading out on the neighbours.
        int rimAlpha = Math.round(alpha * (absRel < 0.45f ? 0xFF : 0x9A));
        rimPaint.setColor((rimAlpha << 24) | accent);
        rimPaint.setStrokeWidth((absRel < 0.45f ? 2.2f : 1.4f) * density);
        canvas.drawRoundRect(-hw, -hh, hw, hh, corner, corner, rimPaint);
        canvas.restore();
    }

    @Override
    protected void onDetachedFromWindow() {
        cancelFocusAnimator();
        clearArtCache();
        super.onDetachedFromWindow();
    }

    @Override
    public void onWindowFocusChanged(boolean hasWindowFocus) {
        super.onWindowFocusChanged(hasWindowFocus);
        if (!hasWindowFocus) pauseAnimation();
    }
}
