package com.roamroots.app.planner.data.generator;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.roamroots.app.catalog.domain.Categories;
import com.roamroots.app.catalog.domain.Place;
import com.roamroots.app.planner.domain.generator.PlaceScorer;
import com.roamroots.app.planner.domain.model.DraftPlan;
import com.roamroots.app.planner.domain.model.GenerationException;
import com.roamroots.app.planner.domain.model.PlanError;
import com.roamroots.app.planner.domain.model.PlanSource;
import com.roamroots.app.planner.domain.policy.BudgetPolicy;
import com.roamroots.app.planner.domain.policy.TravelPolicy;
import com.roamroots.app.testutil.TestData;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class RuleBasedItineraryGeneratorTest {
    private final TravelPolicy policy = TravelPolicy.defaults();
    private final RuleBasedItineraryGenerator generator = new RuleBasedItineraryGenerator(
            new PlaceScorer(BudgetPolicy.defaults()), policy);

    private static boolean hasFood(List<Place> day) {
        for (Place p : day) {
            if (p.isFood()) {
                return true;
            }
        }
        return false;
    }

    @Test
    public void invariants_acrossDayCounts() throws Exception {
        List<Place> candidates = TestData.threeZones();
        Set<String> allowed = new HashSet<>();
        for (Place p : candidates) {
            allowed.add(p.getId());
        }
        for (int days = 1; days <= 4; days++) {
            DraftPlan plan = generator.generate(TestData.request(days), candidates);
            assertEquals(PlanSource.RULE, plan.getSource());
            assertEquals(days, plan.getDays().size());
            Set<String> seen = new HashSet<>();
            for (List<Place> day : plan.getDays()) {
                assertTrue("ngày không rỗng (days=" + days + ")", day.size() >= 1);
                assertTrue("không vượt tối đa mỗi ngày", day.size() <= policy.maxPlacesPerDay);
                for (Place p : day) {
                    assertTrue("chỉ dùng ứng viên có thật", allowed.contains(p.getId()));
                    assertTrue("không trùng giữa các ngày", seen.add(p.getId()));
                }
            }
        }
    }

    @Test
    public void everyDayHasAFoodPlaceWhenDataAllows() throws Exception {
        DraftPlan plan = generator.generate(TestData.request(3), TestData.threeZones());
        for (List<Place> day : plan.getDays()) {
            assertTrue("mỗi ngày có điểm ẩm thực", hasFood(day));
        }
    }

    private static int countFood(List<Place> day) {
        int n = 0;
        for (Place p : day) {
            if (p.isFood()) {
                n++;
            }
        }
        return n;
    }

    @Test
    public void sightsAreSplitEvenlyAndFoodIsOnlyTheMeals() throws Exception {
        for (int days = 2; days <= 3; days++) {
            DraftPlan plan = generator.generate(TestData.request(days), TestData.threeZones());
            int minSights = Integer.MAX_VALUE;
            int maxSights = 0;
            for (List<Place> day : plan.getDays()) {
                int sights = day.size() - countFood(day);
                assertTrue("không có ngày toàn món ăn (days=" + days + ")", sights >= 1);
                assertTrue("không quá " + policy.mealsPerDay + " bữa mỗi ngày", countFood(day) <= policy.mealsPerDay);
                minSights = Math.min(minSights, sights);
                maxSights = Math.max(maxSights, sights);
            }
            assertTrue("các ngày chênh nhau tối đa một điểm tham quan (days=" + days + ")",
                    maxSights - minSights <= 1);
        }
    }

    @Test
    public void foodOnlyCandidatesStillProduceAPlan() throws Exception {
        List<Place> foods = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            foods.add(TestData.place("f" + i, Categories.FOOD, "z", 10.77 + i * 0.001, 106.69));
        }
        DraftPlan plan = generator.generate(TestData.request(2), foods);
        assertEquals(2, plan.getDays().size());
        assertEquals(6, plan.getTotalPlaces());
    }

    @Test
    public void respectsTargetPlacesPerDay() throws Exception {
        DraftPlan plan = generator.generate(TestData.request(2), TestData.threeZones());
        // Không ít hơn mục tiêu (bù điểm cho ngày thưa chỉ làm tăng), không vượt tối đa mỗi ngày.
        assertTrue(plan.getTotalPlaces() >= 2 * policy.targetPlacesPerDay);
        assertTrue(plan.getTotalPlaces() <= 2 * policy.maxPlacesPerDay);
    }

    @Test
    public void isDeterministic() throws Exception {
        DraftPlan a = generator.generate(TestData.request(3), TestData.threeZones());
        DraftPlan b = generator.generate(TestData.request(3), TestData.threeZones());
        for (int d = 0; d < 3; d++) {
            assertEquals(a.getDays().get(d), b.getDays().get(d));
        }
    }

    @Test
    public void clusteringSeparatesFarApartAreas() {
        List<Place> places = TestData.threeZones();
        RuleBasedItineraryGenerator.Projector proj = new RuleBasedItineraryGenerator.Projector(places);
        List<List<Place>> clusters = generator.clusterByDay(places, 3, proj);
        assertEquals(3, clusters.size());
        for (List<Place> c : clusters) {
            assertTrue(c.size() > 0);
            String zone = c.get(0).getZoneId();
            for (Place p : c) {
                assertEquals("mỗi cụm thuộc một khu", zone, p.getZoneId());
            }
        }
    }

    @Test
    public void rebalanceMovesPlacesOutOfOversizedCluster() {
        List<Place> centre = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            centre.add(TestData.place("a" + i, Categories.HERITAGE, "z", 10.77 + i * 0.001, 106.69));
        }
        List<Place> other = new ArrayList<>();
        other.add(TestData.place("b0", Categories.HERITAGE, "z", 10.80, 106.72));
        List<List<Place>> clusters = new ArrayList<>();
        clusters.add(centre);
        clusters.add(other);
        RuleBasedItineraryGenerator.Projector proj = new RuleBasedItineraryGenerator.Projector(
                TestData.threeZones());
        generator.rebalance(clusters, proj);
        assertTrue(clusters.get(0).size() <= policy.maxPlacesPerDay);
        assertEquals(9, clusters.get(0).size() + clusters.get(1).size());
    }

    @Test
    public void emptyClusterStealsFromTheLargest() {
        List<List<Place>> clusters = new ArrayList<>();
        List<Place> big = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            big.add(TestData.place("a" + i, Categories.HERITAGE, "z", 10.77 + i * 0.01, 106.69));
        }
        clusters.add(big);
        clusters.add(new ArrayList<Place>());
        generator.rebalance(clusters, new RuleBasedItineraryGenerator.Projector(big));
        assertTrue(clusters.get(1).size() >= 1);
        assertEquals(4, clusters.get(0).size() + clusters.get(1).size());
    }

    @Test
    public void foodIsPulledInFromUnselectedCandidatesWhenAnotherDayHasNone() throws Exception {
        // 2 ngày, chỉ 1 điểm ẩm thực trong dữ liệu: một ngày vẫn thiếu, không được crash hay trùng.
        List<Place> places = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            places.add(TestData.place("n" + i, Categories.HERITAGE, "z", 10.77 + i * 0.001, 106.69));
            places.add(TestData.place("s" + i, Categories.HERITAGE, "z", 10.80 + i * 0.001, 106.72));
        }
        places.add(TestData.place("food", Categories.FOOD, "z", 10.771, 106.691));
        DraftPlan plan = generator.generate(TestData.request(2), places);
        Set<String> seen = new HashSet<>();
        for (List<Place> day : plan.getDays()) {
            for (Place p : day) {
                assertTrue(seen.add(p.getId()));
            }
        }
        assertEquals(2, plan.getDays().size());
    }

    @Test
    public void emptyCandidatesIsAnError() {
        try {
            generator.generate(TestData.request(2), Collections.<Place>emptyList());
            org.junit.Assert.fail("phải ném GenerationException");
        } catch (GenerationException e) {
            assertEquals(PlanError.NOT_ENOUGH_PLACES, e.getReason());
        }
    }

    @Test
    public void scorerPrefersMatchingInterestAndHigherRating() {
        PlaceScorer scorer = new PlaceScorer(BudgetPolicy.defaults());
        Set<com.roamroots.app.catalog.domain.Interest> interests = new HashSet<>();
        interests.add(TestData.interest("history", Categories.HERITAGE));
        com.roamroots.app.planner.domain.model.TripRequest req = TestData.request(2, 6_000_000L, 2, interests);
        Place match = Place.builder("m").category(Categories.HERITAGE).rating(4.0f).build();
        Place noMatch = Place.builder("n").category(Categories.CHECKIN).rating(4.0f).build();
        Place better = Place.builder("b").category(Categories.HERITAGE).rating(4.8f).build();
        assertTrue(scorer.score(match, req) > scorer.score(noMatch, req));
        assertTrue(scorer.score(better, req) > scorer.score(match, req));
    }

    @Test
    public void scorerPenalisesPlacesAboveTheAffordableLevel() {
        PlaceScorer scorer = new PlaceScorer(BudgetPolicy.defaults());
        // 600.000/ngưỡng: 1 người, 1 ngày, 300.000 => mức cho phép 1
        com.roamroots.app.planner.domain.model.TripRequest tight = TestData.request(1, 300_000L, 1,
                Collections.<com.roamroots.app.catalog.domain.Interest>emptySet());
        Place cheap = Place.builder("c").category(Categories.HERITAGE).rating(4f).priceLevel(1).build();
        Place pricey = Place.builder("p").category(Categories.HERITAGE).rating(4f).priceLevel(3).build();
        assertEquals(0.1, scorer.score(cheap, tight) - scorer.score(pricey, tight), 1e-9);
    }

    @Test
    public void sparseDayIsToppedUpWithNearbyUnselectedPlaces() {
        // Ngày 1 chỉ có 1 điểm ở phía tây; còn hai điểm CHƯA chọn nằm ngay cạnh nó.
        Place lone = TestData.place("lone", Categories.HERITAGE, "w", 10.7500, 106.6500);
        Place near1 = TestData.place("near1", Categories.HERITAGE, "w", 10.7510, 106.6510);
        Place near2 = TestData.place("near2", Categories.HERITAGE, "w", 10.7520, 106.6520);
        Place east1 = TestData.place("east1", Categories.HERITAGE, "e", 10.80, 106.72);
        List<Place> ranked = java.util.Arrays.asList(east1, lone, near1, near2);
        List<List<Place>> clusters = new ArrayList<>();
        clusters.add(new ArrayList<>(Collections.singletonList(lone)));
        clusters.add(new ArrayList<>(Collections.singletonList(east1)));
        generator.topUpSparseDays(clusters, ranked,
                new RuleBasedItineraryGenerator.Projector(ranked));
        assertEquals("ngày phía tây được bù đủ 3 điểm", policy.minPlacesPerDay, clusters.get(0).size());
        assertTrue(clusters.get(0).contains(near1) && clusters.get(0).contains(near2));
        assertTrue("không lấy điểm của ngày khác", !clusters.get(0).contains(east1));
    }

    @Test
    public void topUpIgnoresPlacesBeyondTheRadius() {
        Place lone = TestData.place("lone", Categories.HERITAGE, "w", 10.7500, 106.6500);
        Place far = TestData.place("far", Categories.HERITAGE, "e", 10.9500, 106.9500); // hàng chục km
        List<Place> ranked = java.util.Arrays.asList(lone, far);
        List<List<Place>> clusters = new ArrayList<>();
        clusters.add(new ArrayList<>(Collections.singletonList(lone)));
        generator.topUpSparseDays(clusters, ranked, new RuleBasedItineraryGenerator.Projector(ranked));
        assertEquals("thà ngày ngắn còn hơn kéo điểm quá xa", 1, clusters.get(0).size());
    }

    @Test
    public void generatedDaysAreNeverTooSparseWhenNearbyCandidatesExist() throws Exception {
        for (int days = 1; days <= 3; days++) {
            DraftPlan plan = generator.generate(TestData.request(days), TestData.threeZones());
            for (List<Place> day : plan.getDays()) {
                assertTrue("mỗi ngày có từ " + policy.minPlacesPerDay + " điểm (days=" + days + ")",
                        day.size() >= policy.minPlacesPerDay);
            }
        }
    }
}
