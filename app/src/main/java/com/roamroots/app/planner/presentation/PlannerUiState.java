package com.roamroots.app.planner.presentation;

import com.roamroots.app.planner.domain.model.PlanError;
import com.roamroots.app.planner.domain.validation.FormField;
import com.roamroots.app.planner.domain.validation.SoftWarning;
import com.roamroots.app.planner.domain.validation.ValidationCode;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Trạng thái duy nhất của màn hình nhập. Điều hướng KHÔNG nằm ở đây (nằm ở Event riêng) để bấm Back
 * không bị đẩy ngược sang màn kết quả.
 */
// Bất biến.
public final class PlannerUiState {
    // IDLE (nghỉ), INVALID (form sai), LOADING (đang tạo), ERROR (tạo thất bại).
    public enum Status { IDLE, INVALID, LOADING, ERROR }

    // Trạng thái hiện tại.
    public final Status status;
    // Lỗi theo từng ô (chỉ có khi INVALID).
    public final Map<FormField, ValidationCode> fieldErrors;
    // Cảnh báo mềm kèm theo.
    public final List<SoftWarning> softWarnings;
    // Mã lỗi khi tạo thất bại (chỉ có khi ERROR).
    public final PlanError planError;

    // Private: tạo qua bốn hàm static để mỗi trạng thái luôn đủ dữ liệu.
    private PlannerUiState(Status status, Map<FormField, ValidationCode> fieldErrors,
                           List<SoftWarning> softWarnings, PlanError planError) {
        this.status = status;
        this.fieldErrors = fieldErrors;
        this.softWarnings = softWarnings;
        this.planError = planError;
    }

    /** Trạng thái nghỉ, không lỗi, không cảnh báo. */
    public static PlannerUiState idle() {
        return new PlannerUiState(Status.IDLE, Collections.<FormField, ValidationCode>emptyMap(),
                Collections.<SoftWarning>emptyList(), null);
    }

    /** Form có lỗi theo ô. */
    public static PlannerUiState invalid(Map<FormField, ValidationCode> errors, List<SoftWarning> warnings) {
        return new PlannerUiState(Status.INVALID, errors, warnings, null);
    }

    /** Đang tạo lịch trình (kèm cảnh báo mềm để hiện song song). */
    public static PlannerUiState loading(List<SoftWarning> warnings) {
        return new PlannerUiState(Status.LOADING, Collections.<FormField, ValidationCode>emptyMap(),
                warnings, null);
    }

    /** Tạo thất bại với mã lỗi. */
    public static PlannerUiState error(PlanError error, List<SoftWarning> warnings) {
        return new PlannerUiState(Status.ERROR, Collections.<FormField, ValidationCode>emptyMap(),
                warnings, error);
    }
}
