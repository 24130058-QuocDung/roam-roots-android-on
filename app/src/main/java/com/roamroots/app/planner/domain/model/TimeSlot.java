package com.roamroots.app.planner.domain.model;

import com.roamroots.app.planner.domain.policy.TravelPolicy;

/**
 * Buổi trong ngày. {@link #getCode()} lưu vào DB dạng số 0..3 để sắp xếp đúng thứ tự thời gian
 * (sắp theo chữ cái sẽ sai: AFTERNOON < EVENING < MORNING).
 */
public enum TimeSlot {
    MORNING(0), NOON(1), AFTERNOON(2), EVENING(3);

    private final int code;

    TimeSlot(int code) { this.code = code; }

    public int getCode() { return code; }

    public static TimeSlot fromCode(int code) {
        for (TimeSlot s : values()) {
            if (s.code == code) {
                return s;
            }
        }
        return MORNING;
    }

    /** Buổi của một thời điểm (phút kể từ 00:00) theo mốc trong chính sách. */
    public static TimeSlot fromMinuteOfDay(int minute, TravelPolicy policy) {
        if (minute < policy.noonStartMinute) {
            return MORNING;
        }
        if (minute < policy.afternoonStartMinute) {
            return NOON;
        }
        if (minute < policy.eveningStartMinute) {
            return AFTERNOON;
        }
        return EVENING;
    }
}
