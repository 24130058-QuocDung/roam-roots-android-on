package com.roamroots.app.mascot.presentation;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import com.roamroots.app.R;
import com.roamroots.app.mascot.domain.MascotAnimationType;
import com.roamroots.app.mascot.infrastructure.MascotSpeechService;

import java.util.ArrayList;
import java.util.List;

/**
 * Điều khiển sprite Bé Méo theo kịch bản mascot.
 * Thứ tự Z mặc định: đuôi < chân < thân < tay < mắt < miệng < đạo cụ.
 * Riêng tư thế quay lưng (BACK): đuôi nằm phía trên thân (tail Z > body Z) để đúng góc nhìn từ sau.
 */
public final class MascotAnimationController {

    public interface BoxListener {
        /** 1 = chạm lần 1 (lắc hộp), 2 = chạm lần 2 (chui ra), 3 = đã nhảy ra xong. */
        void onBoxStage(int stage);
    }

    private final ImageView body, mouth, eyes, stamp, tail, legs, arm;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<Animator> animators = new ArrayList<>();
    private final List<Runnable> delayedTasks = new ArrayList<>();
    private Runnable frameTask, eyeTask, mouthTask;
    private int walkStep;
    private int patrolDir = 1;
    private boolean released, mouthOpen, mouthAllowed, boxBusy;
    private int boxStage;
    private MascotAnimationType currentType = MascotAnimationType.IDLE;
    private MascotAnimationType returnAfterError = MascotAnimationType.IDLE;
    private MascotAnimationType errorReturnOverride;

    private TextView stampText, zzzText;
    private View patrolLayer, spriteLayer;
    private BoxListener boxListener;

    public MascotAnimationController(ImageView body, ImageView mouth, ImageView eyes,
                                     ImageView stamp, ImageView tail, ImageView legs, ImageView arm) {
        this.body = body;
        this.mouth = mouth;
        this.eyes = eyes;
        this.stamp = stamp;
        this.tail = tail;
        this.legs = legs;
        this.arm = arm;
        applyLayerOrder();
        hideLayers();
        showSingle(R.drawable.meo_mat_truoc_0);
    }

    public void setOverlayTexts(TextView stampText, TextView zzzText) {
        this.stampText = stampText;
        this.zzzText = zzzText;
        if (stampText != null) stampText.setVisibility(View.GONE);
        if (zzzText != null) zzzText.setVisibility(View.GONE);
    }

    public void setPatrolLayers(View patrol, View sprite) {
        this.patrolLayer = patrol;
        this.spriteLayer = sprite;
    }

    public void setBoxListener(BoxListener listener) {
        this.boxListener = listener;
    }

    public void setErrorReturnType(MascotAnimationType type) {
        this.errorReturnOverride = type;
    }

    private void applyLayerOrder() {
        tail.setZ(-1f);
        legs.setZ(0f);
        body.setZ(1f);
        arm.setZ(2f);
        eyes.setZ(3f);
        mouth.setZ(4f);
        stamp.setZ(5f);
    }

    private float dp(float value) {
        return value * body.getResources().getDisplayMetrics().density;
    }

    private void pivot(View view, float fx, float fy) {
        if (view.getWidth() > 0 && view.getHeight() > 0) {
            view.setPivotX(view.getWidth() * fx);
            view.setPivotY(view.getHeight() * fy);
        } else {
            view.post(() -> {
                view.setPivotX(view.getWidth() * fx);
                view.setPivotY(view.getHeight() * fy);
            });
        }
    }

