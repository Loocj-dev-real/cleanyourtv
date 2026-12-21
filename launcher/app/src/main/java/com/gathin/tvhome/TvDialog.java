package com.gathin.tvhome;

import android.app.Activity;
import android.app.Dialog;
import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Lightweight tvOS-style dark-glass dialog helper replacing raw system AlertDialogs in Settings.
 * Zero blur, zero extra dependencies, crisp D-pad focus and selected states for 1 GB RAM TVs.
 */
final class TvDialog {

    interface OnChoiceListener {
        void onChoice(Dialog dialog, int which);
    }

    interface OnMultiChoiceListener {
        void onToggle(int which, boolean checked);
    }

    interface OnActionListener {
        void onAction(Dialog dialog);
    }

    private TvDialog() { }

    static Dialog showSingleChoice(
            Activity activity,
            CharSequence title,
            CharSequence[] items,
            int checkedIndex,
            OnChoiceListener onChoice,
            CharSequence neutralLabel,
            OnActionListener onNeutral,
            CharSequence negativeLabel,
            OnActionListener onNegative) {
        Dialog dialog = createShell(activity, title, null);
        LinearLayout body = dialog.findViewById(R.id.tvDialogBody);
        float density = activity.getResources().getDisplayMetrics().density;
        View initialFocus = null;
        for (int i = 0; i < items.length; i++) {
            final int idx = i;
            boolean selected = i == checkedIndex;
            LinearLayout row = createOptionRow(activity, items[i], selected ? "✓" : "", selected, density);
            row.setOnClickListener(v -> {
                if (onChoice != null) onChoice.onChoice(dialog, idx);
            });
            body.addView(row);
            if (selected || initialFocus == null) initialFocus = row;
        }
        bindButtons(dialog, neutralLabel, onNeutral, negativeLabel, onNegative, null, null);
        showSized(dialog, activity, 540);
        if (initialFocus != null) initialFocus.requestFocus();
        return dialog;
    }

    static Dialog showMultiChoice(
            Activity activity,
            CharSequence title,
            CharSequence[] items,
            boolean[] checked,
            OnMultiChoiceListener onToggle,
            CharSequence positiveLabel,
            OnActionListener onPositive,
            CharSequence negativeLabel) {
        Dialog dialog = createShell(activity, title, null);
        LinearLayout body = dialog.findViewById(R.id.tvDialogBody);
        float density = activity.getResources().getDisplayMetrics().density;
        View initialFocus = null;
        for (int i = 0; i < items.length; i++) {
            final int idx = i;
            final boolean[] state = {checked != null && i < checked.length && checked[i]};
            LinearLayout row = createOptionRow(activity, items[i], state[0] ? "✓" : "", state[0], density);
            TextView mark = (TextView) row.getChildAt(1);
            row.setOnClickListener(v -> {
                state[0] = !state[0];
                row.setSelected(state[0]);
                mark.setText(state[0] ? "✓" : "");
                if (onToggle != null) onToggle.onToggle(idx, state[0]);
            });
            body.addView(row);
            if (initialFocus == null) initialFocus = row;
        }
        bindButtons(dialog, null, null, negativeLabel, Dialog::dismiss, positiveLabel, onPositive);
        showSized(dialog, activity, 540);
        if (initialFocus != null) initialFocus.requestFocus();
        return dialog;
    }

    static Dialog showMessage(
            Activity activity,
            CharSequence title,
            CharSequence message,
            CharSequence positiveLabel,
            OnActionListener onPositive,
            CharSequence negativeLabel,
            OnActionListener onNegative,
            DialogInterface.OnCancelListener onCancel) {
        Dialog dialog = createShell(activity, title, message);
        dialog.findViewById(R.id.tvDialogScroll).setVisibility(View.GONE);
        if (onCancel != null) dialog.setOnCancelListener(onCancel);
        bindButtons(dialog, null, null, negativeLabel, onNegative, positiveLabel, onPositive);
        showSized(dialog, activity, 520);
        View pos = dialog.findViewById(R.id.tvDialogPositive);
        View neg = dialog.findViewById(R.id.tvDialogNegative);
        if (pos.getVisibility() == View.VISIBLE) pos.requestFocus();
        else if (neg.getVisibility() == View.VISIBLE) neg.requestFocus();
        return dialog;
    }

