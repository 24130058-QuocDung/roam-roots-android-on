package com.roamroots.app.planner.domain.model;

import com.roamroots.app.catalog.domain.Interest;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Giá trị thô của form, CHƯA kiểm tra. Ô bỏ trống được truyền là 0 (hoặc null với ngày).
 * Nằm ở Domain vì TripRequestValidator (Domain) cần nó.
 */
public final class FormInput {
    // Các khu đã chọn (rỗng nghĩa là toàn thành phố).
    public final List<String> zoneIds;
    // Ngày đi, mili giây UTC; null = chưa chọn.
    public final Long startMillisUtc;
    // Ngày về, mili giây UTC; null = chưa chọn.
    public final Long endMillisUtc;
    // Số người; 0 = chưa chọn.
    public final int travelers;
    // Ngân sách (VNĐ); 0 = chưa nhập.
    public final long budget;
    // Sở thích đã chọn.
    public final Set<Interest> interests;
    // Phong cách chuyến đi.
    public final TravelStyle style;
    // Có tính chi phí lưu trú không.
    public final boolean hasLodging;

    // Sao chép danh sách và tập vào bản không sửa được.
    public FormInput(List<String> zoneIds, Long startMillisUtc, Long endMillisUtc, int travelers,
                     long budget, Set<Interest> interests, TravelStyle style, boolean hasLodging) {
        this.zoneIds = Collections.unmodifiableList(new ArrayList<>(zoneIds));
        this.startMillisUtc = startMillisUtc;
        this.endMillisUtc = endMillisUtc;
        this.travelers = travelers;
        this.budget = budget;
        this.interests = Collections.unmodifiableSet(new HashSet<>(interests));
        this.style = style;
        this.hasLodging = hasLodging;
    }
}
