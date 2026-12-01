package com.roamroots.app.planner.domain.usecase;

import com.roamroots.app.catalog.domain.Place;
import com.roamroots.app.planner.domain.model.BudgetBreakdown;
import com.roamroots.app.planner.domain.model.BudgetWarning;
import com.roamroots.app.planner.domain.model.DailySchedule;
import com.roamroots.app.planner.domain.model.Itinerary;
import com.roamroots.app.planner.domain.model.Leg;
import com.roamroots.app.planner.domain.model.ScheduleItem;
import com.roamroots.app.planner.domain.policy.BudgetPolicy;
import com.roamroots.app.planner.domain.policy.TravelPolicy;

/**
 * Đối soát ngân sách dự kiến với chi phí ước tính suy ra từ lịch trình.
 *
 * <ul>
 *   <li><b>Di chuyển:</b> chi phí các chặng (tính cho MỘT xe) nhân số xe cần thuê
 *       (mỗi xe chở {@code personsPerMotorbike} người), cộng chặng từ chỗ ở đầu và cuối mỗi ngày nếu có
 *       lưu trú (ước tính {@code lodgingTransferKm} mỗi chiều vì chưa biết vị trí chỗ ở).</li>
 *   <li><b>Ăn uống:</b> mỗi người {@code ASSUMED_MEALS_PER_DAY} bữa mỗi ngày; bữa nào có điểm ẩm thực trong lịch
 *       thì tính theo mức giá của điểm đó, bữa còn lại tính mức giá 1.</li>
 *   <li><b>Tham quan:</b> vé vào cửa nhân số người.</li>
 * </ul>
 * Thứ tự ưu tiên: TOO_LOW, TRANSPORT_OVER, FOOD_OVER, VISITS_OVER, NONE. Mọi con số đều là ước tính.
 */
public class BudgetReconciler {
    private final TravelPolicy travelPolicy;
    private final BudgetPolicy budgetPolicy;

    public BudgetReconciler() {
        this(TravelPolicy.defaults(), BudgetPolicy.defaults());
    }

    public BudgetReconciler(TravelPolicy travelPolicy, BudgetPolicy budgetPolicy) {
        this.travelPolicy = travelPolicy;
        this.budgetPolicy = budgetPolicy;
    }

    public BudgetWarning reconcile(BudgetBreakdown budget, Itinerary itinerary) {
        if (budget.isTooLow()) {
            return BudgetWarning.TOO_LOW;
        }
        if (estimateTransport(itinerary) > budget.getTransport()) {
            return BudgetWarning.TRANSPORT_OVER;
        }
        if (estimateFood(itinerary) > budget.getFood()) {
            return BudgetWarning.FOOD_OVER;
        }
        long ticketsReal = 0;
        for (Place p : itinerary.getAllPlaces()) {
            ticketsReal += p.getEntryFee() * itinerary.getTravelers();
        }
        if (ticketsReal > budget.getVisitsAndExtra()) {
            return BudgetWarning.VISITS_OVER;
        }
        return BudgetWarning.NONE;
    }

    /** Số xe máy cần thuê cho cả nhóm. */
    int vehicles(int travelers) {
        int per = Math.max(1, travelPolicy.personsPerMotorbike);
        return Math.max(1, (travelers + per - 1) / per);
    }

    double estimateTransport(Itinerary itinerary) {
        double perVehicle = 0;
        for (Leg leg : itinerary.getAllLegs()) {
            perVehicle += leg.getCost();
        }
        if (itinerary.hasLodging()) {
            // Từ chỗ ở ra điểm đầu và từ điểm cuối về chỗ ở, mỗi ngày.
            perVehicle += itinerary.getDays().size() * 2 * travelPolicy.lodgingTransferKm
                    * travelPolicy.costPerKmVnd;
        }
        return perVehicle * vehicles(itinerary.getTravelers());
    }

    long estimateFood(Itinerary itinerary) {
        long total = 0;
        int travelers = itinerary.getTravelers();
        for (DailySchedule day : itinerary.getDays()) {
            int covered = 0;
            for (ScheduleItem item : day.getItems()) {
                Place p = item.getPlace();
                if (p.isFood() && covered < BudgetPolicy.ASSUMED_MEALS_PER_DAY) {
                    total += budgetPolicy.mealCost(p.getPriceLevel()) * travelers;
                    covered++;
                }
            }
            total += (long) (BudgetPolicy.ASSUMED_MEALS_PER_DAY - covered)
                    * budgetPolicy.mealCost(1) * travelers;
        }
        return total;
    }
}
