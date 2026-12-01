package com.roamroots.app.feature.passport.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.view.View;
import android.view.animation.OvershootInterpolator;

/** Hoạt ảnh đóng mực và ánh kim huy hiệu. */
// Lớp tiện ích tạo Animator (không giữ trạng thái).
final class StampAnimator {
    /** Góc nghiêng khi con dấu đã nằm yên (cùng giá trị với hoạt ảnh kết thúc). */
    // Góc nghiêng -5 độ khi dấu đã nằm yên, cho giống con dấu đóng tay; hiệu ứng kết thúc ở đúng góc
    // này nên không bị giật khi đổi từ animation sang trạng thái tĩnh.
    static final float RESTING_ROTATION = -5f;
    // Thời lượng hiệu ứng đóng mực: 450 ms.
    private static final long STAMP_DURATION_MS = 450L;
    // Thời lượng dải sáng: 700 ms.
    private static final long SHINE_DURATION_MS = 700L;

    private StampAnimator() {}

    /** Con dấu thu nhỏ từ 1,6 lần về 1, rõ dần, xoay nhẹ, nảy một chút như động tác đóng mực. */
    // Bốn hiệu ứng chạy đồng thời: thu từ 1,6 lần về 1 (theo trục X và Y), mờ -> rõ, xoay từ -15 độ về
    // góc nằm yên. Nội suy Overshoot làm dấu "nảy" quá một chút rồi về chỗ.
    static Animator stampIn(View stamp) {
        // Đặt trạng thái bắt đầu: trong suốt, phóng to 1,6 lần, xoay -15 độ.
        stamp.setAlpha(0f);
        stamp.setScaleX(1.6f);
        stamp.setScaleY(1.6f);
        stamp.setRotation(-15f);

        // Gom các hiệu ứng lại chạy cùng lúc.
        AnimatorSet set = new AnimatorSet();
        set.playTogether(
                ObjectAnimator.ofFloat(stamp, View.SCALE_X, 1.6f, 1f),
                ObjectAnimator.ofFloat(stamp, View.SCALE_Y, 1.6f, 1f),
                ObjectAnimator.ofFloat(stamp, View.ALPHA, 0f, 1f),
                ObjectAnimator.ofFloat(stamp, View.ROTATION, -15f, RESTING_ROTATION));
        // Mọi hiệu ứng cùng thời lượng.
        set.setDuration(STAMP_DURATION_MS);
        // Hệ số 2: độ nảy vừa phải.
        set.setInterpolator(new OvershootInterpolator(2f));
        return set;
    }

    /** Một dải sáng chạy ngang ô con dấu khi mở khóa huy hiệu. */
    // Dải sáng trượt ngang qua ô từ trái sang phải, xong thì ẩn đi. @param shine View dải sáng @param
    // container ô chứa, lấy chiều rộng để biết trượt bao xa
    static Animator shine(final View shine, View container) {
        // Chiều rộng ô, tối thiểu 1 để tránh phép tính với 0.
        float width = Math.max(container.getWidth(), 1);
        // Hiện dải sáng với độ sáng 0,85, bắt đầu ở bên trái ngoài ô một chút (-40% chiều rộng).
        shine.setVisibility(View.VISIBLE);
        shine.setAlpha(0.85f);
        shine.setTranslationX(-width * 0.4f);

        // Trượt từ -40% chiều rộng tới hết bề rộng ô.
        ObjectAnimator move = ObjectAnimator.ofFloat(shine, View.TRANSLATION_X, -width * 0.4f, width);
        move.setDuration(SHINE_DURATION_MS);
        move.addListener(new AnimatorListenerAdapter() {
            // Xong thì ẩn dải sáng (INVISIBLE giữ chỗ, không làm thay đổi bố cục).
            @Override
            public void onAnimationEnd(Animator animation) {
                shine.setVisibility(View.INVISIBLE);
            }
        });
        return move;
    }
}
