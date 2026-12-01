package com.roamroots.app.feature.passport.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

import androidx.fragment.app.Fragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.roamroots.app.MainActivity;
import com.roamroots.app.R;
import com.roamroots.app.core.model.PassportPlace;
import com.roamroots.app.mascot.domain.MascotAnimationType;
import com.roamroots.app.mascot.domain.MascotPlaceQuizBank;
import com.roamroots.app.mascot.infrastructure.MascotSpeechService;
import com.roamroots.app.mascot.presentation.MascotSpriteView;
import com.roamroots.app.mascot.presentation.PassportBoxMascotButtonController;

/**
 * Phần Bé Méo của màn Hộ chiếu: hộp Bé Méo (hoạt ảnh mở hộp) và đố vui nhận dấu (tối đa 3 lượt).
 * Tách riêng khỏi {@link PassportFragment} để Fragment gốc chỉ cần gọi {@link #attach(View)} và
 * {@link #release()}.
 *
 * <p>Đóng dấu qua đố vui đi theo cùng đường lưu của hộ chiếu ({@code PassportViewModel#stampByQuiz}).</p>
 */
final class PassportMascotHelper {
    private static final String PREF_QUIZ = "bemeo_stamp_quiz";
    private static final String KEY_TRIES_LEFT = "tries_left";
    private static final int MAX_QUIZ_TRIES = 3;

    private final Fragment fragment;
    private final PassportViewModel viewModel;

    private PassportBoxMascotButtonController boxMascotController;
    private final Handler boxHandler = new Handler(Looper.getMainLooper());
    private int boxAutoCount = 0;

    PassportMascotHelper(Fragment fragment, PassportViewModel viewModel) {
        this.fragment = fragment;
        this.viewModel = viewModel;
    }

    /** Gắn hộp Bé Méo (nếu layout có {@code ivPassportBoxMascot}) và bắt đầu lịch tự mở hộp. */
    void attach(View root) {
        ImageView ivBox = root.findViewById(R.id.ivPassportBoxMascot);
        if (ivBox == null) return;
        boxMascotController = new PassportBoxMascotButtonController(ivBox);
        ivBox.setOnClickListener(v -> {
            triggerBoxSequence(false);
            showMascotQuizInviteDialog();
        });
        startAutoBoxSchedule();
    }

    /** Dọn tài nguyên khi Fragment hủy view; trả Bé Méo nổi về trạng thái hiện. */
    void release() {
        boxHandler.removeCallbacksAndMessages(null);
        if (boxMascotController != null) {
            boxMascotController.release();
            boxMascotController = null;
        }
        setGlobalOverlayVisible(true);
    }

    // ---------------------------------------------------------------- Đố vui nhận dấu cùng Bé Méo (3 lượt)

    private int getTriesLeft() {
        SharedPreferences prefs = fragment.requireContext().getSharedPreferences(PREF_QUIZ, Context.MODE_PRIVATE);
        return prefs.getInt(KEY_TRIES_LEFT, MAX_QUIZ_TRIES);
    }

    private void setTriesLeft(int left) {
        fragment.requireContext().getSharedPreferences(PREF_QUIZ, Context.MODE_PRIVATE)
                .edit()
                .putInt(KEY_TRIES_LEFT, Math.max(0, left))
                .apply();
    }

    private void speakMascot(String text) {
        if (!fragment.isAdded()) return;
        MascotSpeechService speech = MascotSpeechService.getOrCreate(fragment.requireContext());
        if (speech != null && speech.isEnabled()) {
            speech.speak(text, null);
        }
    }

