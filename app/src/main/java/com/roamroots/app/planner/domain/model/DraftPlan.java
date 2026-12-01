package com.roamroots.app.planner.domain.model;

import com.roamroots.app.catalog.domain.Place;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Bản nháp: địa điểm của từng ngày, CHƯA có thứ tự đi. Cả Gemini lẫn thuật toán nội bộ đều
 * trả về dạng này; thứ tự và chặng do RouteOptimizer quyết định.
 */
// Bất biến: cả danh sách ngoài lẫn các danh sách ngày đều là bản không sửa được.
public final class DraftPlan {
    // Địa điểm của từng ngày (chỉ số 0 là ngày 1).
    private final List<List<Place>> days;
    // Cách tạo: AI hay thuật toán (RULE).
    private final PlanSource source;

    // Sao chép từng ngày để người gọi sửa danh sách gốc cũng không ảnh hưởng.
    public DraftPlan(List<List<Place>> days, PlanSource source) {
        List<List<Place>> copy = new ArrayList<>();
        for (List<Place> d : days) {
            copy.add(Collections.unmodifiableList(new ArrayList<>(d)));
        }
        this.days = Collections.unmodifiableList(copy);
        this.source = source;
    }

    public List<List<Place>> getDays() { return days; }
    public PlanSource getSource() { return source; }

    /** Tổng số địa điểm của mọi ngày. */
    public int getTotalPlaces() {
        int n = 0;
        for (List<Place> d : days) {
            n += d.size();
        }
        return n;
    }
}
