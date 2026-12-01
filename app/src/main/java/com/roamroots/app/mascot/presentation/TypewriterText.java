package com.roamroots.app.mascot.presentation;

import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;
import android.widget.TextView;

/**
 * Chay chu trong bong bong thoai (kich ban: 2.0s - 3.0s).
 * Toan bo cau duoc dat san de bo cuc khong bi nhay; phan chua chay duoc to trong suot.
 */
public final class TypewriterText {
    private final TextView view;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable task;

    public TypewriterText(TextView view) {
        this.view = view;
    }

    public static long durationFor(String text) {
        long d = text == null ? 0L : text.length() * 45L;
        return Math.max(2000L, Math.min(3000L, d));
    }

    public void start(String text, long durationMs) {
        cancel();
        if (view == null) return;
        if (text == null || text.isEmpty()) {
            view.setText("");
            return;
        }
        final int n = text.length();
        final long step = Math.max(20L, durationMs / n);
        final int[] shown = {0};
        task = new Runnable() {
            @Override public void run() {
                if (task != this) return;
                shown[0]++;
                if (shown[0] >= n) {
                    view.setText(text);
                    task = null;
                    return;
                }
                SpannableString s = new SpannableString(text);
                s.setSpan(new ForegroundColorSpan(Color.TRANSPARENT), shown[0], n,
                        Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                view.setText(s);
                handler.postDelayed(this, step);
            }
        };
        handler.post(task);
    }

    public void cancel() {
        if (task != null) handler.removeCallbacks(task);
        task = null;
    }
}