    public void playAnimation(MascotAnimationType type) {
        if (released) return;
        if (type == null) type = MascotAnimationType.IDLE;
        if (type == MascotAnimationType.ERROR && currentType != MascotAnimationType.ERROR) {
            if (errorReturnOverride != null) {
                returnAfterError = errorReturnOverride;
            } else {
                returnAfterError = (currentType == MascotAnimationType.RELEASE
                        || currentType == MascotAnimationType.DRAG)
                        ? MascotAnimationType.IDLE : currentType;
            }
        } else if (type != MascotAnimationType.ERROR) {
            currentType = type;
        }
        stopTasks();
        stopAnimators();
        hideLayers();
        resetTransforms();
        if (type != MascotAnimationType.DRAG && type != MascotAnimationType.RELEASE) resetPatrol();
        applyLayerOrder();
        mouthAllowed = false;
        boxBusy = false;

        switch (type) {
            case WAVE:
                setLayers(R.drawable.meo_vay_tay_1, R.drawable.duoi_meo_vay_tay_1,
                        0, R.drawable.tay_meo_vay_tay_1);
                pivot(arm, 0.59f, 0.60f);
                pivot(tail, 0.58f, 0.64f);
                rotateLoop(arm, -15f, 15f, 350L);
                rotateLoop(tail, -8f, 8f, 600L);
                break;
            case FRONT:
                setLayers(R.drawable.meo_mat_truoc_0, R.drawable.duoi_meo_mat_truoc_0, 0, 0);
                rotateLoop(tail, -10f, 10f, 900L);
                break;
            case BACK:
                // Quay lưng: đuôi nằm trên lưng (Z = 2f) và vẫy mạnh (-26 độ -> +26 độ)
                setLayers(R.drawable.meo_quay_lung_0, R.drawable.duoi_meo_quay_lung_0, 0, 0);
                tail.setZ(2f);
                tail.bringToFront();
                pivot(tail, 0.50f, 0.66f);
                rotateLoop(tail, -26f, 26f, 650L);
                break;
            case HAPPY:
                showSingle(R.drawable.meo_vui_ve_3);
                body.setScaleX(1.35f);
                body.setScaleY(1.35f);
                bounceFinite(body, 6, 12f, () -> {
                    body.setScaleX(1f);
                    body.setScaleY(1f);
                });
                break;
            case SLEEP:
                setLayers(R.drawable.meo_ngu_5, R.drawable.duoi_meo_ngu_5, 0, 0);
                floatLoop(body, "scaleX", 1f, 1.05f, 1500L);
                floatLoop(body, "scaleY", 1f, 1.05f, 1500L);
                floatLoop(tail, "scaleX", 1f, 1.025f, 1500L);
                floatLoop(tail, "scaleY", 1f, 1.025f, 1500L);
                rotateLoop(tail, -4f, 4f, 1200L);
                startZzz();
                break;
            case WAKE:
                // Mắt nheo nheo chớp chậm rãi, giữ nguyên frame mắt cuối cùng đến hết thời gian
                setLayers(R.drawable.meo_day_6, R.drawable.duoi_meo_day_6, 0, 0);
                playEyes(new int[]{
                        R.drawable.mat_meo_day_1,
                        R.drawable.mat_meo_day_2,
                        R.drawable.mat_meo_day_3,
                        R.drawable.mat_meo_day_2,
                        R.drawable.mat_meo_day_1,
                        R.drawable.mat_meo_day_3,
                        R.drawable.mat_meo_day_2,
                        R.drawable.mat_meo_day_3
                }, 420L, false);
                post(3800L, () -> {
                    bounceFinite(body, 1, 10f, null);
                    post(750L, () -> playAnimation(MascotAnimationType.IDLE));
                });
                break;
            case TALKING:
                setLayers(R.drawable.meo_noi_chuyen_1, R.drawable.duoi_meo_noi_chuyen_1, 0, 0);
                mouthAllowed = true;
                mouth.setImageResource(R.drawable.meo_noi_chuyen_mieng_dong_1);
                mouth.setVisibility(View.VISIBLE);
                rotateLoop(tail, -7f, 7f, 600L);
                break;
            case DRINK_TEA:
                setLayers(R.drawable.meo_uong_ts_2, R.drawable.duoi_meo_uong_ts_2, 0, 0);
                playEyes(new int[]{R.drawable.mat_meo_mo_uong_ts_2,
                        R.drawable.mat_meo_nhay_uong_ts_2}, 950L, true);
                rotateLoop(tail, -6f, 6f, 700L);
                break;
            case WALKING:
                startWalkingFrames();
                rotateLoop(tail, -8f, 8f, 600L);
                startPatrol();
                break;
            case BOX:
                boxStage = 0;
                showSingle(R.drawable.meo_hop57);
                scheduleBoxNudge();
                break;
            case STAMP:
                startStampSequence();
                break;
            case COMFORT:
                setLayers(R.drawable.meo_an_ui_4, 0, 0, 0);
                playEyes(new int[]{R.drawable.meo_an_ui_mat_1, R.drawable.meo_an_ui_mat_2,
                        R.drawable.meo_an_ui_mat_3, R.drawable.meo_an_ui_mat_4}, 400L, true);
                break;
            case ERROR:
                setLayers(R.drawable.meo_lac_dau41, 0, 0, R.drawable.meo_lac_dau40);
                eyes.setImageResource(R.drawable.meo_lac_dau39);
                eyes.setVisibility(View.VISIBLE);
                pivot(eyes, 0.52f, 0.36f);
                rotateLoop(eyes, -10f, 10f, 150L);
                rotateLoop(arm, -4f, 4f, 300L);
                post(2400L, () -> playAnimation(returnAfterError));
                break;
            case DRAG:
                setLayers(R.drawable.meo_tha_troi47, R.drawable.meo_tha_troi50,
                        R.drawable.meo_tha_troi49, R.drawable.meo_tha_troi48);
                pivot(legs, 0.50f, 0.68f);
                pivot(arm, 0.50f, 0.54f);
                rotateLoop(legs, -5f, 5f, 220L);
                rotateLoop(arm, -6f, 6f, 300L);
                break;
            case RELEASE:
                showSingle(R.drawable.meo_tha_troi51);
                post(350L, () -> playAnimation(MascotAnimationType.IDLE));
                break;
            case IDLE:
            default:
                setIdleLayers();
                floatLoop(arm, "rotation", -2f, 2f, 800L);
                rotateLoop(tail, -8f, 8f, 600L);
                break;
        }
    }

