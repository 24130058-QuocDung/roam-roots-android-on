package com.roamroots.app.feature.passport.service;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.navigation.NavDeepLinkBuilder;

import com.roamroots.app.R;
import com.roamroots.app.core.settings.AppSettings;

import javax.inject.Inject;
import javax.inject.Singleton;

import dagger.hilt.android.qualifiers.ApplicationContext;

/** Dựng thông báo cho Hộ chiếu: thông báo thường trực của Service và thông báo đóng dấu. */
// @Singleton, dùng Application Context nên không giữ Activity.
@Singleton
public class NotificationHelper {
    // Mã thông báo thường trực của Service.
    public static final int FOREGROUND_ID = 1001;
    // Mã chung của thông báo đóng dấu; kết hợp với tag là placeId để mỗi điểm một thông báo riêng.
    static final int STAMP_NOTIFICATION_ID = 2001;
    // Mã kênh thông báo thường trực.
    static final String CHANNEL_TRACKING = "passport_tracking";
    // Mã kênh thông báo đóng dấu.
    static final String CHANNEL_STAMP = "passport_stamp";

    // Context của ứng dụng.
    private final Context context;

    // Hilt truyền Application Context.
    @Inject
    public NotificationHelper(@ApplicationContext Context context) {
        this.context = context;
    }

    // Từ Android 8 (API 26) mọi thông báo phải thuộc một kênh; tạo hai kênh: thường trực
    // (IMPORTANCE_LOW, im lặng) và đóng dấu (IMPORTANCE_DEFAULT, có âm thanh). Tạo nhiều lần không sao.
    public void createChannels() {
        // Bản Android cũ không có kênh.
        if (Build.VERSION.SDK_INT < 26) return;
        // Dịch vụ quản lý thông báo của hệ thống; có thể null.
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null) return;
        NotificationChannel tracking = new NotificationChannel(CHANNEL_TRACKING,
                context.getString(R.string.passport_channel_tracking), NotificationManager.IMPORTANCE_LOW);
        NotificationChannel stamp = new NotificationChannel(CHANNEL_STAMP,
                context.getString(R.string.passport_channel_stamp), NotificationManager.IMPORTANCE_DEFAULT);
        manager.createNotificationChannel(tracking);
        manager.createNotificationChannel(stamp);
    }

    /** Thông báo thường trực của foreground service, có nút “Dừng theo dõi”. */
    // Các thành phần: nút "Dừng" gửi lại ACTION_STOP cho TrackingService; bấm thân thông báo thì mở
    // app; ongoing (không vuốt xóa được); onlyAlertOnce (cập nhật không kêu lại).
    public Notification foregroundNotification() {
        // Intent gửi lệnh dừng tới Service.
        Intent stopIntent = new Intent(context, TrackingService.class).setAction(TrackingService.ACTION_STOP);
        // Bọc Intent để hệ thống thực thi thay mặt app khi người dùng bấm. FLAG_IMMUTABLE bắt buộc từ
        // Android 12.
        PendingIntent stopPending = PendingIntent.getService(context, 0, stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        // Dựng nội dung thông báo.
        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_TRACKING)
                .setSmallIcon(R.drawable.ic_stat_passport)
                .setContentTitle(context.getString(R.string.passport_tracking_title))
                .setContentText(context.getString(R.string.passport_tracking_text))
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setCategory(NotificationCompat.CATEGORY_SERVICE)
                .addAction(0, context.getString(R.string.passport_action_stop), stopPending);

        // Intent mở màn khởi động của app khi bấm thân thông báo.
        Intent launch = context.getPackageManager().getLaunchIntentForPackage(context.getPackageName());
        // Có thể null nếu app không có màn khởi động (hiếm).
        if (launch != null) {
            builder.setContentIntent(PendingIntent.getActivity(context, 0, launch,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        }
        return builder.build();
    }

    /**
     * Thông báo “Bạn đã đến …”. Bấm vào mở thẳng màn Hộ chiếu (deep link).
     * Dùng placeId làm tag để một địa điểm không bao giờ có hai thông báo.
     */
    // Các bước: kiểm tra người dùng có bật thông báo đóng dấu không và hệ thống có cho phép không ->
    // dựng liên kết sâu tới màn Hộ chiếu -> hiện thông báo với tag = placeId.
    public void showStampNotification(String placeId, String placeName) {
        // Người dùng đã tắt thông báo đóng dấu trong Cài đặt.
        if (!AppSettings.isStampAlertsEnabled(context)) return; // người dùng đã tắt trong Cài đặt
        // Bản tương thích của trình quản lý thông báo.
        NotificationManagerCompat manager = NotificationManagerCompat.from(context);
        // Quyền thông báo bị tắt: không hiện (con dấu vẫn được ghi).
        if (!manager.areNotificationsEnabled()) return;

        // Liên kết sâu: bấm thông báo thì mở thẳng tab Hộ chiếu trong nav_graph (MainActivity chứa nav
        // host).
        PendingIntent open = new NavDeepLinkBuilder(context)
                .setComponentName(com.roamroots.app.MainActivity.class) // LoginActivity là màn mở app, không chứa nav host
                .setGraph(R.navigation.nav_graph)
                .setDestination(R.id.passportFragment)
                .createPendingIntent();

        // Nội dung thông báo: tiêu đề có tên địa điểm, bấm thì mở Hộ chiếu, bấm xong tự biến mất.
        Notification notification = new NotificationCompat.Builder(context, CHANNEL_STAMP)
                .setSmallIcon(R.drawable.ic_stat_passport)
                .setContentTitle(context.getString(R.string.passport_stamp_notification_title, placeName))
                .setContentText(context.getString(R.string.passport_stamp_notification_text))
                .setContentIntent(open)
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .build();
        try {
            // Tag = placeId nên cùng một điểm không bao giờ có hai thông báo.
            manager.notify(placeId, STAMP_NOTIFICATION_ID, notification);
        // Quyền thông báo bị thu hồi giữa chừng.
        } catch (SecurityException ignored) {
            // Quyền thông báo bị thu hồi giữa chừng.
        }
    }
}
