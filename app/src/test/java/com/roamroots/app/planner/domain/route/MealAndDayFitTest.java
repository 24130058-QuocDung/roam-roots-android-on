package com.roamroots.app.planner.domain.route;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.roamroots.app.catalog.domain.Categories;
import com.roamroots.app.catalog.domain.Place;
import com.roamroots.app.planner.data.route.HaversineDistanceCalculator;
import com.roamroots.app.planner.domain.model.DailySchedule;
import com.roamroots.app.planner.domain.model.DraftPlan;
import com.roamroots.app.planner.domain.model.PlanSource;
import com.roamroots.app.planner.domain.model.ScheduleItem;
import com.roamroots.app.planner.domain.policy.TravelPolicy;
import com.roamroots.app.testutil.TestData;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Xếp bữa ăn theo giờ và xử lý ngày quá dài (cắt điểm tham quan, giữ bữa ăn, chuyển sang ngày khác). */
public class MealAndDayFitTest {
    private final TravelPolicy policy = TravelPolicy.defaults();
    private final RouteOptimizer optimizer = new RouteOptimizer(new HaversineDistanceCalculator(policy), policy);

    private static Place sight(String id, double lat, double lng) {
        return TestData.place(id, Categories.HERITAGE, "z", lat, lng);
    }

    private static Place food(String id, double lat, double lng) {
        return TestData.place(id, Categories.FOOD, "z", lat, lng);
    }

    @Test
    public void lunchIsPlacedNearNoonAndNeverFirstWhenSightsExist() {
        List<Place> day = Arrays.asList(
                sight("s1", 10.7700, 106.6950), sight("s2", 10.7720, 106.6960),
                sight("s3", 10.7740, 106.6970), food("f1", 10.7730, 106.6965));
        List<ScheduleItem> items = optimizer.optimize(new DraftPlan(Collections.singletonList(day),
                PlanSource.RULE)).get(0).getItems();
        for (ScheduleItem it : items) {
            if (it.getPlace().isFood()) {
                assertTrue("bữa ăn không xếp lúc sáng sớm", it.getArrivalMinutes() >= 11 * 60);
            }
        }
    }

    @Test
    public void severalFoodPlacesAreNotAllScheduledInTheMorning() {
        List<Place> day = Arrays.asList(
                sight("s1", 10.7700, 106.6950), sight("s2", 10.7720, 106.6960),
                food("f1", 10.7701, 106.6951), food("f2", 10.7702, 106.6952), food("f3", 10.7703, 106.6953));
        List<ScheduleItem> items = optimizer.optimize(new DraftPlan(Collections.singletonList(day),
                PlanSource.RULE)).get(0).getItems();
        int morningFood = 0;
        for (ScheduleItem it : items) {
            if (it.getPlace().isFood() && it.getArrivalMinutes() < 10 * 60) {
                morningFood++;
            }
        }
        assertTrue("không quá một điểm ăn trước 10:00", morningFood <= 1);
    }

    @Test
    public void overlongDayKeepsTheMealAndDropsSights() {
        List<Place> day = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            day.add(Place.builder("s" + i).category(Categories.HERITAGE)
                    .location(10.70 + i * 0.05, 106.60 + i * 0.05).visitMinutes(180).build());
        }
        day.add(Place.builder("f").category(Categories.FOOD).location(10.70, 106.60).visitMinutes(60).build());
        DailySchedule ds = optimizer.optimize(new DraftPlan(Collections.singletonList(day),
                PlanSource.RULE)).get(0);
        boolean hasFood = false;
        for (ScheduleItem it : ds.getItems()) {
            hasFood |= it.getPlace().isFood();
        }
        assertTrue("bữa ăn được giữ lại", hasFood);
        assertTrue(ds.getTotalMinutes() <= policy.dayMinutes());
    }

    @Test
    public void droppedPlaceMovesToAnotherDayInsteadOfDisappearing() {
        // Ngày 1 quá dài (4 điểm x 240 phút), ngày 2 chỉ có một điểm ở ngay gần đó.
        List<Place> day1 = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            day1.add(Place.builder("a" + i).category(Categories.HERITAGE)
                    .location(10.7700 + i * 0.001, 106.6950).visitMinutes(240).build());
        }
        List<Place> day2 = Collections.singletonList(Place.builder("b0").category(Categories.HERITAGE)
                .location(10.7710, 106.6955).visitMinutes(30).build());
        List<DailySchedule> out = optimizer.optimize(new DraftPlan(Arrays.asList(day1, day2), PlanSource.RULE));
        int placed = out.get(0).getItems().size() + out.get(1).getItems().size();
        assertEquals("không mất điểm nào khi ngày 2 còn chỗ", 5, placed);
        assertFalse(out.get(1).getItems().isEmpty());
    }
}