    private void setIdleLayers() {
        setLayers(R.drawable.meo_dung34, R.drawable.meo_dung37,
                R.drawable.meo_dung36, R.drawable.meo_dung35);
    }

    public void showSilentPose() {
        if (released) return;
        stopTasks();
        stopAnimators();
        hideLayers();
        resetTransforms();
        resetPatrol();
        currentType = MascotAnimationType.FRONT;
        mouthAllowed = false;
        setLayers(R.drawable.meo_mat_truoc_0, R.drawable.duoi_meo_mat_truoc_0, 0, 0);
    }

    public void playBounce() {
        if (!released) bounceFinite(body, 1, 12f, null);
    }

    public MascotAnimationType getCurrentType() {
        return currentType;
    }

    public boolean isBoxBusy() {
        return boxBusy;
    }

    public void advanceBoxInteraction() {
        if (released) return;
        if (currentType != MascotAnimationType.BOX) {
            playAnimation(MascotAnimationType.BOX);
            return;
        }
        if (boxBusy) return;
        if (boxStage == 0) {
            boxStage = 1;
            boxBusy = true;
            stopTasks();
            stopAnimators();
            resetTransforms();
            showSingle(R.drawable.meo_hop57);
            ObjectAnimator shake = ObjectAnimator.ofFloat(body, "rotation", 0f, -8f, 8f, -8f, 0f);
            shake.setDuration(300L);
            animators.add(shake);
            shake.start();
            if (boxListener != null) boxListener.onBoxStage(1);
            post(300L, () -> showSingle(R.drawable.meo_hop58));
            post(600L, () -> showSingle(R.drawable.meo_hop59));
            post(1100L, () -> boxBusy = false);
        } else if (boxStage == 1) {
            boxStage = 2;
            boxBusy = true;
            stopTasks();
            stopAnimators();
            resetTransforms();
            showSingle(R.drawable.meo_hop60);
            bounceFinite(body, 1, 12f, null);
            if (boxListener != null) boxListener.onBoxStage(2);
            post(1100L, () -> {
                boxBusy = false;
                playAnimation(MascotAnimationType.IDLE);
                if (boxListener != null) boxListener.onBoxStage(3);
            });
        }
    }

    private void scheduleBoxNudge() {
        post(2000L, () -> {
            if (currentType == MascotAnimationType.BOX && boxStage == 0 && !boxBusy) {
                bounceFinite(body, 1, 6f, null);
                scheduleBoxNudge();
            }
        });
    }

