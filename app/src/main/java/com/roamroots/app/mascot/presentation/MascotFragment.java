package com.roamroots.app.mascot.presentation;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.button.MaterialButton;
import com.roamroots.app.R;
import com.roamroots.app.mascot.domain.MascotAnimationType;
import com.roamroots.app.mascot.infrastructure.MascotSpeechService;

import javax.inject.Inject;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Màn hình tương tác Bé Méo.
 * Fragment chỉ nhận thao tác, quan sát MascotUIState và chuyển việc xử lý cho ViewModel/Service.
 */
@AndroidEntryPoint
public class MascotFragment extends Fragment {
    private static final String ARG_ENTRY_EVENT = "mascot_entry_event";

    @Inject MascotSpeechService speechService;

    private MascotViewModel viewModel;
    private MascotAnimationController animationController;
    private TypewriterText typewriter;
    private TextView dialogue;
    private MaterialButton voiceButton;

    private float downRawX;
    private float downRawY;
    private float initialX;
    private float initialY;
    private boolean dragging;
    private boolean suppressNextSpeech;
    private boolean firstState = true;
    private boolean longPressed;
    private final Handler interactionHandler = new Handler(Looper.getMainLooper());
    private Runnable sleepRunnable;
    private Runnable longPressRunnable;
    private MascotAnimationType lastAnimation;
    private String lastDialogueText;
    private Runnable silentSpeechRunnable;

    public MascotFragment() {
        super(R.layout.fragment_mascot);
    }

    public static Bundle createArguments(String entryEvent) {
        Bundle args = new Bundle();
        args.putString(ARG_ENTRY_EVENT, entryEvent);
        return args;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel = new ViewModelProvider(this).get(MascotViewModel.class);

        ImageView mascot = view.findViewById(R.id.img_mascot);
        ImageView mouth = view.findViewById(R.id.img_mascot_mouth);
        ImageView eyes = view.findViewById(R.id.img_mascot_eyes);
        ImageView stamp = view.findViewById(R.id.img_mascot_stamp);
        ImageView tail = view.findViewById(R.id.img_mascot_tail);
        ImageView legs = view.findViewById(R.id.img_mascot_legs);
        ImageView arm = view.findViewById(R.id.img_mascot_arm);
        View spriteLayer = view.findViewById(R.id.mascot_sprite_layer);
        View patrolLayer = view.findViewById(R.id.mascot_patrol_layer);
        dialogue = view.findViewById(R.id.tv_mascot_dialogue);
        voiceButton = view.findViewById(R.id.btn_voice);
        typewriter = new TypewriterText(dialogue);

        animationController = new MascotAnimationController(
                mascot, mouth, eyes, stamp, tail, legs, arm);
        animationController.setOverlayTexts(
                (TextView) view.findViewById(R.id.tv_mascot_stamp_text),
                (TextView) view.findViewById(R.id.tv_mascot_zzz));
        animationController.setPatrolLayers(patrolLayer, spriteLayer);
        animationController.setBoxListener(stage -> {
            if (!isAdded() || getView() == null) return;
            if (stage == 1) sayLocal("Ái chà! Ai lắc hộp vậy nè?");
            else if (stage == 2) sayLocal("Méo ra rồi! Cảm ơn bạn nha!");
            else if (stage == 3) lastAnimation = MascotAnimationType.IDLE;
        });

        voiceButton.setText(speechService.isEnabled() ? "Tắt giọng" : "Bật giọng");
        voiceButton.setOnClickListener(v -> {
            boolean enabled = !speechService.isEnabled();
            speechService.setEnabled(enabled);
            voiceButton.setText(enabled ? "Tắt giọng" : "Bật giọng");
            if (!enabled) {
                animationController.stopMouthSync();
                suppressNextSpeech = true;
                viewModel.onSpeechCompleted();
            } else {
                suppressNextSpeech = false;
                viewModel.handleEvent("hello");
            }
        });

        view.findViewById(R.id.btn_wave).setOnClickListener(v -> viewModel.handleEvent("hello"));
        view.findViewById(R.id.btn_happy).setOnClickListener(v -> viewModel.handleEvent("happy"));
        view.findViewById(R.id.btn_sleep).setOnClickListener(v -> viewModel.handleEvent("sleep"));
        view.findViewById(R.id.btn_box).setOnClickListener(v -> {
            if (lastAnimation == MascotAnimationType.BOX) {
                animationController.advanceBoxInteraction();
            } else {
                viewModel.handleEvent("box");
            }
        });
        view.findViewById(R.id.btn_walk).setOnClickListener(v -> viewModel.handleEvent("walk"));
        // Nút này chỉ chạy thử hiệu ứng; đóng dấu thật phải do luồng Hộ chiếu/GPS xác nhận.
        view.findViewById(R.id.btn_stamp).setOnClickListener(v -> viewModel.handleEvent("stamp"));

        spriteLayer.setOnTouchListener((v, event) -> handleMascotTouch(v, event));
        resetSleepTimer();

        viewModel.getUiState().observe(getViewLifecycleOwner(), state -> {
            if (state == null) return;

            if (silentSpeechRunnable != null) {
                interactionHandler.removeCallbacks(silentSpeechRunnable);
                silentSpeechRunnable = null;
            }
            String text = state.getDialogueText();
            if (!text.equals(lastDialogueText)) {
                lastDialogueText = text;
                typewriter.start(text, TypewriterText.durationFor(text));
            }
            resetSleepTimer();

            if (firstState || state.getAnimType() != lastAnimation) {
                animationController.playAnimation(state.getAnimType());
                lastAnimation = state.getAnimType();
                firstState = false;
            }

            if (state.isSpeaking()) {
                if (!suppressNextSpeech && speechService.isEnabled()) {
                    animationController.startMouthSync();
                    speechService.speak(text, () -> {
                        if (isAdded() && getView() != null
                                && getViewLifecycleOwner().getLifecycle()
                                .getCurrentState().isAtLeast(Lifecycle.State.STARTED)) {
                            animationController.stopMouthSync();
                            viewModel.onSpeechCompleted();
                        }
                    });
                } else {
                    // Tắt giọng: mèo vẫn nhép miệng trong lúc chạy chữ (2.0s - 3.0s) theo kịch bản.
                    long ms = TypewriterText.durationFor(text);
                    animationController.startMouthSync();
                    silentSpeechRunnable = () -> {
                        silentSpeechRunnable = null;
                        if (isAdded() && getView() != null && animationController != null) {
                            animationController.stopMouthSync();
                            viewModel.onSpeechCompleted();
                        }
                    };
                    interactionHandler.postDelayed(silentSpeechRunnable, ms);
                }
            } else {
                animationController.stopMouthSync();
            }
        });

        String entryEvent = getArguments() == null
                ? null : getArguments().getString(ARG_ENTRY_EVENT);
        viewModel.handleEvent(entryEvent == null ? "hello" : entryEvent);
    }

