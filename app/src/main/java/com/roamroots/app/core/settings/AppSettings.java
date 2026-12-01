package com.roamroots.app.core.settings;

import android.content.Context;
import android.content.SharedPreferences;

/** Cài đặt người dùng lưu bằng SharedPreferences, dùng chung giữa màn Cài đặt và các chức năng đọc nó. */
public final class AppSettings {
    private static final String PREFS_NAME = "app_settings";
    private static final String KEY_STAMP_ALERTS = "stamp_alerts";

    private AppSettings() { }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    /** Có hiện thông báo khi vừa đóng dấu hộ chiếu không (mặc định: có). */
    public static boolean isStampAlertsEnabled(Context context) {
        return prefs(context).getBoolean(KEY_STAMP_ALERTS, true);
    }

    public static void setStampAlertsEnabled(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(KEY_STAMP_ALERTS, enabled).apply();
    }
}
