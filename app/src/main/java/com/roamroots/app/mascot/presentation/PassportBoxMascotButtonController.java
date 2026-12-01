package com.roamroots.app.mascot.presentation;

import android.animation.ObjectAnimator;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.roamroots.app.R;
import com.roamroots.app.mascot.infrastructure.MascotSpeechService;

/**
 * Điều khiển thùng carton góc trên phải màn Hộ chiếu:
 * Lắc thùng -> mở nắp -> mèo chui ra nói hết trọn câu -> mới đóng nắp thùng lại.
 */
public final class PassportBoxMascotButtonController {
    private final ImageView target;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final MascotSpeechService speechService;
    private TextView bubbleView;
    private boolean playing;
    private int openCount = 0;

    public PassportBoxMascotButtonController(ImageView target) {
        this.target = target;
        this.target.setImageResource(R.drawable.meo_hop57_passport);
        this.speechService = MascotSpeechService.getOrCreate(target.getContext());
        attachBubbleIfPossible();
    }

    private void attachBubbleIfPossible() {
        if (!(target.getParent() instanceof FrameLayout)) return;
        FrameLayout parent = (FrameLayout) target.getParent();
        Context ctx = target.getContext();

        bubbleView = new TextView(ctx);
        bubbleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        bubbleView.setTextColor(Color.parseColor("#1B2B27"));
        bubbleView.setMaxWidth(dp(ctx, 185));
        bubbleView.setPadding(dp(ctx, 10), dp(ctx, 6), dp(ctx, 10), dp(ctx, 6));

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.WHITE);
        bg.setCornerRadius(dp(ctx, 14));
        bg.setStroke(dp(ctx, 1), Color.parseColor("#D9C9B8"));
        bubbleView.setBackground(bg);
        bubbleView.setElevation(dp(ctx, 8));
        bubbleView.setVisibility(View.GONE);

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.END | Gravity.BOTTOM
        );
        lp.setMarginEnd(dp(ctx, 12));
        lp.bottomMargin = dp(ctx, 4);
        parent.addView(bubbleView, lp);
    }

    public boolean isPlaying() {
        return playing;
    }

    public void playOpenSequence(@Nullable Runnable onFinished) {
        if (playing) return;
        playing = true;
        openCount++;
        handler.removeCallbacksAndMessages(null);

        final String line = (openCount % 2 == 1)
                ? "Ú òa! Méo trốn trong hộp nè!"
                : "Meo meo! Cùng Méo sưu tầm thật nhiều dấu nha!";

        final boolean[] closed = {false};
        final Runnable closeBox = () -> {
            if (closed[0]) return;
            closed[0] = true;
            handler.removeCallbacksAndMessages(null);
            hideBubble();
            target.setRotation(0f);
            target.setImageResource(R.drawable.meo_hop57_passport);
            playing = false;
            if (onFinished != null) onFinished.run();
        };

        target.setImageResource(R.drawable.meo_hop57);
        ObjectAnimator shake = ObjectAnimator.ofFloat(target, "rotation", 0f, -8f, 8f, -6f, 6f, 0f);
        shake.setDuration(350L);
        shake.start();

        handler.postDelayed(() -> target.setImageResource(R.drawable.meo_hop58), 380L);
        handler.postDelayed(() -> target.setImageResource(R.drawable.meo_hop59), 760L);
        handler.postDelayed(() -> {
            target.setImageResource(R.drawable.meo_hop60);
            showBubbleAndSpeak(line, () -> handler.postDelayed(closeBox, 450L));
            // Fallback an toàn (tối đa 9 giây) nếu TTS không trả callback
            handler.postDelayed(closeBox, 9000L);
        }, 1150L);
    }

    private void showBubbleAndSpeak(String text, @Nullable Runnable onDone) {
        if (bubbleView != null) {
            bubbleView.setText(text);
            bubbleView.setAlpha(0f);
            bubbleView.setVisibility(View.VISIBLE);
            bubbleView.animate().alpha(1f).setDuration(200L).start();
        }
        if (speechService != null && speechService.isEnabled()) {
            speechService.speak(text, onDone);
        } else if (onDone != null) {
            handler.postDelayed(onDone, 2800L);
        }
    }

    private void hideBubble() {
        if (bubbleView != null) {
            bubbleView.setVisibility(View.GONE);
        }
    }

    public void release() {
        handler.removeCallbacksAndMessages(null);
        hideBubble();
        playing = false;
    }

    private static int dp(Context ctx, int value) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                ctx.getResources().getDisplayMetrics()));
    }
}