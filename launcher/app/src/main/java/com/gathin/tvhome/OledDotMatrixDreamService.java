package com.gathin.tvhome;

import android.os.Handler;
import android.os.Looper;
import android.service.dreams.DreamService;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Random;

/**
 * System screensaver: the same {@link OledOrganicGradientDotView} and {@link OledGradientPresets}
 * as Home standby, so no second renderer or background view is built. The clock drifts every minute
 * to avoid burn-in and the calm palette rotates every 25 seconds.
 */
public final class OledDotMatrixDreamService extends DreamService {
    private FrameLayout root;
    private OledOrganicGradientDotView dotView;
    private LinearLayout clockContainer;
    private TextView clockText;
    private TextView dateText;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random random = new Random();
    private String clockFormat = "system";
    private SimpleDateFormat cachedTimeFmt;
    private String cachedTimePattern;
    private Locale cachedTimeLocale;
    private SimpleDateFormat cachedDateFmt;
    private Locale cachedDateLocale;
    private int paletteIdx;

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LauncherLocale.wrap(base));
    }

    private final Runnable tickClock = new Runnable() {
        @Override
        public void run() {
            Date now = new Date();
            boolean is24 = ClockFormat.is24(OledDotMatrixDreamService.this, clockFormat);
            String pattern = HomeStandbyController.timePattern(is24);
            Locale locale = Locale.getDefault();
            if (cachedTimeFmt == null || !pattern.equals(cachedTimePattern) || !locale.equals(cachedTimeLocale)) {
                cachedTimePattern = pattern;
                cachedTimeLocale = locale;
                cachedTimeFmt = new SimpleDateFormat(pattern, locale);
            }
            if (cachedDateFmt == null || !locale.equals(cachedDateLocale)) {
                cachedDateLocale = locale;
                cachedDateFmt = new SimpleDateFormat("EEEE, dd/MM", locale);
            }
            clockText.setText(cachedTimeFmt.format(now));
            dateText.setText(cachedDateFmt.format(now));
            int marginPx = Math.round(StandbySpec.OVERSCAN_MARGIN_DP
                    * getResources().getDisplayMetrics().density);
            int targetX = root != null
                    ? StandbySpec.safeShift(random.nextInt(), StandbySpec.SHIFT_X_MAX,
                            root.getWidth(), clockContainer.getWidth(), marginPx)
                    : 0;
            int targetY = root != null
                    ? StandbySpec.safeShift(random.nextInt(), StandbySpec.SHIFT_Y_MAX,
                            root.getHeight(), clockContainer.getHeight(), marginPx)
                    : 0;
            clockContainer.animate()
                    .translationX(targetX)
                    .translationY(targetY)
                    .setDuration(1200L).start();
            handler.postDelayed(this, StandbySpec.CLOCK_SHIFT_MS);
        }
    };
    private final Runnable cycleGradient = new Runnable() {
        @Override
        public void run() {
            paletteIdx = (paletteIdx + 1) % OledGradientPresets.size();
            dotView.animateToGradient(OledGradientPresets.get(paletteIdx), 3500L);
            handler.postDelayed(this, StandbySpec.PALETTE_ROTATE_MS);
        }
    };

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(false);
        setFullscreen(true);
        setScreenBright(false);
        clockFormat = Config.load(this).clockFormat;

        root = new FrameLayout(this);
        dotView = new OledOrganicGradientDotView(this, null);
        dotView.setIgnoreWindowFocus(true);
        dotView.setStandbyVisualMode(true);
        dotView.setGradientPair(OledGradientPresets.get(0));
        clockText = new TextView(this);
        clockText.setTextColor(0xE6F5F7FA);
        clockText.setTextSize(72f);
        clockText.setGravity(Gravity.CENTER);
        dateText = new TextView(this);
        dateText.setTextColor(0xAADCE1EB);
        dateText.setTextSize(20f);
        dateText.setGravity(Gravity.CENTER);
        clockContainer = new LinearLayout(this);
        clockContainer.setOrientation(LinearLayout.VERTICAL);
        clockContainer.setGravity(Gravity.CENTER);
        clockContainer.addView(clockText);
        clockContainer.addView(dateText);

        root.addView(dotView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        root.addView(clockContainer, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        setContentView(root);
    }

    @Override
    public void onDreamingStarted() {
        super.onDreamingStarted();
        dotView.resumeAnimation();
        handler.post(tickClock);
        handler.postDelayed(cycleGradient, StandbySpec.PALETTE_ROTATE_MS);
    }

    @Override
    public void onDreamingStopped() {
        handler.removeCallbacksAndMessages(null);
        if (dotView != null) {
            dotView.pauseAnimation();
            dotView.cancelGradientAnimation();
        }
        super.onDreamingStopped();
    }

    @Override
    public void onDetachedFromWindow() {
        handler.removeCallbacksAndMessages(null);
        super.onDetachedFromWindow();
    }
}
