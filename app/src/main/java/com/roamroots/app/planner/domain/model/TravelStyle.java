package com.roamroots.app.planner.domain.model;

/**
 * Phong cách chuyến đi. Quyết định bảng tỷ lệ ngân sách trong BudgetPolicy.
 * Thêm phong cách mới: thêm hằng số ở đây và một dòng tỷ lệ trong BudgetPolicy.
 */
public enum TravelStyle {
    TIET_KIEM, CAN_BANG, AM_THUC, NGHI_DUONG;

    /** Đọc từ chuỗi lưu trong DB; giá trị lạ (bản app cũ/mới) rơi về CAN_BANG thay vì crash. */
    public static TravelStyle fromName(String name) {
        for (TravelStyle s : values()) {
            if (s.name().equals(name)) {
                return s;
            }
        }
        return CAN_BANG;
    }
}
