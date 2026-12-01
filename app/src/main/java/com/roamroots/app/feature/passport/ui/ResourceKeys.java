package com.roamroots.app.feature.passport.ui;

import android.content.Context;

/** Đổi khóa chuỗi (iconKey) thành id drawable; không có thì dùng ảnh thay thế. */
final class ResourceKeys {
    private ResourceKeys() {}

    static int drawable(Context context, String key, int fallbackRes) {
        if (key == null || key.isEmpty()) return fallbackRes;
        int id = context.getResources().getIdentifier(key, "drawable", context.getPackageName());
        return id != 0 ? id : fallbackRes;
    }
}
