package com.roamroots.app.planner.domain.route;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.roamroots.app.catalog.domain.Categories;
import com.roamroots.app.catalog.domain.Place;
import com.roamroots.app.planner.data.route.HaversineDistanceCalculator;
import com.roamroots.app.planner.domain.model.DailySchedule;
import com.roamroots.app.planner.domain.model.DraftPlan;
import com.roamroots.app.planner.domain.model.Leg;
import com.roamroots.app.planner.domain.model.PlanSource;
import com.roamroots.app.planner.domain.model.ScheduleItem;
import com.roamroots.app.planner.domain.model.TimeSlot;
import com.roamroots.app.planner.domain.model.TransportMode;
import com.roamroots.app.planner.domain.policy.TravelPolicy;
import com.roamroots.app.testutil.TestData;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public class RouteOptimizerTest {
    private final TravelPolicy policy = TravelPolicy.defaults();
    private final RouteOptimizer optimizer =
            new RouteOptimizer(new HaversineDistanceCalculator(policy), policy);

    private static Place at(String id, double lat, double lng) {
        return TestData.place(id, Categories.HERITAGE, "z", lat, lng);
    }

    private static int[] ids(List<ScheduleItem> items) {
        int[] r = new int[items.size()];
        for (int i = 0; i < r.length; i++) {
            r[i] = Integer.parseInt(items.get(i).getPlace().getId().substring(1));
        }
        return r;
    }

    @Test
    public void pointsOnALine_areVisitedInMonotoneOrder() {
        // lng tăng dần: p0 < p1 < p2 < p3, nhưng đưa vào theo thứ tự lộn xộn
        List<Place> day = new ArrayList<>();
        day.add(at("p2", 10.77, 106.72));
        day.add(at("p0", 10.77, 106.69));
        day.add(at("p3", 10.77, 106.75));
        day.add(at("p1", 10.77, 106.70));
        List<DailySchedule> out = optimizer.optimize(
                new DraftPlan(Collections.singletonList(day), PlanSource.RULE));
        int[] order = ids(out.get(0).getItems());
        boolean up = order[0] < order[1] && order[1] < order[2] && order[2] < order[3];
        boolean down = order[0] > order[1] && order[1] > order[2] && order[2] > order[3];
        assertTrue("thứ tự phải đơn điệu: " + java.util.Arrays.toString(order), up || down);
    }

    @Test
    public void exactIsNeverWorseThanTwoOptNeverWorseThanNearestNeighbor() {
        Random rnd = new Random(42);
        for (int trial = 0; trial < 20; trial++) {
            int n = 8;
            List<Place> places = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                places.add(at("p" + i, 10.70 + rnd.nextDouble() * 0.15, 106.60 + rnd.nextDouble() * 0.20));
            }
            double[][] m = optimizer.buildMatrix(places);
            double exact = RouteOptimizer.pathLength(optimizer.bestOrderExact(m), m);
            int[] nn = optimizer.nearestNeighbor(m);
            double nnLen = RouteOptimizer.pathLength(nn, m);
            double twoOpt = RouteOptimizer.pathLength(optimizer.twoOpt(nn, m), m);
            assertTrue("exact <= 2opt", exact <= twoOpt + 1e-6);
            assertTrue("2opt <= nn", twoOpt <= nnLen + 1e-6);
            assertTrue("2opt gần tối ưu (<= 1.3x)", twoOpt <= exact * 1.3 + 1e-6);
        }
    }


    @Test
    public void twoOptStrictlyImprovesABadOrder() {
        // Điểm trên một đường thẳng nhưng bị xếp lộn xộn: đường đi ban đầu rất dài, 2-opt phải rút ngắn rõ rệt.
        List<Place> places = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            places.add(at("p" + i, 10.77, 106.60 + i * 0.01));
        }
        double[][] m = optimizer.buildMatrix(places);
        int[] scrambled = {5, 11, 0, 8, 2, 9, 4, 10, 1, 7, 3, 6};
        double before = RouteOptimizer.pathLength(scrambled, m);
        int[] improved = optimizer.twoOpt(scrambled, m);
        double after = RouteOptimizer.pathLength(improved, m);
        assertTrue("2-opt phải rút ngắn đáng kể: " + before + " -> " + after, after < before * 0.5);
        // kết quả vẫn là một hoán vị của 0..11
        boolean[] seen = new boolean[12];
        for (int v : improved) {
            seen[v] = true;
        }
        for (boolean b : seen) {
            assertTrue(b);
        }
    }

    @Test
    public void twoOptDoesNotModifyItsInput() {
        double[][] m = optimizer.buildMatrix(java.util.Arrays.asList(
                at("p0", 10.77, 106.60), at("p1", 10.77, 106.62), at("p2", 10.77, 106.61)));
        int[] input = {0, 1, 2};
        optimizer.twoOpt(input, m);
        assertEquals(0, input[0]);
        assertEquals(1, input[1]);
        assertEquals(2, input[2]);
    }

    @Test
    public void largeDayUsesHeuristicAndKeepsEveryPlaceOnce() {
        List<Place> day = new ArrayList<>();
        Random rnd = new Random(7);
        for (int i = 0; i < 12; i++) {
            day.add(at("p" + i, 10.76 + rnd.nextDouble() * 0.02, 106.68 + rnd.nextDouble() * 0.02));
        }
        TravelPolicy big = TravelPolicy.builder().exactSearchLimit(8).build();
        RouteOptimizer opt = new RouteOptimizer(new HaversineDistanceCalculator(big), big);
        List<ScheduleItem> items = opt.optimize(new DraftPlan(Collections.singletonList(day),
                PlanSource.RULE)).get(0).getItems();
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (ScheduleItem it : items) {
            assertTrue(seen.add(it.getPlace().getId()));
        }
        assertEquals(items.size(), seen.size());
        assertTrue(items.size() <= 12 && items.size() >= 1);
    }

    @Test
    public void legsUseWalkWhenShortAndMotorbikeWhenLong() {
        Place a = at("p0", 10.7725, 106.6980);
        Place near = at("p1", 10.7740, 106.6980);   // ~170 m x 1.4
        Place far = at("p2", 10.7950, 106.7219);    // vài km
        List<Leg> legs = optimizer.buildLegs(java.util.Arrays.asList(a, near, far));
        assertEquals(2, legs.size());
        assertEquals(TransportMode.WALK, legs.get(0).getMode());
        assertEquals(0.0, legs.get(0).getCost(), 1e-9);
        assertEquals(TransportMode.MOTORBIKE, legs.get(1).getMode());
        assertTrue(legs.get(1).getCost() > 0);
        // xe máy luôn cộng đệm gửi xe
        double km = legs.get(1).getDistanceMeters() / 1000.0;
        int expected = (int) Math.round(km / policy.motorbikeSpeedKmh * 60) + policy.parkingBufferMin;
        assertEquals(expected, legs.get(1).getDurationMin());
    }

    @Test
    public void timesStartAtDayStartAndSlotsFollowThresholds() {
        Place a = at("p0", 10.7725, 106.6980);
        Place b = at("p1", 10.7726, 106.6981);
        List<ScheduleItem> items = optimizer.buildItems(java.util.Arrays.asList(a, b));
        assertEquals(policy.dayStartMinute, items.get(0).getArrivalMinutes());
        assertEquals(TimeSlot.MORNING, items.get(0).getTimeSlot());
        assertEquals(1, items.get(0).getOrderInDay());
        assertEquals(2, items.get(1).getOrderInDay());
        // điểm 2 đến sau 60 phút tham quan + chặng
        assertTrue(items.get(1).getArrivalMinutes() >= policy.dayStartMinute + 60);

        assertEquals(TimeSlot.MORNING, TimeSlot.fromMinuteOfDay(689, policy));
        assertEquals(TimeSlot.NOON, TimeSlot.fromMinuteOfDay(690, policy));
        assertEquals(TimeSlot.AFTERNOON, TimeSlot.fromMinuteOfDay(840, policy));
        assertEquals(TimeSlot.EVENING, TimeSlot.fromMinuteOfDay(1080, policy));
    }

    @Test
    public void overlongDayDropsLastPlacesUntilItFits() {
        List<Place> day = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            day.add(Place.builder("p" + i).category(Categories.HERITAGE)
                    .location(10.70 + i * 0.05, 106.60 + i * 0.05).visitMinutes(180).build());
        }
        DailySchedule ds = optimizer.optimize(new DraftPlan(Collections.singletonList(day),
                PlanSource.RULE)).get(0);
        assertTrue(ds.getItems().size() < 6);
        assertTrue(ds.getItems().size() >= 1);
        assertTrue(ds.getTotalMinutes() <= policy.dayMinutes());
    }

    @Test
    public void mealRule_foodIsNotScheduledInTheMorningWhenAnotherPlaceExists() {
        Place food = TestData.place("p0", Categories.FOOD, "z", 10.7725, 106.6980);
        Place museum = TestData.place("p1", Categories.HERITAGE, "z", 10.7730, 106.6985);
        DraftPlan draft = new DraftPlan(Collections.singletonList(java.util.Arrays.asList(food, museum)),
                PlanSource.RULE);
        List<ScheduleItem> items = optimizer.optimize(draft).get(0).getItems();
        assertFalse(items.get(0).getPlace().isFood());

        TravelPolicy off = TravelPolicy.builder().mealRuleEnabled(false).build();
        RouteOptimizer plain = new RouteOptimizer(new HaversineDistanceCalculator(off), off);
        List<ScheduleItem> raw = plain.optimize(draft).get(0).getItems();
        assertEquals(2, raw.size());
    }

    @Test
    public void singlePlaceAndEmptyDayAreHandled() {
        DraftPlan draft = new DraftPlan(java.util.Arrays.asList(
                Collections.singletonList(at("p0", 10.77, 106.69)),
                Collections.<Place>emptyList()), PlanSource.RULE);
        List<DailySchedule> out = optimizer.optimize(draft);
        assertEquals(2, out.size());
        assertEquals(1, out.get(0).getItems().size());
        assertEquals(null, out.get(0).getItems().get(0).getLegFromPrevious());
        assertEquals(0, out.get(1).getItems().size());
    }
}
