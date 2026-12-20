package com.gathin.tvhome;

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
    private final TextView clockText;
    private final TextView dateText;
    private final GradientSupplier currentGradient;

    interface GradientSupplier {
        AppGradientPair get();
    }

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final SimpleDateFormat timeFmt = new SimpleDateFormat("HH:mm", Locale.getDefault());
    private final SimpleDateFormat dateFmt = new SimpleDateFormat("EEEE, dd/MM", Locale.getDefault());
    private final Random random = new Random();

    private int paletteIdx;
    private long idleTimeoutMs = StandbySpec.timeoutMillis(StandbySpec.DEFAULT_TIMEOUT_SECONDS);
    private boolean isStandbyActive;
    private boolean backHoldFired;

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
            Date now = new Date();
            clockText.setText(timeFmt.format(now));
            dateText.setText(dateFmt.format(now));
            standbyOverlay.animate()
                    .translationX(StandbySpec.shift(random.nextInt(), StandbySpec.SHIFT_X_MAX))
                    .translationY(StandbySpec.shift(random.nextInt(), StandbySpec.SHIFT_Y_MAX))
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
        this.clockText = clockText;
        this.dateText = dateText;
        this.currentGradient = currentGradient;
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

    void enterStandby() {
        if (isStandbyActive) return;
        isStandbyActive = true;
        backHoldFired = false;
        handler.removeCallbacks(enterRunnable);
        handler.removeCallbacks(backHoldRunnable);
        Date now = new Date();
        clockText.setText(timeFmt.format(now));
        dateText.setText(dateFmt.format(now));
        homeContent.animate().alpha(0f).setDuration(StandbySpec.FADE_MS)
                .withEndAction(() -> homeContent.setVisibility(View.INVISIBLE)).start();
        standbyOverlay.setAlpha(0f);
        standbyOverlay.setVisibility(View.VISIBLE);
        standbyOverlay.animate().alpha(1f).setDuration(StandbySpec.FADE_MS).start();
        dotView.setStandbyVisualMode(true);
        paletteIdx = 0;
        dotView.setGradientPair(OledGradientPresets.get(paletteIdx));
        handler.post(tickClock);
        handler.postDelayed(cycleGradient, StandbySpec.PALETTE_ROTATE_MS);
    }

    void exitStandby() {
        if (!isStandbyActive) return;
        isStandbyActive = false;
        handler.removeCallbacks(tickClock);
        handler.removeCallbacks(cycleGradient);
        standbyOverlay.animate().alpha(0f).setDuration(StandbySpec.WAKE_MS)
                .withEndAction(() -> {
                    standbyOverlay.setVisibility(View.GONE);
                    standbyOverlay.setTranslationX(0f);
                    standbyOverlay.setTranslationY(0f);
                }).start();
        homeContent.setVisibility(View.VISIBLE);
        homeContent.animate().alpha(1f).setDuration(StandbySpec.WAKE_MS).start();
        dotView.setStandbyVisualMode(false);
        dotView.animateToGradient(currentGradient.get(), StandbySpec.WAKE_MS);
        resetIdleTimer();
    }

    /**
     * Consume every key while standby is active; the first one wakes Home in 300 ms with the focused
     * app's colour restored, so a press of OK cannot open a tile underneath the overlay. On Home, a
     * held Back enters standby; the hold is detected here without consuming the DOWN itself.
     */
    boolean onKey(KeyEvent event, boolean onHome) {
        int action = event.getAction();
        if (isStandbyActive) {
            if (action == KeyEvent.ACTION_UP) {
                exitStandby();
            } else {
                // The first key wakes Home in 300 ms and is swallowed, so OK or a selection cannot
                // open a tile underneath the clock overlay.
                handler.removeCallbacks(wakeRunnable);
                handler.postDelayed(wakeRunnable, StandbySpec.WAKE_MS);
            }
            return true;
        }
        if (onHome && (event.getKeyCode() == KeyEvent.KEYCODE_BACK
                || event.getKeyCode() == KeyEvent.KEYCODE_ESCAPE)) {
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
        dotView.pauseAnimation();
        dotView.cancelGradientAnimation();
    }
    void onResume() {
        if (!isStandbyActive) resetIdleTimer();
    }

    void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        dotView.cancelGradientAnimation();
    }
}
