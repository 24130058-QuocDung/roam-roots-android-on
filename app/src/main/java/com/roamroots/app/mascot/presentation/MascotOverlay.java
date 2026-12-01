package com.roamroots.app.mascot.presentation;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.roamroots.app.mascot.domain.MascotAnimationType;
import com.roamroots.app.mascot.infrastructure.MascotSpeechService;

import java.util.Random;

/**
 * Bé Méo nổi trên màn hình:
 * - Tự động ngủ yên tĩnh (không nói thành tiếng) đúng sau 30 giây không thao tác trên màn hình.
 * - Khi đang ngủ tuyệt đối không phát câu uống trà sữa hay tự ý nói chuyện.
 */
public final class MascotOverlay {
    private static final int CAT_SIZE_DP = 190;
    private static final float SPEED_DP_PER_SEC = 70f;
    private static final long IDLE_SLEEP_MS = 30_000L;

    public static boolean justAuthenticated = false;

    private boolean introRunning;
    private boolean isSleeping;
    private boolean justWokeUp;
    private int turnBackRemaining = 0;

    private final Activity activity;
    private final FrameLayout content;
    private final MascotSpriteView cat;
    private final TextView floatingBubble;
    private final TextView zzzView;
    private final boolean ownBubble;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random random = new Random();
    private final int startBottomMarginDp;
    private final float touchSlop;

    private String screenEvent;
    private boolean placed;
    private boolean dragging;
    private ValueAnimator roamAnimator;
    private ObjectAnimator zzzAnimator;
    private Runnable roamTask;
    private Runnable hideBubbleTask;
    private Runnable followTask;
    private Runnable sleepTask;
    private Runnable turnBackTask;
    private Runnable milkTeaTask;

    private float downRawX, downRawY, startTx, startTy;

