package com.gathin.tvhome;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.View;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Random;

/**
 * Home's in-launcher screensaver: fades the Home UI out over the same organic dot view (so entering
 * standby costs 0 MB of extra bitmap or view memory), overlays a large drifting clock, and wakes on
 * the first remote key. It shares its palette and timing rules with {@link OledDotMatrixDreamService}
 * through {@link StandbySpec}.
 */
final class HomeStandbyController {
    private final OledOrganicGradientDotView dotView;
    private final View homeContent;
    private final View standbyOverlay;
    private final View clockBlock;
    private final TextView clockText;
    private final TextView dateText;
    private final GradientSupplier currentGradient;

    interface GradientSupplier {
        AppGradientPair get();
    }

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random random = new Random();

    private String clockFormat = "system";
    private SimpleDateFormat cachedTimeFmt;
    private String cachedTimePattern;
    private Locale cachedTimeLocale;
    private SimpleDateFormat cachedDateFmt;
    private Locale cachedDateLocale;

    private int paletteIdx;
    private long idleTimeoutMs = StandbySpec.timeoutMillis(StandbySpec.DEFAULT_TIMEOUT_SECONDS);
    private boolean isStandbyActive;
    private boolean backHoldFired;
    private int swallowWakeUpKeyCode = KeyEvent.KEYCODE_UNKNOWN;

    private final Runnable enterRunnable = this::enterStandby;
    private final Runnable backHoldRunnable = () -> {
        backHoldFired = true;
        enterStandby();
    };
    private final Runnable wakeRunnable = new Runnable() {
        @Override
        public void run() {
            exitStandby();
        }
    };
    private final Runnable tickClock = new Runnable() {
        @Override
        public void run() {
            if (!isStandbyActive) return;
            updateClockTexts(new Date());
            int marginPx = Math.round(StandbySpec.OVERSCAN_MARGIN_DP
                    * standbyOverlay.getResources().getDisplayMetrics().density);
            int targetX = StandbySpec.safeShift(random.nextInt(), StandbySpec.SHIFT_X_MAX,
                    standbyOverlay.getWidth(), clockBlock.getWidth(), marginPx);
            int targetY = StandbySpec.safeShift(random.nextInt(), StandbySpec.SHIFT_Y_MAX,
                    standbyOverlay.getHeight(), clockBlock.getHeight(), marginPx);
            clockBlock.animate()
                    .translationX(targetX)
                    .translationY(targetY)
                    .setDuration(1200L).start();
            handler.postDelayed(this, StandbySpec.CLOCK_SHIFT_MS);
        }
    };
    private final Runnable cycleGradient = new Runnable() {
        @Override
        public void run() {
            if (!isStandbyActive) return;
            paletteIdx = (paletteIdx + 1) % OledGradientPresets.size();
            dotView.animateToGradient(OledGradientPresets.get(paletteIdx), 3500L);
            handler.postDelayed(this, StandbySpec.PALETTE_ROTATE_MS);
        }
    };

    HomeStandbyController(OledOrganicGradientDotView dotView, View homeContent, View standbyOverlay,
                          TextView clockText, TextView dateText, GradientSupplier currentGradient) {
        this.dotView = dotView;
        this.homeContent = homeContent;
        this.standbyOverlay = standbyOverlay;
        this.clockBlock = clockText.getParent() instanceof View ? (View) clockText.getParent() : clockText;
        this.clockText = clockText;
        this.dateText = dateText;
        this.currentGradient = currentGradient;
    }

    static String timePattern(boolean is24Hour) {
        return is24Hour ? "HH:mm" : "h:mm a";
    }

    static String formatTime(Date now, boolean is24Hour, Locale locale) {
        return new SimpleDateFormat(timePattern(is24Hour), locale == null ? Locale.getDefault() : locale)
                .format(now);
    }

    void setClockFormat(String mode) {
        clockFormat = mode == null ? "system" : mode;
    }

    void setIdleTimeoutSeconds(int seconds) {
        idleTimeoutMs = StandbySpec.timeoutMillis(seconds);
        resetIdleTimer();
    }

    boolean isStandbyActive() {
        return isStandbyActive;
    }

    void resetIdleTimer() {
        handler.removeCallbacks(enterRunnable);
        if (!isStandbyActive && idleTimeoutMs > 0L) {
            handler.postDelayed(enterRunnable, idleTimeoutMs);
        }
    }

    /** Top-bar clock/standby button: enter immediately. */
    void trigger() {
        enterStandby();
    }

    private void updateClockTexts(Date now) {
        Context ctx = clockText.getContext();
        String mode = clockFormat != null ? clockFormat : Config.load(ctx).clockFormat;
        boolean is24 = ClockFormat.is24(ctx, mode);
        String pattern = timePattern(is24);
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
    }