    /** Bước 1: Bé Méo hỏi người dùng có muốn tham gia trả lời câu hỏi nhận dấu không. */
    void showMascotQuizInviteDialog() {
        if (!fragment.isAdded()) return;
        int triesLeft = getTriesLeft();
        PassportPlace candidate = viewModel.pickRandomUnstampedPlace();

        if (candidate == null) {
            String doneMsg = "Oa! Bạn đã sưu tầm đủ toàn bộ con dấu rồi nè, giỏi quá đi!";
            speakMascot(doneMsg);
            new MaterialAlertDialogBuilder(fragment.requireContext())
                    .setTitle("Bé Méo chúc mừng!")
                    .setMessage(doneMsg)
                    .setPositiveButton("Tuyệt vời", null)
                    .show();
            return;
        }

        if (triesLeft <= 0) {
            String outOfTries = "Bạn đã dùng hết 3 lượt đố vui rồi! Hãy di chuyển tới gần địa điểm để tự động đóng dấu nhé!";
            speakMascot(outOfTries);
            showMascotReactionDialog(false, "Hết lượt đố vui (0/3)", outOfTries, false);
            return;
        }

        String inviteSpeech = "Bạn muốn đóng dấu không? Tham gia trả lời câu hỏi với Méo nha! Trả lời đúng sẽ có ngay một dấu địa điểm đó!";
        speakMascot(inviteSpeech);

        View header = buildMascotDialogView(MascotAnimationType.TALKING,
                "Bạn muốn đóng dấu không? Tham gia trả lời câu hỏi với Méo nhé!\n"
                        + "• Trả lời đúng: Nhận ngay 1 con dấu địa điểm đó.\n"
                        + "• Số lượt tối đa: " + triesLeft + "/" + MAX_QUIZ_TRIES + " lượt.");

        new MaterialAlertDialogBuilder(fragment.requireContext())
                .setTitle("Thử thách đóng dấu cùng Bé Méo")
                .setView(header)
                .setPositiveButton("Tham gia ngay (" + triesLeft + " lượt)", (d, w) -> startQuizQuestion())
                .setNegativeButton("Để sau", null)
                .show();
    }

    /** Bước 2: Hiển thị câu hỏi trắc nghiệm + 3 đáp án liên quan tới địa điểm chưa đóng dấu. */
    private void startQuizQuestion() {
        if (!fragment.isAdded()) return;
        int triesLeft = getTriesLeft();
        if (triesLeft <= 0) return;

        PassportPlace targetPlace = viewModel.pickRandomUnstampedPlace();
        if (targetPlace == null) return;

        MascotPlaceQuizBank.QuizQuestion quiz = MascotPlaceQuizBank.createForPlace(targetPlace);
        speakMascot(quiz.question);

        Context ctx = fragment.requireContext();
        LinearLayout container = new LinearLayout(ctx);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(20);
        container.setPadding(pad, dp(12), pad, dp(4));

        TextView tvQuestion = new TextView(ctx);
        tvQuestion.setText(quiz.question);
        tvQuestion.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        tvQuestion.setTypeface(Typeface.DEFAULT_BOLD);
        tvQuestion.setTextColor(Color.parseColor("#1B2B27"));
        tvQuestion.setPadding(0, 0, 0, dp(12));
        container.addView(tvQuestion);

        RadioGroup radioGroup = new RadioGroup(ctx);
        radioGroup.setOrientation(RadioGroup.VERTICAL);
        for (int i = 0; i < quiz.options.size(); i++) {
            RadioButton rb = new RadioButton(ctx);
            rb.setId(View.generateViewId());
            rb.setTag(i);
            rb.setText(quiz.options.get(i));
            rb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
            rb.setPadding(dp(8), dp(8), dp(8), dp(8));
            radioGroup.addView(rb);
        }
        container.addView(radioGroup);

        new MaterialAlertDialogBuilder(ctx)
                .setTitle("Địa điểm: " + targetPlace.getName() + " (Còn " + triesLeft + "/3 lượt)")
                .setView(container)
                .setPositiveButton("Trả lời", (dialog, which) -> {
                    int checkedId = radioGroup.getCheckedRadioButtonId();
                    if (checkedId == -1) {
                        if (fragment.getView() != null) {
                            Snackbar.make(fragment.getView(), "Bạn chưa chọn đáp án nào nè!", Snackbar.LENGTH_SHORT).show();
                        }
                        startQuizQuestion();
                        return;
                    }
                    View checkedView = radioGroup.findViewById(checkedId);
                    int chosen = (int) checkedView.getTag();
                    handleQuizAnswer(quiz, chosen == quiz.correctIndex);
                })
                .setNegativeButton("Bỏ qua", null)
                .show();
    }

