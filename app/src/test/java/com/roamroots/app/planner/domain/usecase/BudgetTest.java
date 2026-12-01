package com.roamroots.app.planner.domain.usecase;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.roamroots.app.catalog.domain.Categories;
import com.roamroots.app.catalog.domain.Place;
import com.roamroots.app.planner.domain.model.BudgetBreakdown;
import com.roamroots.app.planner.domain.model.BudgetWarning;
import com.roamroots.app.planner.domain.model.DailySchedule;
import com.roamroots.app.planner.domain.model.Itinerary;
import com.roamroots.app.planner.domain.model.Leg;
import com.roamroots.app.planner.domain.model.PlanSource;
import com.roamroots.app.planner.domain.model.ScheduleItem;
import com.roamroots.app.planner.domain.model.TimeSlot;
import com.roamroots.app.planner.domain.model.TransportMode;
import com.roamroots.app.planner.domain.model.TravelStyle;
import com.roamroots.app.planner.domain.policy.BudgetPolicy;

import org.junit.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class BudgetTest {
    private final PredictBudgetUseCase predict = new PredictBudgetUseCase(BudgetPolicy.defaults());
    private final BudgetReconciler reconciler = new BudgetReconciler();

    private static long sum(BudgetBreakdown b) {
        return b.getTransport() + b.getLodging() + b.getFood() + b.getVisitsAndExtra();
    }

    @Test
    public void partsAlwaysSumToTotal() {
        long[] totals = {1_234_567L, 5_000_000L, 9_999_999L, 100_001L};
        for (TravelStyle style : TravelStyle.values()) {
            for (long total : totals) {
                for (boolean lodging : new boolean[]{true, false}) {
                    BudgetBreakdown b = predict.execute(total, 3, 2, lodging, style);
                    assertEquals(total, sum(b));
                }
            }
        }
    }

    @Test
    public void balancedStyleFollowsTheDefaultRatios() {
        BudgetBreakdown b = predict.execute(10_000_000L, 3, 2, true, TravelStyle.CAN_BANG);
        assertEquals(2_000_000L, b.getTransport());
        assertEquals(3_000_000L, b.getLodging());
        assertEquals(3_000_000L, b.getFood());
        assertEquals(2_000_000L, b.getVisitsAndExtra());
    }

    @Test
    public void noNightsMeansNoLodgingAndOthersAreScaledUp() {
        BudgetBreakdown oneDay = predict.execute(10_000_000L, 1, 2, true, TravelStyle.CAN_BANG);
        BudgetBreakdown noLodging = predict.execute(10_000_000L, 3, 2, false, TravelStyle.CAN_BANG);
        assertEquals(0, oneDay.getLodging());
        assertEquals(0, noLodging.getLodging());
        // phần lưu trú chia lại: 20/30/20 trên 70% => tỷ lệ mới
        assertTrue(oneDay.getFood() > 3_000_000L);
        assertEquals(10_000_000L, sum(oneDay));
    }

    @Test
    public void styleChangesTheSplit() {
        BudgetBreakdown food = predict.execute(10_000_000L, 3, 2, true, TravelStyle.AM_THUC);
        BudgetBreakdown resort = predict.execute(10_000_000L, 3, 2, true, TravelStyle.NGHI_DUONG);
        assertTrue(food.getFood() > resort.getFood());
        assertTrue(resort.getLodging() > food.getLodging());
    }

    @Test
    public void tooLowFlagUsesPerPersonPerDay() {
        assertTrue(predict.execute(1_000_000L, 3, 2, true, TravelStyle.CAN_BANG).isTooLow());
        assertFalse(predict.execute(6_000_000L, 3, 2, true, TravelStyle.CAN_BANG).isTooLow());
        assertEquals(1_000_000L, predict.execute(6_000_000L, 3, 2, true, TravelStyle.CAN_BANG)
                .getPerPersonPerDay());
    }

    @Test
    public void policyRejectsRatiosThatDoNotSumToOne() {
        try {
            BudgetPolicy.defaults().withRatios(TravelStyle.CAN_BANG, new double[]{0.5, 0.5, 0.5, 0.5});
            org.junit.Assert.fail("phải ném IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            // đúng
        }
    }

    @Test
    public void allowedPriceLevelFollowsThresholds() {
        BudgetPolicy p = BudgetPolicy.defaults();
        assertEquals(1, p.allowedPriceLevel(499_999));
        assertEquals(2, p.allowedPriceLevel(500_000));
        assertEquals(2, p.allowedPriceLevel(1_499_999));
        assertEquals(3, p.allowedPriceLevel(1_500_000));
    }

    // ---- đối soát

    private static Itinerary itinerary(double legCost, long entryFee, int travelers) {
        Place a = Place.builder("a").category(Categories.HERITAGE).entryFee(entryFee).build();
        Place b = Place.builder("b").category(Categories.HERITAGE).entryFee(entryFee).build();
        Leg leg = new Leg("a", "b", 5000, 20, TransportMode.MOTORBIKE, legCost);
        List<ScheduleItem> items = new ArrayList<>();
        items.add(new ScheduleItem(a, 1, TimeSlot.MORNING, 480, null));
        items.add(new ScheduleItem(b, 2, TimeSlot.MORNING, 600, leg));
        return new Itinerary("id", "t", Collections.<String>emptyList(), LocalDate.of(2026, 11, 10),
                LocalDate.of(2026, 11, 10), travelers, 6_000_000L, true, TravelStyle.CAN_BANG,
                PlanSource.RULE, 0L, Collections.singletonList(new DailySchedule(1, items)));
    }

    /** Ngân sách mẫu: di chuyển 100.000, ăn 1.000.000, tham quan 1.000.000. */
    private static BudgetBreakdown okBudget() {
        return new BudgetBreakdown(100_000, 0, 1_000_000, 1_000_000, 2_100_000, 99, false);
    }

    @Test
    public void reconcile_priorityOrder() {
        BudgetBreakdown low = new BudgetBreakdown(100, 0, 0, 100, 200, 1, true);
        // tooLow thắng mọi cảnh báo khác
        assertEquals(BudgetWarning.TOO_LOW, reconciler.reconcile(low, itinerary(9999, 9999, 2)));

        // Chuyến 1 ngày có lưu trú: thêm 2 chặng chỗ ở x 4 km x 5.000 = 40.000 cho mỗi xe.
        assertEquals(BudgetWarning.NONE, reconciler.reconcile(okBudget(), itinerary(500, 0, 2)));
        assertEquals(BudgetWarning.TRANSPORT_OVER, reconciler.reconcile(okBudget(), itinerary(70_000, 0, 2)));
        // vé: 2 địa điểm x 600.000 x 2 người = 2.400.000 > 1.000.000
        assertEquals(BudgetWarning.VISITS_OVER, reconciler.reconcile(okBudget(), itinerary(500, 600_000, 2)));
        // cả hai vượt: ưu tiên di chuyển
        assertEquals(BudgetWarning.TRANSPORT_OVER, reconciler.reconcile(okBudget(), itinerary(70_000, 600_000, 2)));
    }

    @Test
    public void transportCostScalesWithNumberOfVehicles() {
        // Cùng lịch trình: 2 người đi 1 xe thì vừa ngân sách, 10 người cần 5 xe thì vượt.
        assertEquals(BudgetWarning.NONE, reconciler.reconcile(okBudget(), itinerary(15_000, 0, 2)));
        assertEquals(BudgetWarning.TRANSPORT_OVER, reconciler.reconcile(okBudget(), itinerary(15_000, 0, 10)));
    }

    @Test
    public void foodOverIsReportedBeforeVisitsOver() {
        // Ăn ước tính 2 bữa x 60.000 x 2 người = 240.000 mỗi ngày, lớn hơn phần ăn 100.000.
        BudgetBreakdown smallFood = new BudgetBreakdown(100_000, 0, 100_000, 1_000_000, 1_200_000, 99, false);
        assertEquals(BudgetWarning.FOOD_OVER, reconciler.reconcile(smallFood, itinerary(500, 0, 2)));
        assertEquals(BudgetWarning.FOOD_OVER, reconciler.reconcile(smallFood, itinerary(500, 600_000, 2)));
    }

    @Test
    public void lodgingShareGrowsWithNumberOfNights() {
        BudgetBreakdown oneDay = predict.execute(10_000_000L, 1, 2, true, TravelStyle.CAN_BANG);
        BudgetBreakdown threeDays = predict.execute(10_000_000L, 3, 2, true, TravelStyle.CAN_BANG);
        BudgetBreakdown sevenDays = predict.execute(10_000_000L, 7, 2, true, TravelStyle.CAN_BANG);
        assertEquals(0, oneDay.getLodging());
        assertTrue(sevenDays.getLodging() > threeDays.getLodging());
        assertEquals(10_000_000L, sum(sevenDays));
    }
}
