package com.roamroots.app.catalog.domain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Luật chọn ứng viên từ danh sách địa điểm đã lọc theo khu vực. Là Java thuần nên unit test được.
 *
 * <p>Tách riêng khỏi Room để đổi luật (ví dụ thêm nhóm bị loại, hay đổi cách coi ẩm thực) mà không
 * đụng tới truy vấn.</p>
 */
public final class CandidatePolicy {
    private final Set<String> excludedCategories;

    /** Mặc định loại nhóm "lưu trú": khách sạn không được xếp vào lịch tham quan. */
    public CandidatePolicy() {
        this(Collections.singleton(Categories.STAY));
    }

    public CandidatePolicy(Set<String> excludedCategories) {
        this.excludedCategories = new HashSet<>(excludedCategories);
    }

    /**
     * @param inZone địa điểm đang hoạt động thuộc khu đã chọn
     * @param interests sở thích đã chọn (rỗng = mọi loại)
     * @return ứng viên đã loại trùng, giữ thứ tự gặp đầu tiên
     */
    public List<Place> select(List<Place> inZone, Set<Interest> interests) {
        Map<String, Place> unique = new LinkedHashMap<>();
        for (Place p : inZone) {
            if (!p.isActive() || excludedCategories.contains(p.getCategory())) {
                continue;
            }
            // Ẩm thực luôn được thêm để lịch trình có chỗ cho bữa Trưa và Tối.
            if (p.isFood() || interests.isEmpty() || matchesAny(p, interests)) {
                unique.putIfAbsent(p.getId(), p);
            }
        }
        return new ArrayList<>(unique.values());
    }

    private static boolean matchesAny(Place p, Set<Interest> interests) {
        for (Interest i : interests) {
            if (i.matches(p)) {
                return true;
            }
        }
        return false;
    }
}
