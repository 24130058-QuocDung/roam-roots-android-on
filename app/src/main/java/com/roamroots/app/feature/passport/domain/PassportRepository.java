package com.roamroots.app.feature.passport.domain;

import androidx.lifecycle.LiveData;

import com.roamroots.app.core.model.PassportPlace;
import com.roamroots.app.feature.passport.domain.model.Badge;
import com.roamroots.app.feature.passport.domain.model.PassportEntry;
import com.roamroots.app.feature.passport.domain.model.StampResult;

import java.util.List;
import java.util.Map;

/** Hợp đồng dữ liệu của Hộ chiếu. Domain định nghĩa, tầng Data hiện thực bằng Room. */
public interface PassportRepository {
    /** Điểm đóng dấu được, đang hoạt động, chưa có dấu. Phát lại khi có dấu mới. */
    LiveData<List<PassportPlace>> observePendingPlaces();

    /** Mỗi địa điểm đóng dấu được một ô, kể cả khi chưa đến. */
    LiveData<List<PassportEntry>> observePassportEntries();

    /** Số con dấu chưa xem (chấm than ở Home). */
    LiveData<Integer> observeUnrevealedCount();

    LiveData<List<Badge>> observeUnlockedBadges();

    /** zoneId sang tên khu vực, để hiển thị tiêu đề trang sổ. */
    LiveData<Map<String, String>> observeZoneNames();

    /**
     * Ghi con dấu và huy hiệu trong một transaction. Chặn: chỉ gọi ở luồng nền.
     * Trả ALREADY_STAMPED nếu địa điểm đã có con dấu.
     */
    StampResult saveStamp(String placeId, double latitude, double longitude, float accuracy);

    /** Đặt isRevealed bằng true cho các con dấu đã xem. Chặn: chỉ gọi ở luồng nền. */
    void markRevealed(List<String> stampIds);
}
