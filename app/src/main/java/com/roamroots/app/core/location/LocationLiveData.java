package com.roamroots.app.core.location;

import android.annotation.SuppressLint;
import android.location.Location;
import android.os.Build;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.Priority;
import com.roamroots.app.core.model.LocationSample;

/**
 * Bọc FusedLocationProviderClient thành LiveData có vòng đời:
 * Không đặt ngưỡng khoảng cách tối thiểu: người đứng yên vẫn phải có mẫu thứ hai để đủ số lần xác nhận.
 * onActive (observer đầu tiên) bật cập nhật vị trí, onInactive (observer cuối bị gỡ) tắt, nên không rò rỉ GPS.
 */
// Cách hoạt động: LiveData gọi onActive khi có observer đầu tiên và onInactive khi observer cuối bị gỡ.
// Ta đăng ký/hủy cập nhật vị trí ở hai thời điểm đó nên GPS không bao giờ chạy mà không ai cần.
public class LocationLiveData extends LiveData<LocationSample> {
    // Chu kỳ cập nhật mong muốn: 15 giây.
    static final long INTERVAL_MS = 15_000L;
    // Chu kỳ nhanh nhất chấp nhận: 10 giây (nếu app khác đã xin vị trí thường xuyên hơn).
    static final long MIN_INTERVAL_MS = 10_000L;

    // Client lấy vị trí của Google Play services.
    private final FusedLocationProviderClient fusedClient;
    // Cấu hình yêu cầu vị trí.
    private final LocationRequest request;

    // Nhận kết quả vị trí từ hệ thống.
    private final LocationCallback callback = new LocationCallback() {
        // Lấy mẫu mới nhất, đổi sang LocationSample và phát (postValue vì có thể không ở luồng chính).
        @Override
        public void onLocationResult(@NonNull LocationResult result) {
            Location location = result.getLastLocation();
            if (location != null) {
                postValue(toSample(location));
            }
        }
    };

    // Dựng yêu cầu: ưu tiên cân bằng pin và độ chính xác, 15 giây một lần, tối thiểu 10 giây.
    public LocationLiveData(FusedLocationProviderClient fusedClient) {
        this.fusedClient = fusedClient;
        this.request = new LocationRequest.Builder(Priority.PRIORITY_BALANCED_POWER_ACCURACY, INTERVAL_MS)
                .setMinUpdateIntervalMillis(MIN_INTERVAL_MS)
                .build();
    }

    // Có người quan sát: bắt đầu nhận vị trí trên luồng chính.
    @SuppressLint("MissingPermission")
    @Override
    protected void onActive() {
        try {
            fusedClient.requestLocationUpdates(request, callback, Looper.getMainLooper());
        // Mất quyền vị trí giữa chừng: không phát mẫu nào nên Service sẽ không đóng dấu.
        } catch (SecurityException e) {
            // Mất quyền vị trí giữa chừng: không có mẫu nào được phát, Service sẽ không đóng dấu.
        }
    }

    // Hết người quan sát: dừng nhận vị trí để tiết kiệm pin.
    @Override
    protected void onInactive() {
        fusedClient.removeLocationUpdates(callback);
    }

    /** Đổi Location của Android thành LocationSample (model của app). */
    @SuppressWarnings("deprecation")
    static LocationSample toSample(Location location) {
        // Đánh dấu vị trí giả lập (ứng dụng giả GPS): từ Android 12 dùng isMock(), bản cũ dùng
        // isFromMockProvider(). Dùng để chống gian lận đóng dấu.
        boolean mock = Build.VERSION.SDK_INT >= 31 ? location.isMock() : location.isFromMockProvider();
        // Sai số (mét); không có thông tin thì đặt giá trị cực lớn để mẫu bị coi là không đáng tin.
        float accuracy = location.hasAccuracy() ? location.getAccuracy() : Float.MAX_VALUE;
        // Thời điểm tính bằng mili giây kể từ lúc máy khởi động (elapsedRealtime), không phụ thuộc đồng
        // hồ người dùng chỉnh.
        return new LocationSample(location.getLatitude(), location.getLongitude(), accuracy, mock,
                location.getElapsedRealtimeNanos() / 1_000_000L);
    }
}
