package com.roamroots.app.mascot.presentation;

import com.roamroots.app.R;

/** Chọn lời chào phù hợp với màn hình mà người dùng đang xem. */
public final class MascotEntryEvent {
    private MascotEntryEvent() { }

    public static int spriteForDestination(int destinationId) {
        if (destinationId == R.id.plannerFragment) return R.drawable.meo_vay_tay_1;
        if (destinationId == R.id.resultFragment) return R.drawable.meo_vui_ve_3;
        if (destinationId == R.id.passportFragment) return R.drawable.meo_hop57;
        if (destinationId == R.id.badgeGalleryFragment) return R.drawable.meo_vui_ve_3;
        if (destinationId == R.id.settingsFragment) return R.drawable.meo_noi_chuyen_1;
        if (destinationId == R.id.historyFragment) return R.drawable.meo_mat_truoc_0;
        if (destinationId == R.id.profileFragment) return R.drawable.meo_vay_tay_1;
        return R.drawable.meo_mat_truoc_0;
    }

    public static String forDestination(int destinationId) {
        if (destinationId == R.id.homeFragment) return "map";
        if (destinationId == R.id.plannerFragment) return "planner";
        if (destinationId == R.id.historyFragment) return "history";
        if (destinationId == R.id.resultFragment) return "result";
        if (destinationId == R.id.passportFragment) return "box"; // kịch bản tab Hộ chiếu: mèo bắt đầu trong hộp
        if (destinationId == R.id.badgeGalleryFragment) return "badges";
        if (destinationId == R.id.profileFragment) return "profile";
        if (destinationId == R.id.settingsFragment) return "settings";
        if (destinationId == R.id.changePasswordFragment) return "account";
        return "hello";
    }
}
