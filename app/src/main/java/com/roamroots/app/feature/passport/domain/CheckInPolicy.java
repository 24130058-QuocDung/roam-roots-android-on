package com.roamroots.app.feature.passport.domain;

import com.roamroots.app.core.model.LocationSample;
import com.roamroots.app.core.model.PassportPlace;
import com.roamroots.app.core.time.TimeSource;
import com.roamroots.app.core.geo.Haversine;
import com.roamroots.app.feature.passport.domain.model.IgnoreReason;

import javax.inject.Inject;

/**
 * Luật check-in: nơi duy nhất chứa hằng số và quy tắc kiểm tra mẫu vị trí. Java thuần.
 * Các hằng số là giá trị khởi đầu, cần hiệu chỉnh khi thử ngoài đường.
 */
public class CheckInPolicy {
    public static final int ARRIVAL_RADIUS_METERS = 200;
    /** Sai số tối đa của mẫu. 50 m + bán kính 200 m thì khoảng cách thật không vượt quá khoảng 250 m. */
    public static final int MAX_ACCURACY_METERS = 50;
    public static final long MAX_SAMPLE_AGE_MS = 30_000L;
    public static final int CONFIRM_HITS = 2;
    /** Hai lần xác nhận phải cách nhau ít nhất chừng này (khớp khoảng cập nhật tối thiểu của LocationLiveData). */
    public static final long MIN_CONFIRM_GAP_MS = 10_000L;

    private final TimeSource timeSource;

    @Inject
    public CheckInPolicy(TimeSource timeSource) {
        this.timeSource = timeSource;
    }

    public boolean isSampleValid(LocationSample sample) {
        return ignoreReason(sample) == null;
    }

    /**
     * Lý do bỏ mẫu, null nếu hợp lệ. Kiểm tra theo thứ tự rẻ nhất trước:
     * giả lập, độ chính xác, độ cũ.
     */
    public IgnoreReason ignoreReason(LocationSample sample) {
        if (sample.isMock()) return IgnoreReason.MOCK_LOCATION;
        float accuracy = sample.getAccuracy();
        if (accuracy <= 0f || accuracy > MAX_ACCURACY_METERS) return IgnoreReason.LOW_ACCURACY;
        long age = timeSource.elapsedRealtimeMillis() - sample.getElapsedRealtimeMillis();
        if (age > MAX_SAMPLE_AGE_MS) return IgnoreReason.STALE;
        return null;
    }

    public double distanceMeters(LocationSample sample, PassportPlace place) {
        return Haversine.distanceMeters(sample.getLatitude(), sample.getLongitude(),
                place.getLatitude(), place.getLongitude());
    }

    public boolean isWithinRadius(double distanceMeters) {
        return distanceMeters <= ARRIVAL_RADIUS_METERS;
    }
}