    private MascotOverlay(Activity activity, int bottomMarginDp, @Nullable TextView externalBubble) {
        this.activity = activity;
        this.startBottomMarginDp = bottomMarginDp;
        this.touchSlop = ViewConfiguration.get(activity).getScaledTouchSlop();
        content = activity.findViewById(android.R.id.content);

        MascotSpeechService.getOrCreate(activity);

        cat = new MascotSpriteView(activity);
        cat.setLayoutParams(new FrameLayout.LayoutParams(dp(CAT_SIZE_DP), dp(CAT_SIZE_DP),
                Gravity.TOP | Gravity.START));
        cat.setElevation(dp(12));
        cat.setIdleType(MascotAnimationType.WALKING);

        zzzView = createZzzView();
        zzzView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.START));
        zzzView.setVisibility(View.GONE);

        if (externalBubble != null) {
            ownBubble = false;
            floatingBubble = null;
            cat.bindBubble(externalBubble);
        } else {
            ownBubble = true;
            floatingBubble = createBubble();
            floatingBubble.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP | Gravity.START));
            floatingBubble.setVisibility(View.GONE);
            content.addView(floatingBubble);
            cat.bindBubble(floatingBubble);
        }
        content.addView(cat);
        content.addView(zzzView);
        cat.setOnTouchListener(this::onCatTouch);

        installGlobalTouchObserver();

        startRoaming();
        scheduleSleepAfter(IDLE_SLEEP_MS);
        scheduleOccasionalMilkTea();
    }

    private void installGlobalTouchObserver() {
        View decor = activity.getWindow() != null ? activity.getWindow().getDecorView() : content;
        decor.setOnTouchListener((v, event) -> {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                onUserScreenActivity();
            }
            return false;
        });
    }

    /** Gọi mỗi khi người dùng chạm màn hình hoặc chuyển tab để đếm lại 30 giây chờ ngủ. */
    public void onUserScreenActivity() {
        if (!isSleeping && !introRunning) {
            scheduleSleepAfter(IDLE_SLEEP_MS);
        }
    }

    public static MascotOverlay attach(Activity activity, int bottomMarginDp,
                                       @Nullable TextView externalBubble) {
        return new MascotOverlay(activity, bottomMarginDp, externalBubble);
    }

    public void setScreenEvent(String event) {
        this.screenEvent = event;
    }

    public void setVisible(boolean visible) {
        cat.setVisibility(visible ? View.VISIBLE : View.GONE);
        if (!visible) {
            if (floatingBubble != null) floatingBubble.setVisibility(View.GONE);
            hideZzz();
            stopRoaming();
            if (sleepTask != null) handler.removeCallbacks(sleepTask);
            if (milkTeaTask != null) handler.removeCallbacks(milkTeaTask);
        } else {
            if (!isSleeping) {
                startRoaming();
                scheduleOccasionalMilkTea();
            }
            scheduleSleepAfter(IDLE_SLEEP_MS);
        }
    }

    public void playPostAuthTurnBackSequence(String name) {
        final String who = (name == null || name.trim().isEmpty()) ? "bạn" : name.trim();
        final int w = content.getWidth();
        final int h = content.getHeight();
        if (w == 0 || h == 0) {
            handler.postDelayed(() -> playPostAuthTurnBackSequence(name), 150L);
            return;
        }
        introRunning = true;
        isSleeping = false;
        hideZzz();
        stopRoaming();
        if (sleepTask != null) handler.removeCallbacks(sleepTask);
        if (hideBubbleTask != null) handler.removeCallbacks(hideBubbleTask);

        final float size = dp(CAT_SIZE_DP);
        placed = true;
        cat.setScaleX(1f);
        cat.setTranslationX((w - size) / 2f);
        cat.setTranslationY((h - size) / 2f);

        if (ownBubble) {
            floatingBubble.setVisibility(View.VISIBLE);
            startFollowBubble();
        }

        cat.show("hello", "Meo meo! Chào " + who + ", mừng bạn đến với Sài Gòn!", 2800L, () -> {
            MascotAnimationController c = cat.getController();
            if (c != null) {
                cat.setScaleX(1f);
                c.playAnimation(MascotAnimationType.BACK);
            }
            handler.postDelayed(() -> {
                if (cat.getController() != null) {
                    cat.getController().playAnimation(MascotAnimationType.FRONT);
                    cat.getController().playBounce();
                }
                handler.postDelayed(() -> {
                    if (ownBubble) {
                        hideBubbleTask = () -> floatingBubble.setVisibility(View.GONE);
                        handler.postDelayed(hideBubbleTask, 700L);
                    }
                    introRunning = false;
                    turnBackRemaining = 1;
                    scheduleNextTurnBack(15_000L);
                    scheduleRoam(500L);
                    scheduleSleepAfter(IDLE_SLEEP_MS);
                }, 1100L);
            }, 4200L);
        });
    }

    private void scheduleNextTurnBack(long delayMs) {
        if (turnBackTask != null) handler.removeCallbacks(turnBackTask);
        if (turnBackRemaining <= 0) return;
        turnBackTask = () -> {
            if (turnBackRemaining <= 0 || cat.getVisibility() != View.VISIBLE || isSleeping || dragging || introRunning) {
                if (turnBackRemaining > 0) scheduleNextTurnBack(8_000L);
                return;
            }
            turnBackRemaining--;
            stopRoaming();
            MascotAnimationController c = cat.getController();
            if (c != null) {
                cat.setScaleX(1f);
                c.playAnimation(MascotAnimationType.BACK);
                handler.postDelayed(() -> {
                    if (cat.getController() != null && !isSleeping) {
                        cat.getController().playAnimation(MascotAnimationType.FRONT);
                        cat.getController().playBounce();
                    }
                    handler.postDelayed(() -> {
                        if (!isSleeping) scheduleRoam(300L);
                    }, 800L);
                }, 4200L);
            }
            if (turnBackRemaining > 0) {
                scheduleNextTurnBack(16_000L);
            }
        };
        handler.postDelayed(turnBackTask, delayMs);
    }

    public void show(String event) {
        show(event, "", 0L);
    }

    public void show(String event, String fullText) {
        show(event, fullText, 0L);
    }

    public void show(String event, String fullText, long typeMs) {
        wakeUpIfSleeping(false);
        stopRoaming();
        if (sleepTask != null) handler.removeCallbacks(sleepTask);
        if (hideBubbleTask != null) handler.removeCallbacks(hideBubbleTask);

        if (ownBubble) {
            floatingBubble.setVisibility(View.VISIBLE);
            startFollowBubble();
        }

        cat.show(event, fullText == null ? "" : fullText, typeMs, () -> {
            if (ownBubble) {
                hideBubbleTask = () -> floatingBubble.setVisibility(View.GONE);
                handler.postDelayed(hideBubbleTask, 900L);
            }
            scheduleRoam(800L);
            scheduleSleepAfter(IDLE_SLEEP_MS);
        });
    }

    // ---------------------------------------------------------------- Ngủ yên tĩnh sau 30s

    private void scheduleSleepAfter(long delayMs) {
        if (sleepTask != null) handler.removeCallbacks(sleepTask);
        sleepTask = this::enterSleepState;
        handler.postDelayed(sleepTask, delayMs);
    }

    private void enterSleepState() {
        if (isSleeping || dragging || introRunning || cat.getVisibility() != View.VISIBLE) {
            if (!isSleeping && cat.getVisibility() == View.VISIBLE) {
                scheduleSleepAfter(5_000L);
            }
            return;
        }
        isSleeping = true;
        stopRoaming();
        // Hủy toàn bộ hẹn giờ trà sữa và dừng giọng nói để lúc ngủ tuyệt đối không nói nhảm
        if (milkTeaTask != null) handler.removeCallbacks(milkTeaTask);
        if (hideBubbleTask != null) handler.removeCallbacks(hideBubbleTask);
        if (ownBubble && floatingBubble != null) {
            floatingBubble.setVisibility(View.GONE);
        }
        MascotSpeechService speech = MascotSpeechService.getOrCreate(activity);
        if (speech != null) {
            speech.stop();
        }

        cat.setScaleX(1f);
        if (cat.getController() != null) {
            cat.getController().playAnimation(MascotAnimationType.SLEEP);
        }
        showZzzOverCat();
    }

    private void wakeUpIfSleeping(boolean speakWake) {
        if (!isSleeping) return;
        isSleeping = false;
        hideZzz();
        scheduleOccasionalMilkTea();
        if (speakWake) {
            if (hideBubbleTask != null) handler.removeCallbacks(hideBubbleTask);
            if (ownBubble) {
                floatingBubble.setVisibility(View.VISIBLE);
                startFollowBubble();
            }
            cat.show("wake", "Méo dậy rồi nè! Mình đi chơi tiếp thôi!", 3400L, () -> {
                if (ownBubble) {
                    hideBubbleTask = () -> floatingBubble.setVisibility(View.GONE);
                    handler.postDelayed(hideBubbleTask, 1500L);
                }
                scheduleRoam(1800L);
                scheduleSleepAfter(IDLE_SLEEP_MS);
            });
        } else if (cat.getController() != null) {
            cat.getController().playAnimation(MascotAnimationType.WAKE);
        }
    }

    private void showZzzOverCat() {
        zzzView.setVisibility(View.VISIBLE);
        if (zzzAnimator != null) zzzAnimator.cancel();
        zzzAnimator = ObjectAnimator.ofPropertyValuesHolder(
                zzzView,
                PropertyValuesHolder.ofFloat("translationY", 0f, -dp(26)),
                PropertyValuesHolder.ofFloat("alpha", 1f, 0.15f)
        );
        zzzAnimator.setDuration(1800L);
        zzzAnimator.setRepeatMode(ValueAnimator.RESTART);
        zzzAnimator.setRepeatCount(ValueAnimator.INFINITE);
        zzzAnimator.start();
        updateZzzPosition();
    }

    private void updateZzzPosition() {
        float size = dp(CAT_SIZE_DP);
        float zx = cat.getTranslationX() + size * 0.65f;
        float zy = Math.max(dp(12), cat.getTranslationY() + size * 0.18f);
        zzzView.setX(zx);
        zzzView.setY(zy);
    }

    private void hideZzz() {
        if (zzzAnimator != null) {
            zzzAnimator.cancel();
            zzzAnimator = null;
        }
        zzzView.setVisibility(View.GONE);
    }

    // ---------------------------------------------------------------- Uống trà sữa (chỉ khi đang thức)

    private void scheduleOccasionalMilkTea() {
        if (milkTeaTask != null) handler.removeCallbacks(milkTeaTask);
        long delay = 120_000L + random.nextInt(30_000);
        milkTeaTask = () -> {
            if (isSleeping) return;
            if (cat.getVisibility() == View.VISIBLE && !dragging && !introRunning) {
                stopRoaming();
                if (sleepTask != null) handler.removeCallbacks(sleepTask);
                if (hideBubbleTask != null) handler.removeCallbacks(hideBubbleTask);
                cat.setScaleX(1f);
                if (ownBubble) {
                    floatingBubble.setVisibility(View.VISIBLE);
                    startFollowBubble();
                }
                cat.show("milk_tea", "Trời Sài Gòn nắng quá, làm ngụm trà sữa trân châu cho mát nè!", 3200L, () -> {
                    if (isSleeping) return;
                    if (ownBubble) {
                        hideBubbleTask = () -> floatingBubble.setVisibility(View.GONE);
                        handler.postDelayed(hideBubbleTask, 1200L);
                    }
                    scheduleRoam(1500L);
                    scheduleSleepAfter(IDLE_SLEEP_MS);
                });
            }
            if (!isSleeping) {
                scheduleOccasionalMilkTea();
            }
        };
        handler.postDelayed(milkTeaTask, delay);
    }

    // ---------------------------------------------------------------- Đi lang thang

    private void scheduleRoam(long delayMs) {
        if (roamTask != null) handler.removeCallbacks(roamTask);
        roamTask = this::startRoaming;
        handler.postDelayed(roamTask, delayMs);
    }

    private void stopRoaming() {
        if (roamTask != null) handler.removeCallbacks(roamTask);
        roamTask = null;
        if (roamAnimator != null) {
            ValueAnimator a = roamAnimator;
            roamAnimator = null;
            a.cancel();
        }
    }

    private void startRoaming() {
        stopRoaming();
        if (isSleeping || dragging || introRunning
                || cat.getController() == null || cat.getVisibility() != View.VISIBLE) return;
        final int w = content.getWidth();
        final int h = content.getHeight();
        if (w == 0 || h == 0) {
            roamTask = this::startRoaming;
            handler.postDelayed(roamTask, 150L);
            return;
        }
        final float size = dp(CAT_SIZE_DP);
        final float minX = -size * 0.25f, maxX = w - size * 0.75f;
        final float minY = -size * 0.20f, maxY = h - size * 0.80f;
        if (!placed) {
            placed = true;
            cat.setTranslationX((w - size) / 2f);
            cat.setTranslationY(h - size - dp(startBottomMarginDp));
        }
        final float fromX = cat.getTranslationX();
        final float fromY = cat.getTranslationY();
        final float toX = minX + random.nextFloat() * (maxX - minX);
        final float toY = minY + random.nextFloat() * (maxY - minY);
        double dist = Math.hypot(toX - fromX, toY - fromY);
        long duration = Math.max(800L, (long) (dist / dp((int) SPEED_DP_PER_SEC) * 1000.0));

        cat.setScaleX(toX >= fromX ? 1f : -1f);
        cat.getController().playAnimation(MascotAnimationType.WALKING);

        ValueAnimator anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(duration);
        anim.setInterpolator(new LinearInterpolator());
        anim.addUpdateListener(a -> {
            float f = (float) a.getAnimatedValue();
            cat.setTranslationX(fromX + (toX - fromX) * f);
            cat.setTranslationY(fromY + (toY - fromY) * f);
        });
        final boolean[] cancelled = {false};
        anim.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationCancel(Animator animation) { cancelled[0] = true; }
            @Override public void onAnimationEnd(Animator animation) {
                if (cancelled[0] || isSleeping) return;
                roamAnimator = null;
                if (cat.getController() != null) cat.getController().playAnimation(MascotAnimationType.IDLE);
                scheduleRoam(2000L);
            }
        });
        roamAnimator = anim;
        anim.start();
    }

    // ---------------------------------------------------------------- Cảm ứng: chạm & kéo thả

    private boolean onCatTouch(View v, MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                if (introRunning) return false;
                float size = v.getWidth();
                boolean onCat = e.getX() > size * 0.22f && e.getX() < size * 0.78f
                        && e.getY() > size * 0.20f && e.getY() < size * 0.85f;
                if (!onCat) return false;

                scheduleSleepAfter(IDLE_SLEEP_MS);
                if (isSleeping) {
                    justWokeUp = true;
                    wakeUpIfSleeping(true);
                } else {
                    justWokeUp = false;
                }

                downRawX = e.getRawX();
                downRawY = e.getRawY();
                startTx = cat.getTranslationX();
                startTy = cat.getTranslationY();
                dragging = false;
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                float dx = e.getRawX() - downRawX;
                float dy = e.getRawY() - downRawY;
                if (!dragging && Math.hypot(dx, dy) > touchSlop) {
                    dragging = true;
                    justWokeUp = false;
                    stopRoaming();
                    if (cat.getController() != null) cat.getController().playAnimation(MascotAnimationType.DRAG);
                    sayLocal("Ui, Méo bay nè!");
                }
                if (dragging) {
                    float size = dp(CAT_SIZE_DP);
                    float x = Math.max(-size * 0.25f, Math.min(content.getWidth() - size * 0.75f, startTx + dx));
                    float y = Math.max(-size * 0.20f, Math.min(content.getHeight() - size * 0.80f, startTy + dy));
                    cat.setTranslationX(x);
                    cat.setTranslationY(y);
                }
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                scheduleSleepAfter(IDLE_SLEEP_MS);
                if (dragging) {
                    dragging = false;
                    justWokeUp = false;
                    if (cat.getController() != null) cat.getController().playAnimation(MascotAnimationType.RELEASE);
                    sayLocal("Ở đây cũng được nghen!");
                    scheduleRoam(2500L);
                } else if (e.getActionMasked() == MotionEvent.ACTION_UP) {
                    if (justWokeUp) {
                        justWokeUp = false;
                        return true;
                    }
                    int roll = random.nextInt(3);
                    if (roll == 0) {
                        show("wave", "Meo meo! Méo chào bạn nè, mình đi khám phá Sài Gòn ha!");
                    } else if (roll == 1) {
                        show("talk", "Bạn muốn Méo dẫn đi ăn món ngon hay tìm điểm check-in nào?");
                    } else {
                        show("hello", "Méo đang đi dạo cùng bạn đây, cần gì cứ gọi Méo nha!");
                    }
                }
                return true;
            }
            default:
                return true;
        }
    }

    private void sayLocal(String text) {
        if (hideBubbleTask != null) handler.removeCallbacks(hideBubbleTask);
        if (ownBubble) {
            floatingBubble.setVisibility(View.VISIBLE);
            startFollowBubble();
        }
        cat.sayText(text, 0L, () -> {
            if (ownBubble) {
                hideBubbleTask = () -> floatingBubble.setVisibility(View.GONE);
                handler.postDelayed(hideBubbleTask, 900L);
            }
        });
    }

    // ---------------------------------------------------------------- Bong bóng thoại & z Z z

    private void startFollowBubble() {
        if (followTask != null) handler.removeCallbacks(followTask);
        followTask = new Runnable() {
            @Override public void run() {
                if (floatingBubble.getVisibility() != View.VISIBLE) return;
                positionBubble();
                handler.postDelayed(this, 33L);
            }
        };
        handler.post(followTask);
    }

    private void positionBubble() {
        float size = dp(CAT_SIZE_DP);
        float bw = floatingBubble.getWidth();
        float bh = floatingBubble.getHeight();
        float margin = dp(8);
        float x = cat.getTranslationX() + size / 2f - bw / 2f;
        x = Math.max(margin, Math.min(content.getWidth() - bw - margin, x));
        float y = cat.getTranslationY() + size * 0.22f - bh;
        if (y < margin) y = cat.getTranslationY() + size * 0.85f;
        floatingBubble.setTranslationX(x);
        floatingBubble.setTranslationY(y);
    }

    private TextView createBubble() {
        TextView tv = new TextView(activity);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        tv.setTextColor(Color.parseColor("#1B2B27"));
        tv.setMaxWidth(dp(240));
        tv.setPadding(dp(12), dp(8), dp(12), dp(8));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.WHITE);
        bg.setCornerRadius(dp(16));
        bg.setStroke(dp(1), Color.parseColor("#D9C9B8"));
        tv.setBackground(bg);
        tv.setElevation(dp(14));
        return tv;
    }

    private TextView createZzzView() {
        TextView tv = new TextView(activity);
        tv.setText("z Z z");
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(Color.parseColor("#7E6CE0"));
        tv.setElevation(dp(15));
        return tv;
    }

    private int dp(int value) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                activity.getResources().getDisplayMetrics()));
    }
}