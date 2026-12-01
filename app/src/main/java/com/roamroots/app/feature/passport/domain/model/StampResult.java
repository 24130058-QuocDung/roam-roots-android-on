package com.roamroots.app.feature.passport.domain.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Kết quả ghi một con dấu từ repository. */
// Kết quả của một lần ghi con dấu: đóng mới (kèm các huy hiệu mới mở) hoặc đã có từ trước.
public final class StampResult {
    // STAMPED hoặc ALREADY_STAMPED.
    private final StampStatus status;
    // Mã dấu vừa tạo; null nếu đã có sẵn.
    private final String stampId;
    // Khóa các huy hiệu vừa mở nhờ dấu này.
    private final List<String> newBadgeKeys;

    // Private: tạo qua hai hàm static. Danh sách được sao chép vào bản không sửa được.
    private StampResult(StampStatus status, String stampId, List<String> newBadgeKeys) {
        this.status = status;
        this.stampId = stampId;
        this.newBadgeKeys = Collections.unmodifiableList(new ArrayList<>(newBadgeKeys));
    }

    /** Đóng dấu mới thành công. */
    public static StampResult stamped(String stampId, List<String> newBadgeKeys) {
        return new StampResult(StampStatus.STAMPED, stampId, newBadgeKeys);
    }

    /**
     * Đã có dấu (bị chặn bởi ràng buộc UNIQUE): không có dấu mới, không có huy hiệu mới.
     */
    public static StampResult alreadyStamped() {
        return new StampResult(StampStatus.ALREADY_STAMPED, null, Collections.<String>emptyList());
    }

    public StampStatus getStatus() { return status; }
    /** Null khi ALREADY_STAMPED. */
    public String getStampId() { return stampId; }
    public List<String> getNewBadgeKeys() { return newBadgeKeys; }
}
