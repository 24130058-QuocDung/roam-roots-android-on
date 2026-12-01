package com.roamroots.app.feature.passport.domain;

import com.roamroots.app.core.model.LocationSample;
import com.roamroots.app.core.model.PassportPlace;
import com.roamroots.app.feature.passport.domain.model.CheckArrivalResult;
import com.roamroots.app.feature.passport.domain.model.IgnoreReason;
import com.roamroots.app.feature.passport.domain.model.StampResult;
import com.roamroots.app.feature.passport.domain.model.StampStatus;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * Nghiệp vụ trung tâm của check-in. Nhận một mẫu vị trí và danh sách điểm chờ, trả kết quả cho từng điểm.
 *
 * Có trạng thái (bộ đếm xác nhận) nên là singleton. Chỉ nên gọi execute từ một executor đơn luồng
 * (TrackingService làm vậy): đó là lớp chống đóng dấu trùng thứ nhất; lớp thứ hai là UNIQUE(placeId) trong Room.
 * Hàm này CHẶN (gọi Room khi cần ghi dấu): không gọi ở luồng chính.
 */
@Singleton
public class CheckArrivalUseCase {
    private final CheckInPolicy policy;
    private final PassportRepository repository;
    /** placeId sang số mẫu liên tiếp trong bán kính. ConcurrentHashMap vì retainHits có thể gọi từ luồng khác. */
    private final Map<String, Integer> hits = new ConcurrentHashMap<>();
    /** placeId sang thời điểm (elapsedRealtime) của mẫu đã được đếm gần nhất, để loại mẫu trùng/quá sát. */
    private final Map<String, Long> lastHitAt = new ConcurrentHashMap<>();

    @Inject
    public CheckArrivalUseCase(CheckInPolicy policy, PassportRepository repository) {
        this.policy = policy;
        this.repository = repository;
    }

    /**
     * Mẫu không hợp lệ thì trả một kết quả IGNORED duy nhất (bộ đếm giữ nguyên).
     * Mẫu hợp lệ thì trả một kết quả cho mỗi điểm chờ, nhưng CHỈ điểm gần nhất trong bán kính được đếm xác nhận:
     * các điểm nằm sát nhau (ví dụ cách nhau 99 m) không bị đóng dấu cùng lúc khi đứng ở một chỗ.
     */
    public List<CheckArrivalResult> execute(LocationSample sample, List<PassportPlace> pendingPlaces) {
        List<CheckArrivalResult> results = new ArrayList<>();
        IgnoreReason reason = policy.ignoreReason(sample);
        if (reason != null) {
            results.add(CheckArrivalResult.ignored(reason));
            return results;
        }
        String nearestId = null;
        double nearestDistance = Double.MAX_VALUE;
        for (PassportPlace place : pendingPlaces) {
            double d = policy.distanceMeters(sample, place);
            if (policy.isWithinRadius(d) && d < nearestDistance) {
                nearestDistance = d;
                nearestId = place.getId();
            }
        }
        for (PassportPlace place : pendingPlaces) {
            if (place.getId().equals(nearestId)) {
                results.add(handleNearest(sample, place));
            } else {
                hits.remove(place.getId());
                lastHitAt.remove(place.getId());
                results.add(CheckArrivalResult.noMatch(place.getId()));
            }
        }
        return results;
    }

    private CheckArrivalResult handleNearest(LocationSample sample, PassportPlace place) {
        String placeId = place.getId();
        long now = sample.getElapsedRealtimeMillis();

        Integer previous = hits.get(placeId);
        if (previous != null) {
            Long last = lastHitAt.get(placeId);
            // Cùng một mẫu phát lại, hoặc mẫu đến quá sát nhau: không tính thêm một lần xác nhận.
            if (last != null && now - last < CheckInPolicy.MIN_CONFIRM_GAP_MS) {
                return CheckArrivalResult.pendingConfirm(placeId);
            }
        }
        int count = (previous == null ? 0 : previous) + 1;
        if (count < CheckInPolicy.CONFIRM_HITS) {
            hits.put(placeId, count);
            lastHitAt.put(placeId, now);
            return CheckArrivalResult.pendingConfirm(placeId);
        }

        // Đủ số lần xác nhận. Nếu saveStamp ném lỗi thì bộ đếm được giữ, mẫu kế tiếp sẽ thử lại.
        StampResult stampResult = repository.saveStamp(placeId, sample.getLatitude(),
                sample.getLongitude(), sample.getAccuracy());
        hits.remove(placeId);
        lastHitAt.remove(placeId);
        if (stampResult.getStatus() == StampStatus.STAMPED) {
            return CheckArrivalResult.stamped(placeId, stampResult);
        }
        return CheckArrivalResult.alreadyStamped(placeId);
    }

    /** Giữ lại bộ đếm của các điểm còn chờ, xóa phần còn lại. */
    public void retainHits(Set<String> pendingIds) {
        hits.keySet().retainAll(pendingIds);
        lastHitAt.keySet().retainAll(pendingIds);
    }

    /** Xóa toàn bộ bộ đếm (khi đăng xuất hoặc dừng theo dõi). */
    public void reset() {
        hits.clear();
        lastHitAt.clear();
    }
}
