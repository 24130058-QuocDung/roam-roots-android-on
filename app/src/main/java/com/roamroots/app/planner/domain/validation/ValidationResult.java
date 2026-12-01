package com.roamroots.app.planner.domain.validation;

import com.roamroots.app.planner.domain.model.TripRequest;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Kết quả kiểm tra form: lỗi theo từng ô, cảnh báo mềm, và TripRequest nếu hợp lệ. */
// Hai loại vấn đề: lỗi theo từng ô (chặn không cho tạo) và cảnh báo mềm (vẫn cho tạo nhưng nhắc người
// dùng). Chỉ hợp lệ khi không có lỗi và đã dựng được TripRequest.
public final class ValidationResult {
    // Lỗi theo từng ô nhập (ô nào -> mã lỗi gì).
    private final Map<FormField, ValidationCode> fieldErrors;
    // Các cảnh báo không chặn.
    private final List<SoftWarning> softWarnings;
    // Yêu cầu đã chuẩn hóa; null nếu form không hợp lệ.
    private final TripRequest request;

    // Sao chép vào bản không sửa được (EnumMap giữ thứ tự ô ổn định). Nếu không có lỗi thì dùng EnumMap
    // rỗng, vì EnumMap không nhận bản sao của Map thường rỗng.
    public ValidationResult(Map<FormField, ValidationCode> fieldErrors,
                            List<SoftWarning> softWarnings, TripRequest request) {
        this.fieldErrors = Collections.unmodifiableMap(new EnumMap<>(
                fieldErrors.isEmpty() ? new EnumMap<FormField, ValidationCode>(FormField.class) : fieldErrors));
        this.softWarnings = Collections.unmodifiableList(new ArrayList<>(softWarnings));
        this.request = request;
    }

    // Hợp lệ khi không có lỗi nào VÀ đã có yêu cầu.
    public boolean isValid() { return fieldErrors.isEmpty() && request != null; }
    public Map<FormField, ValidationCode> getFieldErrors() { return fieldErrors; }
    public List<SoftWarning> getSoftWarnings() { return softWarnings; }
    /** null nếu form không hợp lệ. */
    public TripRequest getRequest() { return request; }
}