    /** Bước 3: Xử lý kết quả — Đúng thì đóng dấu ngay; Sai thì trừ 1 lượt & hiện mèo an ủi. */
    private void handleQuizAnswer(MascotPlaceQuizBank.QuizQuestion quiz, boolean isCorrect) {
        if (!fragment.isAdded()) return;
        if (isCorrect) {
            String winMsg = "Chính xác luôn! Méo đóng ngay con dấu " + quiz.place.getName() + " vào sổ hộ chiếu cho bạn nè!";
            speakMascot(winMsg);

            viewModel.stampByQuiz(quiz.place, result -> {
                if (!fragment.isAdded()) return;
                fragment.requireActivity().runOnUiThread(() ->
                        showMascotReactionDialog(true, "Chúc mừng! Nhận dấu thành công", winMsg, false));
            });
        } else {
            int remaining = getTriesLeft() - 1;
            setTriesLeft(remaining);
            String comfortMsg = remaining > 0
                    ? "Tiếc quá sai mất rồi, đừng buồn nha! Méo ôm an ủi nè, bạn còn " + remaining + " lượt thử nữa đó!"
                    : "Ôi sai mất rồi, đừng buồn nha! Bạn đã hết 3 lượt đố vui, mình cùng đi dạo khám phá tiếp nhé!";
            speakMascot(comfortMsg);
            showMascotReactionDialog(false, "Bé Méo an ủi bạn nè", comfortMsg, remaining > 0);
        }
    }

    /** Hộp thoại hiển thị Bé Méo vui mừng (khi đúng) hoặc Bé Méo buồn/an ủi (khi sai). */
    private void showMascotReactionDialog(boolean happy, String title, String message, boolean canRetry) {
        if (!fragment.isAdded()) return;
        MascotAnimationType anim = happy ? MascotAnimationType.STAMP : MascotAnimationType.IDLE;
        View body = buildMascotDialogView(anim, message);

        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(fragment.requireContext())
                .setTitle(title)
                .setView(body);

        if (canRetry) {
            builder.setPositiveButton("Thử câu khác (" + getTriesLeft() + " lượt)", (d, w) -> startQuizQuestion());
            builder.setNegativeButton("Đóng", null);
        } else {
            builder.setPositiveButton("Xem sổ hộ chiếu", null);
        }
        builder.show();
    }

    private View buildMascotDialogView(MascotAnimationType animType, String message) {
        Context ctx = fragment.requireContext();
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        int pad = dp(16);
        box.setPadding(pad, dp(10), pad, dp(4));

        MascotSpriteView sprite = new MascotSpriteView(ctx);
        LinearLayout.LayoutParams catLp = new LinearLayout.LayoutParams(dp(140), dp(140));
        sprite.setLayoutParams(catLp);
        sprite.post(() -> {
            if (sprite.getController() != null) {
                sprite.getController().playAnimation(animType);
            }
        });
        box.addView(sprite);

        TextView tv = new TextView(ctx);
        tv.setText(message);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        tv.setTextColor(Color.parseColor("#1B2B27"));
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(8), dp(8), dp(8), 0);
        box.addView(tv);

        return box;
    }

    private int dp(int value) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                fragment.requireContext().getResources().getDisplayMetrics()));
    }

    // ---------------------------------------------------------------- Thùng carton góc trên bên phải

    private void setGlobalOverlayVisible(boolean visible) {
        if (fragment.getActivity() instanceof MainActivity) {
            ((MainActivity) fragment.getActivity()).setMascotOverlayVisible(visible);
        }
    }

    private void startAutoBoxSchedule() {
        boxHandler.removeCallbacksAndMessages(null);
        boxAutoCount = 0;
        scheduleNextAutoBox(1200L);
    }

    private void scheduleNextAutoBox(long delayMs) {
        if (boxAutoCount >= 2 || boxMascotController == null) return;
        boxHandler.postDelayed(() -> {
            if (!fragment.isAdded() || boxMascotController == null) return;
            boxAutoCount++;
            triggerBoxSequence(true);
        }, delayMs);
    }

    private void triggerBoxSequence(boolean scheduleFollowUp) {
        if (boxMascotController == null || boxMascotController.isPlaying()) return;
        setGlobalOverlayVisible(false);
        boxMascotController.playOpenSequence(() -> {
            setGlobalOverlayVisible(true);
            if (scheduleFollowUp && boxAutoCount < 2) {
                scheduleNextAutoBox(12_000L);
            }
        });
    }
}