    /** Câu thoại tại chỗ theo kịch bản (hộp, kéo thả) — không đổi tư thế đang chạy. */
    private void sayLocal(String text) {
        if (dialogue == null) return;
        lastDialogueText = text;
        typewriter.start(text, TypewriterText.durationFor(text));
        resetSleepTimer();
        if (speechService != null && speechService.isEnabled() && !suppressNextSpeech) {
            speechService.speak(text, null);
        }
    }

    private boolean handleMascotTouch(View target, MotionEvent event) {
        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                longPressed = false;
                if (longPressRunnable != null) interactionHandler.removeCallbacks(longPressRunnable);
                longPressRunnable = () -> {
                    longPressed = true;
                    if (speechService != null) {
                        speechService.stop();
                        speechService.setEnabled(false);
                        if (voiceButton != null) voiceButton.setText("Bật giọng");
                    }
                    if (animationController != null) {
                        animationController.stopMouthSync();
                        animationController.showSilentPose();
                        lastAnimation = MascotAnimationType.FRONT;
                    }
                    if (dialogue != null) {
                        lastDialogueText = "Méo im lặng nha. Giữ lại để Méo nói tiếp nghen.";
                        typewriter.start(lastDialogueText, TypewriterText.durationFor(lastDialogueText));
                    }
                };
                interactionHandler.postDelayed(longPressRunnable, 800L);
                resetSleepTimer();
                downRawX = event.getRawX();
                downRawY = event.getRawY();
                initialX = target.getTranslationX();
                initialY = target.getTranslationY();
                dragging = false;
                return true;

            case MotionEvent.ACTION_MOVE:
                float dx = event.getRawX() - downRawX;
                float dy = event.getRawY() - downRawY;
                if (Math.abs(dx) + Math.abs(dy) > 14f) {
                    // Hộp đang đóng/chưa mở xong thì chưa cho kéo.
                    if (lastAnimation == MascotAnimationType.BOX) return true;
                    dragging = true;
                    if (longPressRunnable != null) interactionHandler.removeCallbacks(longPressRunnable);
                }
                if (dragging) {
                    if (lastAnimation != MascotAnimationType.DRAG && animationController != null) {
                        animationController.playAnimation(MascotAnimationType.DRAG);
                        lastAnimation = MascotAnimationType.DRAG;
                        sayLocal("Ui, Méo bay nè!");
                    }
                    target.setTranslationX(initialX + dx);
                    target.setTranslationY(initialY + dy);
                }
                return true;

            case MotionEvent.ACTION_UP:
                if (longPressRunnable != null) interactionHandler.removeCallbacks(longPressRunnable);
                if (longPressed) {
                    resetSleepTimer();
                    return true;
                }
                if (dragging) {
                    if (animationController != null) animationController.playAnimation(MascotAnimationType.RELEASE);
                    lastAnimation = MascotAnimationType.RELEASE;
                    sayLocal("Ở đây cũng được nghen!");
                    target.animate().translationX(0f).translationY(0f)
                            .setDuration(220L).start();
                } else if (lastAnimation == MascotAnimationType.BOX) {
                    if (animationController != null) animationController.advanceBoxInteraction();
                } else {
                    viewModel.handleEvent(lastAnimation == MascotAnimationType.SLEEP
                            ? "wake" : "hello");
                }
                return true;

            case MotionEvent.ACTION_CANCEL:
                if (longPressRunnable != null) interactionHandler.removeCallbacks(longPressRunnable);
                target.animate().translationX(0f).translationY(0f)
                        .setDuration(180L).start();
                return true;

            default:
                return true;
        }
    }

    private void resetSleepTimer() {
        if (sleepRunnable != null) interactionHandler.removeCallbacks(sleepRunnable);
        sleepRunnable = () -> {
            if (viewModel != null && isAdded()) viewModel.handleEvent("sleep");
        };
        interactionHandler.postDelayed(sleepRunnable, 15_000L);
    }

    @Override
    public void onDestroyView() {
        interactionHandler.removeCallbacksAndMessages(null);
        sleepRunnable = null;
        longPressRunnable = null;
        if (typewriter != null) typewriter.cancel();
        if (animationController != null) animationController.release();
        if (speechService != null) speechService.stop();
        animationController = null;
        typewriter = null;
        dialogue = null;
        voiceButton = null;
        firstState = true;
        lastAnimation = null;
        lastDialogueText = null;
        silentSpeechRunnable = null;
        super.onDestroyView();
    }
}
