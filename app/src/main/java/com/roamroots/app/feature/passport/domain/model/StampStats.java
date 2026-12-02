package com.roamroots.app.feature.passport.domain.model;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Thống kê con dấu do tầng Data tính để BadgePolicy xét huy hiệu. */
// Số liệu tổng hợp để BadgePolicy so với điều kiện từng huy hiệu.
public final class StampStats {
    // Danh sách ID địa điểm đã đóng dấu.
    private final Set<String> stampedPlaceIds;
    // Tổng số con dấu của tài khoản.
    private final int total;
    // Số dấu theo khu.
    private final Map<String, Integer> byZone;
    // Số dấu theo nhóm địa điểm.
    private final Map<String, Integer> byCategory;
    // Tổng số điểm đóng dấu được trong hệ thống.
    private final int totalStampable;

    // 1. BỔ SUNG LẠI HÀM DỰNG 4 THAM SỐ (để không lỗi các test cũ)
    public StampStats(int total, Map<String, Integer> byZone, Map<String, Integer> byCategory, int totalStampable) {
        this(total, byZone, byCategory, totalStampable, Collections.<String>emptySet());
    }

    // Sao chép các bảng đếm vào bản không sửa được để object thực sự bất biến.
    public StampStats(int total, Map<String, Integer> byZone, Map<String, Integer> byCategory,
                      int totalStampable, Set<String> stampedPlaceIds) {
        this.stampedPlaceIds = Collections.unmodifiableSet(new HashSet<>(stampedPlaceIds));
        this.total = total;
        this.byZone = Collections.unmodifiableMap(new HashMap<>(byZone));
        this.byCategory = Collections.unmodifiableMap(new HashMap<>(byCategory));
        this.totalStampable = totalStampable;
    }

    public int getTotal() { return total; }
    public int getTotalStampable() { return totalStampable; }

    /** Số dấu trong một khu; khu chưa có dấu trả 0 (thay vì null). */
    public int countInZone(String zoneId) {
        Integer n = byZone.get(zoneId);
        return n == null ? 0 : n;
    }

    // 2. BỔ SUNG HÀM KIỂM TRA ĐỊA ĐIỂM ĐÃ ĐÓNG DẤU CHƯA
    /** Đã đóng dấu địa điểm có mã này chưa. */
    public boolean hasStampedPlace(String placeId) {
        return stampedPlaceIds.contains(placeId);
    }

    /** Số dấu của một nhóm; chưa có trả 0. */
    public int countInCategory(String category) {
        Integer n = byCategory.get(category);
        return n == null ? 0 : n;
    }
}