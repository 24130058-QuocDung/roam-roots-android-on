package com.roamroots.app.feature.passport.service;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;

import androidx.core.content.ContextCompat;

import javax.inject.Inject;
import javax.inject.Singleton;

import dagger.hilt.android.qualifiers.ApplicationContext;

/**
 * Bật tắt theo dõi vị trí: ghi cờ trackingEnabled (SharedPreferences) và dựng Intent cho TrackingService.
 * Dùng cho Fragment, MainActivity và luồng đăng xuất.
 */
@Singleton
public class TrackingController {
    private static final String PREFS = "tracking_prefs";
    private static final String KEY_ENABLED = "trackingEnabled";

    private final SharedPreferences prefs;

    @Inject
    public TrackingController(@ApplicationContext Context context) {
        this.prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public boolean isEnabled() {
        return prefs.getBoolean(KEY_ENABLED, false);
    }

    void setEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply();
    }

    /** Ghi trackingEnabled bằng true và khởi động Service. Chỉ gọi khi app đang hiển thị. */
    public void start(Context context) {
        setEnabled(true);
        launch(context);
    }

    /** Ghi trackingEnabled bằng false và dừng Service. Gọi cả khi đăng xuất. */
    public void stop(Context context) {
        setEnabled(false);
        context.stopService(new Intent(context, TrackingService.class));
    }

    /**
     * Gọi ở MainActivity.onStart: nếu người dùng đã bật mà Service chưa chạy (bị hệ thống tắt) thì khởi động lại.
     * Không làm gì nếu thiếu quyền vị trí chính xác.
     */
    public void ensureRunning(Context context) {
        if (!isEnabled() || TrackingService.isRunning()) return;
        boolean hasLocation = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
        if (!hasLocation) return;
        launch(context);
    }

    private void launch(Context context) {
        try {
            ContextCompat.startForegroundService(context, new Intent(context, TrackingService.class));
        } catch (IllegalStateException e) {
            // App đang ở nền nên hệ thống không cho khởi động foreground service; sẽ thử lại khi mở app.
        }
    }
}