    /**
     * Cảnh đóng dấu kéo dài: giơ dấu -> dập mạnh -> rung lắc toàn màn hình, phát tiếng "Bạm!" lớn và hiện chữ "BẠM!" in dưới chân mèo.
     */
    private void startStampSequence() {
        setLayers(R.drawable.meo_dong_dau44, 0, 0, 0);
        stamp.setImageResource(R.drawable.meo_dong_dau45);
        stamp.setVisibility(View.VISIBLE);
        stamp.setTranslationY(-dp(28f));

        post(450L, () -> floatOnce(stamp, "translationY", -dp(28f), 0f, 140L, null));
        post(600L, () -> {
            stamp.setTranslationY(0f);
            body.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);

            // Rung lắc toàn bộ màn hình khi dập dấu
            View rootScreen = body.getRootView();
            if (rootScreen != null) {
                ObjectAnimator screenShake = ObjectAnimator.ofPropertyValuesHolder(
                        rootScreen,
                        PropertyValuesHolder.ofFloat("translationX",
                                0f, -dp(10f), dp(10f), -dp(8f), dp(8f), -dp(5f), dp(5f), -dp(2f), dp(2f), 0f),
                        PropertyValuesHolder.ofFloat("translationY",
                                0f, dp(6f), -dp(6f), dp(4f), -dp(4f), dp(2f), -dp(2f), 0f)
                );
                screenShake.setDuration(420L);
                screenShake.addListener(new AnimatorListenerAdapter() {
                    @Override public void onAnimationEnd(Animator animation) {
                        animators.remove(animation);
                        rootScreen.setTranslationX(0f);
                        rootScreen.setTranslationY(0f);
                    }
                });
                animators.add(screenShake);
                screenShake.start();
            }

            // Phát tiếng "Bạm!" lớn
            MascotSpeechService speech = MascotSpeechService.getOrCreate(body.getContext());
            if (speech != null && speech.isEnabled()) {
                speech.speak("Bạm!", null);
            }

            // Hiển thị chữ "BẠM!" in ngay dưới chân mèo kèm hiệu ứng rung lắc
            if (stampText != null) {
                stampText.setText("BẠM!");
                stampText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f);
                stampText.setTypeface(Typeface.DEFAULT_BOLD);
                stampText.setTextColor(Color.parseColor("#E04F33"));
                stampText.setZ(10f);
                if (stampText.getLayoutParams() instanceof FrameLayout.LayoutParams) {
                    FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) stampText.getLayoutParams();
                    lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
                    lp.bottomMargin = Math.round(dp(6f));
                    stampText.setLayoutParams(lp);
                }
                stampText.setVisibility(View.VISIBLE);
                stampText.setAlpha(1f);
                stampText.setScaleX(0.6f);
                stampText.setScaleY(0.6f);
                stampText.animate().scaleX(1.2f).scaleY(1.2f).setDuration(160L).withEndAction(() ->
                        stampText.animate().scaleX(1f).scaleY(1f).setDuration(120L).start()
                ).start();

                ObjectAnimator textShake = ObjectAnimator.ofPropertyValuesHolder(
                        stampText,
                        PropertyValuesHolder.ofFloat("rotation", 0f, -8f, 8f, -6f, 6f, -3f, 3f, 0f),
                        PropertyValuesHolder.ofFloat("alpha", 1f, 0.55f, 1f)
                );
                textShake.setDuration(450L);
                animators.add(textShake);
                textShake.start();
            }
        });

        // Giữ cảnh đóng dấu và chữ "BẠM!" lâu (tổng ~3 giây) rồi mới chuyển sang HAPPY
        post(3000L, () -> {
            stamp.setVisibility(View.GONE);
            if (stampText != null) {
                stampText.setRotation(0f);
                stampText.setVisibility(View.GONE);
            }
            playAnimation(MascotAnimationType.HAPPY);
        });
    }

    private void startZzz() {
        if (zzzText == null) return;
        zzzText.setVisibility(View.VISIBLE);
        ObjectAnimator a = ObjectAnimator.ofPropertyValuesHolder(zzzText,
                PropertyValuesHolder.ofFloat("translationY", 0f, -dp(24f)),
                PropertyValuesHolder.ofFloat("alpha", 1f, 0f));
        a.setDuration(2000L);
        a.setRepeatMode(ValueAnimator.RESTART);
        a.setRepeatCount(ValueAnimator.INFINITE);
        animators.add(a);
        a.start();
    }

    private void startWalkingFrames() {
        walkStep = 0;
        applyWalkStep();
        startWalkFrameTask();
        floatLoop(body, "translationY", -dp(2f), dp(2f), 400L);
    }

    private void applyWalkStep() {
        if (walkStep == 2) {
            body.setImageResource(R.drawable.meo_di_chuyen30);
            body.setVisibility(View.VISIBLE);
            setLayer(tail, R.drawable.meo_di_chuyen32);
            setLayer(arm, R.drawable.meo_di_chuyen31);
            setLayer(legs, 0);
        } else {
            body.setImageResource(R.drawable.than_meo_15);
            body.setVisibility(View.VISIBLE);
            setLayer(tail, R.drawable.duoi_meo_di_15);
            setLayer(arm, R.drawable.tay_meo);
            setLayer(legs, walkStep == 0 ? R.drawable.chan_meo_15 : R.drawable.chan_meo_di_15);
        }
    }

    private void startWalkFrameTask() {
        if (frameTask != null) handler.removeCallbacks(frameTask);
        frameTask = new Runnable() {
            @Override public void run() {
                if (released || frameTask != this) return;
                walkStep = (walkStep + 1) % 3;
                applyWalkStep();
                handler.postDelayed(this, 200L);
            }
        };
        handler.postDelayed(frameTask, 200L);
    }

    private void startPatrol() {
        if (patrolLayer == null || spriteLayer == null) return;
        patrolDir = 1;
        patrolSegment();
    }

    private void patrolSegment() {
        if (released || currentType != MascotAnimationType.WALKING) return;
        View stage = (View) patrolLayer.getParent();
        if (stage == null || stage.getWidth() == 0 || spriteLayer.getWidth() == 0) {
            post(100L, this::patrolSegment);
            return;
        }
        float range = stage.getWidth() / 2f - spriteLayer.getWidth() * 0.30f;
        if (range <= 0f) return;
        float from = patrolLayer.getTranslationX();
        float target = patrolDir * range;
        long duration = Math.max(300L, (long) (Math.abs(target - from) / dp(50f) * 1000f));
        spriteLayer.setScaleX(patrolDir > 0 ? 1f : -1f);
        floatOnce(patrolLayer, "translationX", from, target, duration, () -> {
            if (frameTask != null) handler.removeCallbacks(frameTask);
            frameTask = null;
            setIdleLayers();
            post(2000L, () -> {
                patrolDir = -patrolDir;
                walkStep = 0;
                applyWalkStep();
                startWalkFrameTask();
                patrolSegment();
            });
        });
    }

    private void resetPatrol() {
        if (patrolLayer != null) patrolLayer.setTranslationX(0f);
        if (spriteLayer != null) spriteLayer.setScaleX(1f);
    }

    private void setLayers(int bodyRes, int tailRes, int legsRes, int armRes) {
        body.setImageResource(bodyRes);
        body.setVisibility(View.VISIBLE);
        setLayer(tail, tailRes);
        setLayer(legs, legsRes);
        setLayer(arm, armRes);
    }

    private void setLayer(ImageView view, int resource) {
        if (resource == 0) view.setVisibility(View.GONE);
        else {
            view.setImageResource(resource);
            view.setVisibility(View.VISIBLE);
        }
    }

    private void showSingle(int resource) {
        body.setImageResource(resource);
        body.setVisibility(View.VISIBLE);
        tail.setVisibility(View.GONE);
        legs.setVisibility(View.GONE);
        arm.setVisibility(View.GONE);
        eyes.setVisibility(View.GONE);
        mouth.setVisibility(View.GONE);
        stamp.setVisibility(View.GONE);
    }

    private void playEyes(int[] values, long delay, boolean loop) {
        if (values == null || values.length == 0) return;
        eyes.setImageResource(values[0]);
        eyes.setVisibility(View.VISIBLE);
        final int[] index = {0};
        eyeTask = new Runnable() {
            @Override public void run() {
                if (released || eyeTask != this) return;
                index[0]++;
                if (index[0] >= values.length) {
                    if (!loop) {
                        // Giữ nguyên frame mắt cuối cùng để mèo không bị mất mắt trong những giây cuối
                        eyeTask = null;
                        eyes.setImageResource(values[values.length - 1]);
                        eyes.setVisibility(View.VISIBLE);
                        return;
                    }
                    index[0] = 0;
                }
                eyes.setImageResource(values[index[0]]);
                handler.postDelayed(this, delay);
            }
        };
        handler.postDelayed(eyeTask, delay);
    }

    public void startMouthSync() {
        if (released || !mouthAllowed || mouthTask != null) return;
        mouthOpen = false;
        mouth.setImageResource(R.drawable.meo_noi_chuyen_mieng_dong_1);
        mouth.setVisibility(View.VISIBLE);
        mouthTask = new Runnable() {
            @Override public void run() {
                if (released || mouthTask != this) return;
                mouthOpen = !mouthOpen;
                mouth.setImageResource(mouthOpen ? R.drawable.meo_noi_chuyen_mieng_mo_1
                        : R.drawable.meo_noi_chuyen_mieng_dong_1);
                handler.postDelayed(this, 180L);
            }
        };
        handler.post(mouthTask);
    }

    public void startMouthSyncFor(long durationMs) {
        if (released || !mouthAllowed) return;
        startMouthSync();
        post(durationMs, this::stopMouthSync);
    }

    public void stopMouthSync() {
        if (mouthTask != null) handler.removeCallbacks(mouthTask);
        mouthTask = null;
        mouthOpen = false;
        if (mouthAllowed) {
            mouth.setImageResource(R.drawable.meo_noi_chuyen_mieng_dong_1);
            mouth.setVisibility(View.VISIBLE);
        } else {
            mouth.setVisibility(View.GONE);
        }
    }

    private void bounceFinite(View view, int cycles, float heightDp, Runnable end) {
        ObjectAnimator animator = ObjectAnimator.ofFloat(view, "translationY", 0f, -dp(heightDp), 0f);
        animator.setDuration(340L);
        animator.setRepeatCount(Math.max(0, cycles - 1));
        animator.setRepeatMode(ValueAnimator.RESTART);
        animator.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                animators.remove(animation);
                view.setTranslationY(0f);
                if (!released && end != null) end.run();
            }
        });
        animators.add(animator);
        animator.start();
    }

    private void rotateLoop(View view, float from, float to, long duration) {
        floatLoop(view, "rotation", from, to, duration);
    }

    private void floatLoop(View view, String property, float from, float to, long duration) {
        ObjectAnimator a = ObjectAnimator.ofFloat(view, property, from, to);
        a.setDuration(duration);
        a.setRepeatMode(ValueAnimator.REVERSE);
        a.setRepeatCount(ValueAnimator.INFINITE);
        a.start();
        animators.add(a);
    }

    private void floatOnce(View view, String property, float from, float to,
                           long duration, Runnable end) {
        ObjectAnimator a = ObjectAnimator.ofFloat(view, property, from, to);
        a.setDuration(duration);
        final boolean[] cancelled = {false};
        a.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationCancel(Animator animation) {
                cancelled[0] = true;
            }
            @Override public void onAnimationEnd(Animator animation) {
                animators.remove(animation);
                if (!released && !cancelled[0] && end != null) end.run();
            }
        });
        animators.add(a);
        a.start();
    }

    private void post(long delay, Runnable task) {
        Runnable wrapped = new Runnable() {
            @Override public void run() {
                delayedTasks.remove(this);
                if (!released) task.run();
            }
        };
        delayedTasks.add(wrapped);
        handler.postDelayed(wrapped, delay);
    }

    private void stopTasks() {
        if (frameTask != null) handler.removeCallbacks(frameTask);
        if (eyeTask != null) handler.removeCallbacks(eyeTask);
        if (mouthTask != null) handler.removeCallbacks(mouthTask);
        for (Runnable task : new ArrayList<>(delayedTasks)) handler.removeCallbacks(task);
        delayedTasks.clear();
        frameTask = eyeTask = mouthTask = null;
    }

    private void stopAnimators() {
        for (Animator animator : new ArrayList<>(animators)) animator.cancel();
        animators.clear();
        for (View view : new View[]{body, tail, legs, arm, eyes, mouth, stamp}) view.animate().cancel();
        if (patrolLayer != null) patrolLayer.animate().cancel();
    }

    private void hideLayers() {
        mouth.setVisibility(View.GONE);
        eyes.setVisibility(View.GONE);
        stamp.setVisibility(View.GONE);
        tail.setVisibility(View.GONE);
        legs.setVisibility(View.GONE);
        arm.setVisibility(View.GONE);
        if (stampText != null) stampText.setVisibility(View.GONE);
        if (zzzText != null) {
            zzzText.setVisibility(View.GONE);
            zzzText.setTranslationY(0f);
            zzzText.setAlpha(1f);
        }
    }

    private void resetTransforms() {
        for (View view : new View[]{body, mouth, eyes, stamp, tail, legs, arm}) {
            view.setRotation(0f);
            view.setTranslationX(0f);
            view.setTranslationY(0f);
            view.setScaleX(1f);
            view.setScaleY(1f);
            view.setAlpha(1f);
        }
    }

    public void release() {
        if (released) return;
        released = true;
        stopTasks();
        stopAnimators();
        handler.removeCallbacksAndMessages(null);
        hideLayers();
    }
}