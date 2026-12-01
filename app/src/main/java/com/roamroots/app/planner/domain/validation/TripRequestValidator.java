package com.roamroots.app.planner.domain.validation;

import com.roamroots.app.planner.domain.model.FormInput;
import com.roamroots.app.planner.domain.model.TripRequest;
import com.roamroots.app.planner.domain.policy.BudgetPolicy;
import com.roamroots.app.planner.domain.policy.TravelPolicy;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Luật kiểm tra form và đổi {@link FormInput} thành {@link TripRequest}.
 *
 * <p>Quan trọng: MaterialDatePicker trả mili giây theo UTC (nửa đêm UTC của ngày được chọn).
 * Phải đổi bằng {@code Instant.atZone(UTC).toLocalDate()}; nếu đổi theo múi giờ máy thì ở múi giờ
 * âm (Mỹ) ngày sẽ lệch một ngày.</p>
 */
public class TripRequestValidator {
    // Giới hạn số ngày, số người.
    private final TravelPolicy policy;
    // Ngưỡng ngân sách tối thiểu mỗi người mỗi ngày.
    private final BudgetPolicy budgetPolicy;
    // Để biết "hôm nay" khi kiểm tra ngày trong quá khứ.
    private final Clock clock;

    /** @param clock đồng hồ có múi giờ của người dùng (Asia/Ho_Chi_Minh); test truyền đồng hồ cố định */
    public TripRequestValidator(TravelPolicy policy, BudgetPolicy budgetPolicy, Clock clock) {
        this.policy = policy;
        this.budgetPolicy = budgetPolicy;
        this.clock = clock;
    }

    // Kiểm tra từng ô; ô nào sai thì ghi mã lỗi theo ô (không dừng ở lỗi đầu tiên để hiển thị hết một
    // lượt). Hợp lệ thì dựng TripRequest và có thể kèm cảnh báo mềm.
    public ValidationResult validate(FormInput form) {
        // Lỗi theo từng ô.
        Map<FormField, ValidationCode> errors = new EnumMap<>(FormField.class);
        // Cảnh báo mềm (không chặn).
        List<SoftWarning> warnings = new ArrayList<>();

        // Khu vực rỗng nghĩa là "Toàn thành phố" nên luôn hợp lệ.

        // Ngày đi sau khi đổi sang LocalDate (null nếu chưa hợp lệ).
        LocalDate start = null;
        // Ngày về.
        LocalDate end = null;
        // Thiếu ngày đi hoặc ngày về: lỗi REQUIRED.
        if (form.startMillisUtc == null || form.endMillisUtc == null) {
            errors.put(FormField.DATES, ValidationCode.REQUIRED);
        } else {
            // Đổi mili giây UTC sang ngày theo UTC (không theo múi giờ máy).
            start = toLocalDateUtc(form.startMillisUtc);
            end = toLocalDateUtc(form.endMillisUtc);
            // Hôm nay theo múi giờ của đồng hồ (Việt Nam).
            LocalDate today = LocalDate.now(clock);
            // Ngày đi trong quá khứ.
            if (start.isBefore(today)) {
                errors.put(FormField.DATES, ValidationCode.DATE_IN_PAST);
            // Ngày về trước ngày đi.
            } else if (end.isBefore(start)) {
                errors.put(FormField.DATES, ValidationCode.DATE_ORDER);
            // Số ngày vượt giới hạn cho phép.
            } else if (ChronoUnit.DAYS.between(start, end) + 1 > policy.maxDays) {
                errors.put(FormField.DATES, ValidationCode.TOO_MANY_DAYS);
            }
        }

        // Số người ngoài khoảng cho phép: bằng 0 là chưa chọn (REQUIRED), còn lại là OUT_OF_RANGE.
        if (form.travelers < policy.minTravelers || form.travelers > policy.maxTravelers) {
            errors.put(FormField.TRAVELERS,
                    form.travelers == 0 ? ValidationCode.REQUIRED : ValidationCode.OUT_OF_RANGE);
        }

        // Chưa nhập ngân sách.
        if (form.budget <= 0) {
            errors.put(FormField.BUDGET, ValidationCode.REQUIRED);
        }

        // Có lỗi: trả kết quả không hợp lệ, không dựng TripRequest.
        if (!errors.isEmpty()) {
            return new ValidationResult(errors, warnings, null);
        }

        // Mọi ô hợp lệ: dựng yêu cầu chuẩn hóa.
        TripRequest request = new TripRequest(form.zoneIds, start, end, form.travelers,
                form.budget, form.interests, form.style, form.hasLodging);

        // Cảnh báo mềm: ngân sách thấp nhưng vẫn cho tạo.
        // Ngân sách bình quân quá thấp: chỉ cảnh báo mềm, vẫn cho tạo.
        if (request.getBudgetPerPersonPerDay() < budgetPolicy.getMinPerPersonPerDay()) {
            warnings.add(SoftWarning.BUDGET_LOW);
        }
        return new ValidationResult(errors, warnings, request);
    }

    /**
     * Mili giây UTC -> ngày theo UTC. Tuyệt đối không đổi theo múi giờ máy vì sẽ lệch một ngày ở múi
     * giờ âm.
     */
    static LocalDate toLocalDateUtc(long millis) {
        return Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate();
    }
}
