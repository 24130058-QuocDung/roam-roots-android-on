package com.roamroots.app.feature.passport.domain.model;

/** Định nghĩa một huy hiệu và điều kiện mở khóa. */
// Định nghĩa tĩnh của huy hiệu (xem BadgeCatalog). BadgePolicy đọc loại điều kiện + ngưỡng + giá trị
// lọc để quyết định mở khóa.
public final class BadgeDef {
    // Loại điều kiện: TOTAL_COUNT (tổng số dấu), ZONE_COUNT (số dấu trong một khu), CATEGORY_COUNT (số
    // dấu một nhóm), ALL_STAMPS (đóng đủ mọi dấu).
    public enum ConditionType { TOTAL_COUNT, ZONE_COUNT, CATEGORY_COUNT, PLACE_STAMPED, ALL_STAMPS }

    // Khóa duy nhất, lưu vào bảng badges.
    private final String key;
    // Tên hiển thị.
    private final String name;
    // Mô tả điều kiện.
    private final String description;
    // Khóa ảnh.
    private final String iconKey;
    // Loại điều kiện.
    private final ConditionType conditionType;
    // Ngưỡng cần đạt (ví dụ 5 dấu).
    private final int threshold;
    // Khu hoặc nhóm cần đếm (dùng với ZONE_COUNT/CATEGORY_COUNT).
    private final String filterValue;

    public BadgeDef(String key, String name, String description, String iconKey,
                    ConditionType conditionType, int threshold, String filterValue) {
        this.key = key;
        this.name = name;
        this.description = description;
        this.iconKey = iconKey;
        this.conditionType = conditionType;
        this.threshold = threshold;
        this.filterValue = filterValue;
    }

    public String getKey() { return key; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public String getIconKey() { return iconKey; }
    public ConditionType getConditionType() { return conditionType; }
    public int getThreshold() { return threshold; }
    /** zoneId (ZONE_COUNT) hoặc category (CATEGORY_COUNT); null với các loại khác. */
    /** zoneId (ZONE_COUNT), category (CATEGORY_COUNT) hoặc placeId (PLACE_STAMPED); null với các loại khác. */
    public String getFilterValue() { return filterValue; }
}