    static Dialog showCustomView(
            Activity activity,
            CharSequence title,
            View customView,
            CharSequence positiveLabel,
            OnActionListener onPositive,
            CharSequence negativeLabel,
            OnActionListener onNegative) {
        Dialog dialog = createShell(activity, title, null);
        LinearLayout body = dialog.findViewById(R.id.tvDialogBody);
        body.addView(customView);
        bindButtons(dialog, null, null, negativeLabel, onNegative, positiveLabel, onPositive);
        showSized(dialog, activity, 520);
        return dialog;
    }

    private static Dialog createShell(Activity activity, CharSequence title, CharSequence message) {
        Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        View root = LayoutInflater.from(activity).inflate(R.layout.dialog_tv_choice, null);
        dialog.setContentView(root);
        TextView titleView = dialog.findViewById(R.id.tvDialogTitle);
        titleView.setText(title == null ? "" : title);
        TextView msgView = dialog.findViewById(R.id.tvDialogMessage);
        if (message != null && message.length() > 0) {
            msgView.setText(message);
            msgView.setVisibility(View.VISIBLE);
        }
        return dialog;
    }

    private static LinearLayout createOptionRow(
            Activity activity, CharSequence label, String badge, boolean selected, float density) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.settings_choice_bg);
        row.setFocusable(true);
        row.setClickable(true);
        row.setSelected(selected);
        int padH = Math.round(16f * density);
        row.setPadding(padH, 0, padH, 0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Math.round(50f * density));
        lp.bottomMargin = Math.round(8f * density);
        row.setLayoutParams(lp);

        TextView text = new TextView(activity);
        text.setText(label);
        text.setTextColor(Color.WHITE);
        text.setTextSize(16f);
        text.setSingleLine(true);
        text.setDuplicateParentStateEnabled(true);
        LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        textLp.setMarginEnd(Math.round(12f * density));
        row.addView(text, textLp);

        TextView mark = new TextView(activity);
        mark.setText(badge);
        mark.setTextColor(0xFF00D2A0);
        mark.setTextSize(18f);
        mark.setDuplicateParentStateEnabled(true);
        row.addView(mark);
        return row;
    }

    private static void bindButtons(
            Dialog dialog,
            CharSequence neutralLabel, OnActionListener onNeutral,
            CharSequence negativeLabel, OnActionListener onNegative,
            CharSequence positiveLabel, OnActionListener onPositive) {
        boolean any = false;
        any |= bindButton(dialog, dialog.findViewById(R.id.tvDialogNeutral), neutralLabel, onNeutral, false);
        any |= bindButton(dialog, dialog.findViewById(R.id.tvDialogNegative), negativeLabel, onNegative, false);
        any |= bindButton(dialog, dialog.findViewById(R.id.tvDialogPositive), positiveLabel, onPositive, true);
        dialog.findViewById(R.id.tvDialogButtons).setVisibility(any ? View.VISIBLE : View.GONE);
    }

    private static boolean bindButton(
            Dialog dialog, TextView button, CharSequence label, OnActionListener action, boolean primary) {
        if (label == null || label.length() == 0) return false;
        button.setVisibility(View.VISIBLE);
        button.setText(label);
        button.setSelected(primary);
        button.setOnClickListener(v -> {
            if (action != null) action.onAction(dialog);
            else dialog.dismiss();
        });
        return true;
    }

    private static void showSized(Dialog dialog, Activity activity, int widthDp) {
        dialog.show();
        Window window = dialog.getWindow();
        if (window == null) return;
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        WindowManager.LayoutParams params = window.getAttributes();
        params.dimAmount = 0.68f;
        float density = activity.getResources().getDisplayMetrics().density;
        int screenW = activity.getResources().getDisplayMetrics().widthPixels;
        params.width = Math.min(Math.round(widthDp * density), Math.round(screenW * 0.78f));
        params.height = WindowManager.LayoutParams.WRAP_CONTENT;
        window.setAttributes(params);
    }
}
