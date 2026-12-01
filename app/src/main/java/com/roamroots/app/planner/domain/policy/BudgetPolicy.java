package com.roamroots.app.planner.domain.policy;

import com.roamroots.app.planner.domain.model.TravelStyle;

import java.util.EnumMap;
import java.util.Map;

/**
 * Bảng tỷ lệ và ngưỡng ngân sách, dùng chung cho PredictBudgetUseCase, BudgetReconciler và
 * PlaceScorer. Thứ tự hạng mục trong mảng tỷ lệ: [di chuyển, lưu trú, ăn uống, tham quan+phát sinh].
 * Mọi giá trị là giá trị khởi đầu, cần hiệu chỉnh.
 */
public final class BudgetPolicy {
    public static final int TRANSPORT = 0;
    public static final int LODGING = 1;
    public static final int FOOD = 2;
    public static final int VISITS = 3;

    private final Map<TravelStyle, double[]> ratios;
    private final long minPerPersonPerDay;
    private final long roundingUnit;
    private final long level1Max;   // dưới ngưỡng này => mức giá 1
    private final long level2Max;   // dưới ngưỡng này => mức giá 2, còn lại mức 3

    public BudgetPolicy(Map<TravelStyle, double[]> ratios, long minPerPersonPerDay,
                        long roundingUnit, long level1Max, long level2Max) {
        this.ratios = new EnumMap<>(TravelStyle.class);
        for (Map.Entry<TravelStyle, double[]> e : ratios.entrySet()) {
            double sum = 0;
            for (double r : e.getValue()) {
                sum += r;
            }
            if (e.getValue().length != 4 || Math.abs(sum - 1.0) > 1e-6) {
                throw new IllegalArgumentException("Tỷ lệ của " + e.getKey() + " phải gồm 4 số, tổng 1");
            }
            this.ratios.put(e.getKey(), e.getValue().clone());
        }
        this.minPerPersonPerDay = minPerPersonPerDay;
        this.roundingUnit = roundingUnit;
        this.level1Max = level1Max;
        this.level2Max = level2Max;
    }

    public static BudgetPolicy defaults() {
        Map<TravelStyle, double[]> r = new EnumMap<>(TravelStyle.class);
        r.put(TravelStyle.CAN_BANG, new double[]{0.20, 0.30, 0.30, 0.20});
        r.put(TravelStyle.TIET_KIEM, new double[]{0.25, 0.20, 0.35, 0.20});
        r.put(TravelStyle.AM_THUC, new double[]{0.15, 0.25, 0.45, 0.15});
        r.put(TravelStyle.NGHI_DUONG, new double[]{0.15, 0.45, 0.25, 0.15});
        return new BudgetPolicy(r, 400_000L, 1_000L, 500_000L, 1_500_000L);
    }

    /** Bản sao với tỷ lệ của một phong cách được thay: cách thêm/chỉnh phong cách mà không sửa code cũ. */
    public BudgetPolicy withRatios(TravelStyle style, double[] newRatios) {
        Map<TravelStyle, double[]> copy = new EnumMap<>(TravelStyle.class);
        copy.putAll(ratios);
        copy.put(style, newRatios);
        return new BudgetPolicy(copy, minPerPersonPerDay, roundingUnit, level1Max, level2Max);
    }

    /** Bản sao mảng tỷ lệ của phong cách; phong cách chưa khai báo dùng CAN_BANG. */
    public double[] ratiosFor(TravelStyle style) {
        double[] r = ratios.get(style);
        if (r == null) {
            r = ratios.get(TravelStyle.CAN_BANG);
        }
        return r.clone();
    }

    /** Giả định khi đối soát: mỗi người ăn chừng này bữa chính mỗi ngày. */
    public static final int ASSUMED_MEALS_PER_DAY = 2;

    /** Chi phí ước tính một bữa chính cho một người theo mức giá 1 đến 3 (VNĐ). Giá trị khởi đầu, cần hiệu chỉnh. */
    public long mealCost(int priceLevel) {
        switch (priceLevel) {
            case 3: return 250_000L;
            case 2: return 120_000L;
            default: return 60_000L;
        }
    }

    public long getMinPerPersonPerDay() { return minPerPersonPerDay; }
    public long getRoundingUnit() { return roundingUnit; }

    /** Mức giá tối đa (1..3) phù hợp với ngân sách bình quân mỗi người mỗi ngày. */
    public int allowedPriceLevel(long perPersonPerDay) {
        if (perPersonPerDay < level1Max) {
            return 1;
        }
        if (perPersonPerDay < level2Max) {
            return 2;
        }
        return 3;
    }
}
