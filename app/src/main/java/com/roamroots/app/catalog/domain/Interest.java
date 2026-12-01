package com.roamroots.app.catalog.domain;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * Một sở thích để người dùng chọn trên form (Lịch sử, Ẩm thực, Sống ảo...).
 *
 * <p>Đây là DỮ LIỆU chứ không phải enum: thêm sở thích mới chỉ cần thêm một dòng vào danh mục
 * (bảng interests), không phải sửa code hay phát hành lại app. Màn hình dựng chip từ danh sách này.</p>
 *
 * <p>Một địa điểm "khớp" sở thích khi nhãn (tags) của nó chứa {@link #getId()} hoặc nhóm danh mục
 * (category) của nó nằm trong {@link #getCategoryIds()}.</p>
 */
public final class Interest {
    private final String id;
    private final String label;
    private final Set<String> categoryIds;

    public Interest(String id, String label, Set<String> categoryIds) {
        this.id = id;
        this.label = label;
        this.categoryIds = Collections.unmodifiableSet(new HashSet<>(categoryIds));
    }

    public String getId() { return id; }
    public String getLabel() { return label; }
    public Set<String> getCategoryIds() { return categoryIds; }

    /** Địa điểm này có khớp sở thích không. */
    public boolean matches(Place place) {
        return place.getTags().contains(id) || categoryIds.contains(place.getCategory());
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Interest && id.equals(((Interest) o).id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }
}