    void enterStandby() {
        if (isStandbyActive) return;
        isStandbyActive = true;
        backHoldFired = false;
        swallowWakeUpKeyCode = KeyEvent.KEYCODE_UNKNOWN;
        handler.removeCallbacks(enterRunnable);
        handler.removeCallbacks(backHoldRunnable);
        handler.removeCallbacks(wakeRunnable);
        standbyOverlay.animate().cancel();
        clockBlock.animate().cancel();
        clockBlock.setTranslationX(0f);
        clockBlock.setTranslationY(0f);
        homeContent.animate().cancel();
        updateClockTexts(new Date());
        homeContent.animate().alpha(0f).setDuration(StandbySpec.FADE_MS)
                .withEndAction(() -> homeContent.setVisibility(View.INVISIBLE)).start();
        standbyOverlay.setAlpha(0f);
        standbyOverlay.setVisibility(View.VISIBLE);
        standbyOverlay.animate().withEndAction(null).alpha(1f).setDuration(StandbySpec.FADE_MS).start();
        dotView.setStandbyVisualMode(true);
        paletteIdx = 0;
        dotView.setGradientPair(OledGradientPresets.get(paletteIdx));
        handler.post(tickClock);
        handler.postDelayed(cycleGradient, StandbySpec.PALETTE_ROTATE_MS);
    }

    void exitStandby() {
        if (!isStandbyActive) return;
        isStandbyActive = false;
        handler.removeCallbacks(wakeRunnable);
        handler.removeCallbacks(tickClock);
        handler.removeCallbacks(cycleGradient);
        standbyOverlay.animate().cancel();
        clockBlock.animate().cancel();
        homeContent.animate().cancel();
        standbyOverlay.animate().alpha(0f).setDuration(StandbySpec.WAKE_MS)
                .withEndAction(() -> {
                    standbyOverlay.setVisibility(View.GONE);
                    standbyOverlay.setTranslationX(0f);
                    standbyOverlay.setTranslationY(0f);
                    clockBlock.setTranslationX(0f);
                    clockBlock.setTranslationY(0f);
                }).start();
        homeContent.setVisibility(View.VISIBLE);
        homeContent.animate().withEndAction(null).alpha(1f).setDuration(StandbySpec.WAKE_MS).start();
        dotView.setStandbyVisualMode(false);
        dotView.animateToGradient(currentGradient.get(), StandbySpec.WAKE_MS);
        resetIdleTimer();
    }

    /**
     * Consume every key while standby is active; the first one wakes Home in 300 ms with the focused
     * app's colour restored, so a press of OK cannot open a tile underneath the overlay (including
     * swallowing the matching ACTION_UP after a >300 ms wake hold). On Home, a held Back enters
     * standby; the hold is detected here without consuming the DOWN itself.
     */
    boolean onKey(KeyEvent event, boolean onHome) {
        int action = event.getAction();
        int keyCode = event.getKeyCode();
        if (!isStandbyActive && swallowWakeUpKeyCode != KeyEvent.KEYCODE_UNKNOWN) {
            if (action == KeyEvent.ACTION_UP && keyCode == swallowWakeUpKeyCode) {
                swallowWakeUpKeyCode = KeyEvent.KEYCODE_UNKNOWN;
                return true;
            }
            if (action == KeyEvent.ACTION_DOWN) {
                if (keyCode == swallowWakeUpKeyCode && event.getRepeatCount() > 0) {
                    return true;
                }
                swallowWakeUpKeyCode = KeyEvent.KEYCODE_UNKNOWN;
            }
        }
        if (isStandbyActive) {
            if (action == KeyEvent.ACTION_UP) {
                swallowWakeUpKeyCode = KeyEvent.KEYCODE_UNKNOWN;
                exitStandby();
            } else {
                // Wake immediately on ACTION_DOWN (0 ms latency) while swallowing the matching
                // ACTION_UP so OK cannot open a tile underneath the overlay.
                swallowWakeUpKeyCode = keyCode;
                if (event.getRepeatCount() == 0) {
                    handler.removeCallbacks(wakeRunnable);
                    exitStandby();
                }
            }
            return true;
        }
        if (onHome && (keyCode == KeyEvent.KEYCODE_BACK
                || keyCode == KeyEvent.KEYCODE_ESCAPE)) {
            if (action == KeyEvent.ACTION_DOWN) {
                backHoldFired = false;
                handler.removeCallbacks(backHoldRunnable);
                handler.postDelayed(backHoldRunnable, StandbySpec.BACK_HOLD_MS);
                return false;
            }
            if (action == KeyEvent.ACTION_UP) {
                handler.removeCallbacks(backHoldRunnable);
                if (backHoldFired) {
                    backHoldFired = false;
                    return true;
                }
            }
            return false;
        }
        if (action == KeyEvent.ACTION_DOWN) resetIdleTimer();
        return false;
    }

    void onPause() {
        handler.removeCallbacksAndMessages(null);
        backHoldFired = false;
        swallowWakeUpKeyCode = KeyEvent.KEYCODE_UNKNOWN;
        if (isStandbyActive) {
            isStandbyActive = false;
            standbyOverlay.animate().cancel();
            clockBlock.animate().cancel();
            homeContent.animate().cancel();
            standbyOverlay.setVisibility(View.GONE);
            standbyOverlay.setAlpha(0f);
            standbyOverlay.setTranslationX(0f);
            standbyOverlay.setTranslationY(0f);
            clockBlock.setTranslationX(0f);
            clockBlock.setTranslationY(0f);
            homeContent.setVisibility(View.VISIBLE);
            homeContent.setAlpha(1f);
            dotView.setStandbyVisualMode(false);
            if (currentGradient != null) dotView.setGradientPair(currentGradient.get());
        }
        dotView.pauseAnimation();
        dotView.cancelGradientAnimation();
    }

    void onResume() {
        if (!isStandbyActive) resetIdleTimer();
    }

    void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        swallowWakeUpKeyCode = KeyEvent.KEYCODE_UNKNOWN;
        dotView.cancelGradientAnimation();
    }
}
