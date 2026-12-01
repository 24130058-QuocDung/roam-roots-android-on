package com.roamroots.app.planner.domain.usecase;

import com.roamroots.app.planner.domain.model.BudgetBreakdown;
import com.roamroots.app.planner.domain.model.TravelStyle;
import com.roamroots.app.planner.domain.policy.BudgetPolicy;

/**
 * Chia ngân sách thành 4 hạng mục theo phong cách. Tính xác định (không dùng AI), chạy khi hiển thị.
 *
 * <ul>
 *   <li>Lưu trú co giãn theo số đêm (xem hằng số REFERENCE_NIGHT_RATIO); không có đêm thì bằng 0 và phần
 *       đó chia lại theo tỷ lệ cho ba hạng mục còn lại.</li>
 *   <li>Mỗi hạng mục làm tròn XUỐNG theo đơn vị (1.000 đ); phần dư cộng vào "tham quan và phát sinh"
 *       để tổng luôn khớp.</li>
 * </ul>
 */
public class PredictBudgetUseCase {
    /** Tỷ lệ đêm/ngày của chuyến chuẩn 3 ngày 2 đêm mà bảng tỷ lệ được hiệu chỉnh theo. */
    private static final double REFERENCE_NIGHT_RATIO = 2.0 / 3.0;

    private final BudgetPolicy policy;

    public PredictBudgetUseCase(BudgetPolicy policy) {
        this.policy = policy;
    }

    public BudgetBreakdown execute(long totalBudget, int days, int travelers,
                                   boolean hasLodging, TravelStyle style) {
        int safeDays = Math.max(1, days);
        int safeTravelers = Math.max(1, travelers);
        long nights = hasLodging ? safeDays - 1 : 0;

        // Tỷ lệ mặc định ứng với chuyến chuẩn 3 ngày 2 đêm. Phần lưu trú được co giãn theo tỷ lệ đêm/ngày
        // thực tế (chuyến dài thì tỷ lệ lưu trú lớn hơn, chuyến ngắn thì nhỏ hơn, không đêm thì bằng 0),
        // rồi cả bốn hạng mục được chuẩn hóa lại để tổng luôn bằng 1.
        double[] r = policy.ratiosFor(style);
        r[BudgetPolicy.LODGING] = r[BudgetPolicy.LODGING] * ((double) nights / safeDays) / REFERENCE_NIGHT_RATIO;
        double sum = 0;
        for (double v : r) {
            sum += v;
        }
        if (Math.abs(sum - 1.0) > 1e-9) { // chuyến chuẩn giữ nguyên tỷ lệ, tránh sai số làm tròn
            for (int i = 0; i < r.length; i++) {
                r[i] = r[i] / sum;
            }
        }

        long unit = policy.getRoundingUnit();
        long transport = floorTo(totalBudget * r[BudgetPolicy.TRANSPORT], unit);
        long lodging = floorTo(totalBudget * r[BudgetPolicy.LODGING], unit);
        long food = floorTo(totalBudget * r[BudgetPolicy.FOOD], unit);
        long visits = totalBudget - transport - lodging - food; // phần dư về tham quan

        long perPersonPerDay = totalBudget / ((long) safeTravelers * safeDays);
        boolean tooLow = perPersonPerDay < policy.getMinPerPersonPerDay();
        return new BudgetBreakdown(transport, lodging, food, visits, totalBudget,
                perPersonPerDay, tooLow);
    }

    private static long floorTo(double value, long unit) {
        return ((long) Math.floor(value / unit)) * unit;
    }
}
