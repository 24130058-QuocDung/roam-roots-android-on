package com.roamroots.app.testutil;

import com.roamroots.app.catalog.domain.Categories;
import com.roamroots.app.catalog.domain.Interest;
import com.roamroots.app.catalog.domain.Place;
import com.roamroots.app.planner.data.route.HaversineDistanceCalculator;
import com.roamroots.app.planner.domain.model.DailySchedule;
import com.roamroots.app.planner.domain.model.DraftPlan;
import com.roamroots.app.planner.domain.model.Itinerary;
import com.roamroots.app.planner.domain.model.PlanSource;
import com.roamroots.app.planner.domain.policy.TravelPolicy;
import com.roamroots.app.planner.domain.route.RouteOptimizer;
import com.roamroots.app.planner.domain.model.TravelStyle;
import com.roamroots.app.planner.domain.model.TripRequest;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Dữ liệu mẫu cho unit test. Tọa độ gần đúng, chỉ để kiểm thử thuật toán (không phải dữ liệu thật). */
public final class TestData {
    private TestData() { }

    public static Place place(String id, String category, String zone, double lat, double lng) {
        return Place.builder(id).name(id).category(category).zoneId(zone).location(lat, lng)
                .rating(4.0f).priceLevel(1).entryFee(0).visitMinutes(60).build();
    }

    /** Ba cụm: trung tâm, Chợ Lớn, Thủ Đức; mỗi cụm có điểm tham quan và điểm ẩm thực. */
    public static List<Place> threeZones() {
        List<Place> l = new ArrayList<>();
        l.add(place("c-benthanh", Categories.CHECKIN, "trung-tam", 10.7725, 106.6980));
        l.add(place("c-nhathoducba", Categories.HERITAGE, "trung-tam", 10.7798, 106.6990));
        l.add(place("c-dinhdoclap", Categories.HERITAGE, "trung-tam", 10.7770, 106.6955));
        l.add(place("c-baotang", Categories.HERITAGE, "trung-tam", 10.7794, 106.6922));
        l.add(place("c-nguyenhue", Categories.CHECKIN, "trung-tam", 10.7742, 106.7037));
        l.add(place("c-food1", Categories.FOOD, "trung-tam", 10.7730, 106.6990));
        l.add(place("c-food2", Categories.FOOD, "trung-tam", 10.7690, 106.6940));
        l.add(place("l-binhtay", Categories.CHECKIN, "cho-lon", 10.7498, 106.6502));
        l.add(place("l-thienhau", Categories.HERITAGE, "cho-lon", 10.7524, 106.6612));
        l.add(place("l-chualon", Categories.HERITAGE, "cho-lon", 10.7551, 106.6640));
        l.add(place("l-food1", Categories.FOOD, "cho-lon", 10.7530, 106.6600));
        l.add(place("t-landmark", Categories.CHECKIN, "thu-duc", 10.7950, 106.7219));
        l.add(place("t-congvien", Categories.CHECKIN, "thu-duc", 10.8050, 106.7250));
        l.add(place("t-chua", Categories.HERITAGE, "thu-duc", 10.8010, 106.7280));
        l.add(place("t-food1", Categories.FOOD, "thu-duc", 10.8000, 106.7300));
        return l;
    }

    public static Interest interest(String id, String... categories) {
        Set<String> cats = new HashSet<>();
        Collections.addAll(cats, categories);
        return new Interest(id, id, cats);
    }

    public static TripRequest request(int days, long budget, int travelers, Set<Interest> interests) {
        LocalDate start = LocalDate.of(2026, 11, 10);
        return new TripRequest(Collections.<String>emptyList(), start, start.plusDays(days - 1),
                travelers, budget, interests, TravelStyle.CAN_BANG, true);
    }

    public static TripRequest request(int days) {
        return request(days, 6_000_000L, 2, Collections.<Interest>emptySet());
    }

    /** Một lịch trình 2 ngày đã sắp tuyến, dựng bằng RouteOptimizer thật. */
    public static Itinerary itinerary(String id, long totalBudget) {
        TravelPolicy policy = TravelPolicy.defaults();
        RouteOptimizer optimizer = new RouteOptimizer(new HaversineDistanceCalculator(policy), policy);
        List<Place> all = threeZones();
        List<List<Place>> days = new ArrayList<>();
        days.add(new ArrayList<>(all.subList(0, 5)));
        days.add(new ArrayList<>(all.subList(7, 11)));
        List<DailySchedule> schedules = optimizer.optimize(new DraftPlan(days, PlanSource.RULE));
        LocalDate start = LocalDate.of(2026, 11, 10);
        return new Itinerary(id, "TP.HCM · 2 ngày", java.util.Arrays.asList("trung-tam", "cho-lon"),
                start, start.plusDays(1), 2, totalBudget, true, TravelStyle.CAN_BANG, PlanSource.RULE,
                1_700_000_000_000L, schedules);
    }
}
