package com.roamroots.app.mascot.presentation;

import android.content.Context;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.roamroots.app.R;
import com.roamroots.app.mascot.domain.BangAnhXaLoiThoai;
import com.roamroots.app.mascot.domain.MascotAnimationType;
import com.roamroots.app.mascot.domain.MascotDialogue;
import com.roamroots.app.mascot.infrastructure.MascotSpeechService;

/**
 * Bé Méo nhúng thẳng vào màn hình hoặc chạy nổi trên Overlay:
 * đồng bộ hoạt ảnh, chạy chữ bong bóng thoại, chữ "BẠM!" dưới chân mèo và chờ giọng đọc xong hoàn toàn.
 */
public class MascotSpriteView extends FrameLayout {
    private final BangAnhXaLoiThoai mapper = new BangAnhXaLoiThoai();
    private MascotAnimationController controller;
    private TypewriterText typewriter;
    private MascotSpeechService speechService;
    private Runnable pendingDoneRunnable;

    public MascotSpriteView(@NonNull Context context) {
        super(context);
        init(context);
    }

    public MascotSpriteView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public MascotSpriteView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        LayoutInflater.from(context).inflate(R.layout.view_mascot_sprite, this, true);
        speechService = MascotSpeechService.getOrCreate(context);
        controller = new MascotAnimationController(
                (ImageView) findViewById(R.id.sv_body),
                (ImageView) findViewById(R.id.sv_mouth),
                (ImageView) findViewById(R.id.sv_eyes),
                (ImageView) findViewById(R.id.sv_stamp),
                (ImageView) findViewById(R.id.sv_tail),
                (ImageView) findViewById(R.id.sv_legs),
                (ImageView) findViewById(R.id.sv_arm));

        TextView stampLabel = new TextView(context);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        stampLabel.setLayoutParams(lp);
        addView(stampLabel);
        controller.setOverlayTexts(stampLabel, null);
    }

    public void bindBubble(TextView bubble) {
        typewriter = bubble == null ? null : new TypewriterText(bubble);
    }

    public void setIdleType(MascotAnimationType type) {
        controller.setErrorReturnType(type);
    }

    public MascotAnimationController getController() {
        return controller;
    }

    public void show(String event) {
        show(event, "", 0L, null);
    }

    public void show(String event, String fullText) {
        show(event, fullText, 0L, null);
    }

    public void show(String event, String fullText, long typeMs) {
        show(event, fullText, typeMs, null);
    }

    public void show(String event, String fullText, long typeMs, @Nullable Runnable onSpeechDone) {
        if (pendingDoneRunnable != null) {
            removeCallbacks(pendingDoneRunnable);
            pendingDoneRunnable = null;
        }

        final MascotDialogue dialogue = mapper.map(event, fullText == null ? "" : fullText);
        final String text = dialogue.getText();
        final long duration = typeMs > 0L ? typeMs : TypewriterText.durationFor(text);
        if (typewriter != null) typewriter.start(text, duration);

        final boolean[] doneCalled = {false};
        final Runnable notifyDone = () -> {
            if (doneCalled[0]) return;
            doneCalled[0] = true;
            if (pendingDoneRunnable != null) {
                removeCallbacks(pendingDoneRunnable);
                pendingDoneRunnable = null;
            }
            if (controller != null) controller.stopMouthSync();
            if (onSpeechDone != null) onSpeechDone.run();
        };
        pendingDoneRunnable = notifyDone;

        if (speechService != null && speechService.isEnabled()) {
            // Chờ callback onDone thật của TTS; fallback đủ rộng (220ms/ký tự + 4.5s) để không bao giờ cắt ngang câu
            speechService.speak(text, notifyDone);
            long fallbackMs = Math.max(duration + 5000L, text.length() * 220L + 4500L);
            postDelayed(notifyDone, fallbackMs);
        } else {
            postDelayed(notifyDone, Math.max(duration + 1600L, text.length() * 140L + 1500L));
        }

        post(() -> {
            if (controller == null) return;
            controller.playAnimation(dialogue.getAnimationType());
            if (dialogue.getAnimationType() == MascotAnimationType.TALKING) {
                controller.startMouthSync();
            }
        });
    }

    public void sayText(String text, long typeMs) {
        sayText(text, typeMs, null);
    }

    public void sayText(String text, long typeMs, @Nullable Runnable onSpeechDone) {
        if (pendingDoneRunnable != null) {
            removeCallbacks(pendingDoneRunnable);
            pendingDoneRunnable = null;
        }
        final String safeText = text == null ? "" : text;
        final long duration = typeMs > 0L ? typeMs : TypewriterText.durationFor(safeText);
        if (typewriter != null) {
            typewriter.start(safeText, duration);
        }

        final boolean[] doneCalled = {false};
        final Runnable notifyDone = () -> {
            if (doneCalled[0]) return;
            doneCalled[0] = true;
            if (pendingDoneRunnable != null) {
                removeCallbacks(pendingDoneRunnable);
                pendingDoneRunnable = null;
            }
            if (onSpeechDone != null) onSpeechDone.run();
        };
        pendingDoneRunnable = notifyDone;

        if (speechService != null && speechService.isEnabled()) {
            speechService.speak(safeText, notifyDone);
            long fallbackMs = Math.max(duration + 5000L, safeText.length() * 220L + 4500L);
            postDelayed(notifyDone, fallbackMs);
        } else {
            postDelayed(notifyDone, Math.max(duration + 1600L, safeText.length() * 140L + 1500L));
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        if (pendingDoneRunnable != null) {
            removeCallbacks(pendingDoneRunnable);
            pendingDoneRunnable = null;
        }
        if (typewriter != null) typewriter.cancel();
        if (controller != null) controller.release();
        controller = null;
        super.onDetachedFromWindow();
    }
}