package com.roamroots.app.planner.domain.model;

/**
 * Mã lỗi của lượt tạo lịch trình, để Fragment chọn chuỗi hiển thị (domain không chứa chữ hiển thị).
 * Năm mã đầu của AI chỉ dùng để ghi log lý do dự phòng; NOT_ENOUGH_PLACES, STORAGE và UNKNOWN
 * mới dừng luồng và báo lỗi cho người dùng.
 */
public enum PlanError {
    NO_NETWORK, TIMEOUT, RATE_LIMITED, INVALID_RESPONSE,
    NOT_ENOUGH_PLACES, STORAGE,
    /** Lỗi ngoài dự kiến (bug); thêm để ViewModel không bao giờ bị crash im lặng. */
    UNKNOWN
}
