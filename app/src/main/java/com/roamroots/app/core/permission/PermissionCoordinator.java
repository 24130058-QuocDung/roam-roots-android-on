package com.roamroots.app.core.permission;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.IntentSenderRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.google.android.gms.common.api.ResolvableApiException;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.LocationSettingsRequest;
import com.google.android.gms.location.Priority;

/**
 * Kiểm tra và xin các điều kiện để theo dõi vị trí: quyền vị trí chính xác, GPS bật (bắt buộc);
 * quyền thông báo (mềm). Không xin quyền vị trí nền.
 *
 * PHẢI tạo trong onCreate của Fragment (trước khi Fragment STARTED) vì đăng ký ActivityResultLauncher.
 * Kết quả trả bất đồng bộ qua PermissionCallback.
 */
public class PermissionCoordinator {
    // Fragment chủ, dùng để đăng ký launcher và lấy Context.
    private final Fragment fragment;
    // Nơi nhận kết quả cuối cùng.
    private final PermissionCallback callback;
    // Hộp thoại xin quyền (nhiều quyền một lần).
    private final ActivityResultLauncher<String[]> permissionLauncher;
    // Hộp thoại hệ thống đề nghị bật GPS ngay trong app.
    private final ActivityResultLauncher<IntentSenderRequest> gpsResolutionLauncher;
    // Quyền thông báo (Android 13 trở lên) chưa được cấp; đây là điều kiện "mềm", không chặn theo dõi.
    private boolean notificationPermissionMissing;

    // Đăng ký hai launcher. Sau khi xin quyền xong thì xét tiếp; sau khi người dùng xử lý hộp thoại GPS
    // thì kiểm tra lại GPS (không cho hiện hộp thoại lần nữa để khỏi lặp vô hạn).
    public PermissionCoordinator(Fragment fragment, PermissionCallback callback) {
        this.fragment = fragment;
        this.callback = callback;
        this.permissionLauncher = fragment.registerForActivityResult(
                new ActivityResultContracts.RequestMultiplePermissions(),
                result -> onPermissionsAnswered());
        this.gpsResolutionLauncher = fragment.registerForActivityResult(
                new ActivityResultContracts.StartIntentSenderForResult(),
                result -> checkGps(false));
    }

    /** Bắt đầu kiểm tra. Kết quả đến qua callback.onPermissionResult. */
    // Quy trình: thiếu quyền vị trí chính xác -> xin quyền; đủ -> kiểm tra quyền thông báo và GPS.
    public void ensurePermissions() {
        // Chưa có quyền: hiện hộp thoại xin rồi chờ kết quả ở onPermissionsAnswered.
        if (!hasFineLocation()) {
            permissionLauncher.launch(requestedPermissions());
            return;
        }
        // Đã đủ quyền vị trí: chuyển sang bước kế.
        afterLocationGranted();
    }

    /** True nếu quyền thông báo (Android 13 trở lên) chưa được cấp; Service vẫn chạy nhưng không hiện thông báo. */
    // Cho giao diện biết có nên nhắc người dùng bật quyền thông báo.
    public boolean isNotificationPermissionMissing() {
        return notificationPermissionMissing;
    }

    /**
     * Danh sách quyền xin: vị trí chính xác, vị trí xấp xỉ, và từ Android 13 thêm POST_NOTIFICATIONS.
     */
    private String[] requestedPermissions() {
        if (Build.VERSION.SDK_INT >= 33) {
            return new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.POST_NOTIFICATIONS};
        }
        return new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION};
    }

    /**
     * Người dùng đã trả lời hộp thoại: không có quyền vị trí chính xác thì báo DENIED_LOCATION, có thì
     * xét tiếp.
     */
    private void onPermissionsAnswered() {
        if (!hasFineLocation()) {
            deliver(PermissionResult.DENIED_LOCATION);
            return;
        }
        afterLocationGranted();
    }

    /**
     * Ghi nhận quyền thông báo còn thiếu (không chặn), rồi kiểm tra GPS (cho phép hộp thoại bật GPS).
     */
    private void afterLocationGranted() {
        notificationPermissionMissing = Build.VERSION.SDK_INT >= 33
                && !isGranted(Manifest.permission.POST_NOTIFICATIONS);
        checkGps(true);
    }

    // Kiểm tra GPS bằng cách hỏi Google Play services xem cài đặt hiện tại có đáp ứng một yêu cầu vị
    // trí thử hay không. @param allowResolution true: nếu GPS tắt thì cho phép hiện hộp thoại đề nghị
    // bật.
    private void checkGps(boolean allowResolution) {
        // Fragment đã bị gỡ: bỏ qua để không crash.
        if (!fragment.isAdded()) return;
        // Yêu cầu vị trí thử (cân bằng pin/chính xác, 15 giây) chỉ để kiểm tra cài đặt.
        LocationRequest probe = new LocationRequest.Builder(Priority.PRIORITY_BALANCED_POWER_ACCURACY, 15_000L).build();
        // Gói yêu cầu thử để gửi kiểm tra.
        LocationSettingsRequest request = new LocationSettingsRequest.Builder().addLocationRequest(probe).build();
        LocationServices.getSettingsClient(fragment.requireContext())
                .checkLocationSettings(request)
                // Cài đặt đáp ứng: mọi điều kiện đã đủ.
                .addOnSuccessListener(response -> deliver(PermissionResult.GRANTED))
                // Cài đặt không đáp ứng (thường là GPS tắt).
                .addOnFailureListener(e -> {
                    // Lỗi này có thể giải quyết bằng hộp thoại bật GPS và được phép hiện: thử mở hộp
                    // thoại.
                    if (allowResolution && e instanceof ResolvableApiException) {
                        try {
                            // Mở hộp thoại hệ thống; kết quả sẽ gọi lại checkGps(false).
                            gpsResolutionLauncher.launch(new IntentSenderRequest.Builder(
                                    ((ResolvableApiException) e).getResolution()).build());
                            return;
                        // Không mở được hộp thoại: coi như GPS bị tắt.
                        } catch (RuntimeException ignored) {
                            // rơi xuống GPS_DISABLED
                        }
                    }
                    // Không thể bật GPS: báo cho giao diện hướng dẫn.
                    deliver(PermissionResult.GPS_DISABLED);
                });
    }

    /** Có quyền vị trí chính xác không. */
    private boolean hasFineLocation() {
        return isGranted(Manifest.permission.ACCESS_FINE_LOCATION);
    }

    /** Quyền đã được cấp chưa; Fragment không còn gắn (context null) thì coi như chưa. */
    private boolean isGranted(String permission) {
        Context context = fragment.getContext();
        return context != null
                && ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED;
    }

    /** Gửi kết quả cho callback, chỉ khi Fragment còn gắn. */
    private void deliver(PermissionResult result) {
        if (fragment.isAdded()) callback.onPermissionResult(result);
    }
}
