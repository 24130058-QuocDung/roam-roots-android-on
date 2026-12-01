package com.roamroots.app.planner.domain.validation;

/** Mã lỗi của một ô form (domain không chứa chữ hiển thị). */
public enum ValidationCode {
    REQUIRED, DATE_IN_PAST, DATE_ORDER, TOO_MANY_DAYS, OUT_OF_RANGE
}
