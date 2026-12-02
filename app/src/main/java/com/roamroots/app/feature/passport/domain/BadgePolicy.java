package com.roamroots.app.feature.passport.domain;

import com.roamroots.app.feature.passport.domain.model.BadgeDef;
import com.roamroots.app.feature.passport.domain.model.StampStats;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.inject.Inject;

/** Luật mở khóa huy hiệu. Java thuần; DAO không được chứa luật này. */
// Nhận thống kê con dấu và danh sách huy hiệu đã mở, trả về các huy hiệu MỚI đủ điều kiện. Được gọi
// trong cùng transaction với việc đóng dấu.
public class BadgePolicy {
    // Danh mục huy hiệu để duyệt.
    private final BadgeCatalog catalog;

    // Hilt truyền danh mục.
    @Inject
    public BadgePolicy(BadgeCatalog catalog) {
        this.catalog = catalog;
    }

    /**
     * Trả khóa của các huy hiệu vừa đủ điều kiện và chưa mở. Một con dấu có thể mở nhiều huy hiệu.
     */
    // Duyệt từng huy hiệu: đã mở rồi thì bỏ qua, chưa mở mà đạt điều kiện thì thêm vào kết quả.
    public List<String> evaluate(StampStats stats, List<String> unlockedKeys) {
        // Đổi sang tập để kiểm tra "đã mở chưa" nhanh.
        Set<String> unlocked = new HashSet<>(unlockedKeys);
        // Kết quả: khóa các huy hiệu mới.
        List<String> newKeys = new ArrayList<>();
        for (BadgeDef def : catalog.all()) {
            if (unlocked.contains(def.getKey())) continue;
            if (isSatisfied(def, stats)) newKeys.add(def.getKey());
        }
        return newKeys;
    }

    /**
     * Kiểm tra điều kiện theo loại: TOTAL_COUNT (tổng dấu >= ngưỡng), ZONE_COUNT (dấu trong khu >=
     * ngưỡng), CATEGORY_COUNT (dấu trong nhóm >= ngưỡng), ALL_STAMPS (có điểm để đóng và đã đóng đủ).
     * Loại lạ trả false.
     */
    boolean isSatisfied(BadgeDef def, StampStats stats) {
        switch (def.getConditionType()) {
            case TOTAL_COUNT:
                return stats.getTotal() >= def.getThreshold();
            case ZONE_COUNT:
                return stats.countInZone(def.getFilterValue()) >= def.getThreshold();
            case CATEGORY_COUNT:
                return stats.countInCategory(def.getFilterValue()) >= def.getThreshold();
            case PLACE_STAMPED:
                return stats.hasStampedPlace(def.getFilterValue());
            case ALL_STAMPS:
                return stats.getTotalStampable() > 0 && stats.getTotal() >= stats.getTotalStampable();
            default:
                return false;
        }
    }
}
