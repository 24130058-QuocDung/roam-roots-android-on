package com.roamroots.app.planner.domain.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Kết quả một lượt tạo lịch trình: thành công kèm danh sách phương án NHÁP (chưa lưu vào DB),
 * hoặc lỗi kèm mã. Lịch trình chỉ được lưu khi người dùng chọn một phương án.
 */
public final class PlanOutcome {
    private final List<Itinerary> options;
    private final PlanError error;

    private PlanOutcome(List<Itinerary> options, PlanError error) {
        this.options = options;
        this.error = error;
    }

    /** Thành công với ít nhất một phương án nháp. */
    public static PlanOutcome success(List<Itinerary> options) {
        return new PlanOutcome(Collections.unmodifiableList(new ArrayList<>(options)), null);
    }

    public static PlanOutcome error(PlanError error) {
        return new PlanOutcome(Collections.<Itinerary>emptyList(), error);
    }

    public boolean isSuccess() { return error == null; }
    /** Các phương án nháp, rỗng nếu lỗi. */
    public List<Itinerary> getOptions() { return options; }
    public PlanError getError() { return error; }
}
