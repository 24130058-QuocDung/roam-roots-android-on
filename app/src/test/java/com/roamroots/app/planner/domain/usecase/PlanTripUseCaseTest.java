package com.roamroots.app.planner.domain.usecase;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.roamroots.app.catalog.domain.Interest;
import com.roamroots.app.catalog.domain.Place;
import com.roamroots.app.catalog.domain.PlaceRepository;
import com.roamroots.app.planner.data.generator.FallbackItineraryGenerator;
import com.roamroots.app.planner.data.generator.RuleBasedItineraryGenerator;
import com.roamroots.app.planner.data.route.HaversineDistanceCalculator;
import com.roamroots.app.planner.domain.generator.ItineraryGenerator;
import com.roamroots.app.planner.domain.generator.PlaceScorer;
import com.roamroots.app.planner.domain.model.DailySchedule;
import com.roamroots.app.planner.domain.model.DraftPlan;
import com.roamroots.app.planner.domain.model.GenerationException;
import com.roamroots.app.planner.domain.model.Itinerary;
import com.roamroots.app.planner.domain.model.PlanError;
import com.roamroots.app.planner.domain.model.PlanOutcome;
import com.roamroots.app.planner.domain.model.PlanSource;
import com.roamroots.app.planner.domain.model.TripRequest;
import com.roamroots.app.planner.domain.policy.BudgetPolicy;
import com.roamroots.app.planner.domain.policy.TravelPolicy;
import com.roamroots.app.planner.domain.route.RouteOptimizer;
import com.roamroots.app.testutil.TestData;

import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

public class PlanTripUseCaseTest {
    private final TravelPolicy policy = TravelPolicy.defaults();
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-03T05:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"));

    private static final class FakePlaces implements PlaceRepository {
        final List<Place> places;
        int calls;

        FakePlaces(List<Place> places) {
            this.places = places;
        }

        @Override
        public List<Place> getCandidates(List<String> zoneIds, Set<Interest> interests) {
            calls++;
            return places;
        }
    }

    /** Mỗi lần gọi trả một mã khác nhau (id-1, id-2, ...) vì các phương án phải có mã riêng. */
    private static Supplier<String> counterIds() {
        final AtomicInteger n = new AtomicInteger();
        return new Supplier<String>() {
            @Override
            public String get() {
                return "id-" + n.incrementAndGet();
            }
        };
    }

    private RouteOptimizer optimizer() {
        return new RouteOptimizer(new HaversineDistanceCalculator(policy), policy);
    }

    /** Use case chỉ có một phương án (không có phương án thay thế). */
    private PlanTripUseCase useCase(PlaceRepository places, ItineraryGenerator gen) {
        return new PlanTripUseCase(places, gen, optimizer(), policy, "TP.HCM", clock, counterIds());
    }

    /** Use case có phương án chính "Vừa phải" và các phương án thay thế cho trước. */
    private PlanTripUseCase useCase(PlaceRepository places, ItineraryGenerator gen,
                                    List<PlanTripUseCase.Alternative> alternatives) {
        return new PlanTripUseCase(places, gen, "Vừa phải", alternatives, optimizer(), policy,
                "TP.HCM", clock, counterIds());
    }

    private ItineraryGenerator rule() {
        return rule(policy);
    }

    private ItineraryGenerator rule(TravelPolicy p) {
        return new RuleBasedItineraryGenerator(new PlaceScorer(BudgetPolicy.defaults()), p);
    }

    private PlanTripUseCase.Alternative relaxed() {
        return new PlanTripUseCase.Alternative("Thong thả",
                rule(TravelPolicy.builder().targetPlacesPerDay(3).build()));
    }

    private PlanTripUseCase.Alternative packed() {
        return new PlanTripUseCase.Alternative("Khám phá nhiều",
                rule(TravelPolicy.builder().targetPlacesPerDay(5).build()));
    }

    private static ItineraryGenerator failing(final PlanError reason) {
        return new ItineraryGenerator() {
            @Override
            public DraftPlan generate(TripRequest r, List<Place> c) throws GenerationException {
                throw new GenerationException(reason);
            }
        };
    }

    @Test
    public void happyPath_buildsADraftMadeOnlyOfCandidates() {
        FakePlaces places = new FakePlaces(TestData.threeZones());
        PlanOutcome out = useCase(places, rule()).execute(TestData.request(3));

        assertTrue(out.isSuccess());
        assertEquals(1, out.getOptions().size());
        Itinerary it = out.getOptions().get(0);
        assertEquals(3, it.getDays().size());
        assertEquals(PlanSource.RULE, it.getSource());
        assertEquals("TP.HCM · 3 ngày", it.getTitle());
        assertEquals(clock.millis(), it.getCreatedAt());
        Set<String> allowed = new HashSet<>();
        for (Place p : TestData.threeZones()) {
            allowed.add(p.getId());
        }
        for (Place p : it.getAllPlaces()) {
            assertTrue(allowed.contains(p.getId()));
        }
        for (DailySchedule d : it.getDays()) {
            assertTrue(d.getItems().size() >= 1);
            assertEquals(1, d.getItems().get(0).getOrderInDay());
            assertEquals(null, d.getItems().get(0).getLegFromPrevious());
        }
    }

    @Test
    public void withAlternatives_returnsSeveralDistinctOptionsWithLabelledTitles() {
        PlanOutcome out = useCase(new FakePlaces(TestData.threeZones()), rule(),
                Arrays.asList(relaxed(), packed())).execute(TestData.request(2));

        assertTrue(out.isSuccess());
        List<Itinerary> options = out.getOptions();
        assertTrue("phải có ít nhất hai phương án để chọn", options.size() >= 2);
        assertTrue(options.size() <= PlanTripUseCase.MAX_OPTIONS);
        assertEquals("TP.HCM · 2 ngày · Vừa phải", options.get(0).getTitle());
        Set<String> ids = new HashSet<>();
        Set<String> titles = new HashSet<>();
        for (Itinerary it : options) {
            ids.add(it.getId());
            titles.add(it.getTitle());
        }
        assertEquals("mỗi phương án có mã riêng", options.size(), ids.size());
        assertEquals("mỗi phương án có tiêu đề riêng", options.size(), titles.size());
    }

    @Test
    public void anAlternativeThatDuplicatesAnExistingOptionIsDropped() {
        // Phương án thay thế dùng đúng bộ sinh của phương án chính nên cho cùng kết quả.
        PlanTripUseCase.Alternative same = new PlanTripUseCase.Alternative("Trùng", rule());
        PlanOutcome out = useCase(new FakePlaces(TestData.threeZones()), rule(),
                Collections.singletonList(same)).execute(TestData.request(2));
        assertTrue(out.isSuccess());
        assertEquals(1, out.getOptions().size());
    }

    @Test
    public void aFailingAlternativeIsSkippedButTheMainOptionSurvives() {
        PlanTripUseCase.Alternative broken =
                new PlanTripUseCase.Alternative("Hỏng", failing(PlanError.INVALID_RESPONSE));
        PlanOutcome out = useCase(new FakePlaces(TestData.threeZones()), rule(),
                Arrays.asList(broken, packed())).execute(TestData.request(2));
        assertTrue(out.isSuccess());
        assertFalse(out.getOptions().isEmpty());
        assertEquals("TP.HCM · 2 ngày · Vừa phải", out.getOptions().get(0).getTitle());
    }

    @Test
    public void aFailingMainOptionFailsTheWholeRun() {
        PlanOutcome out = useCase(new FakePlaces(TestData.threeZones()), failing(PlanError.TIMEOUT),
                Arrays.asList(relaxed(), packed())).execute(TestData.request(2));
        assertFalse(out.isSuccess());
        assertEquals(PlanError.TIMEOUT, out.getError());
        assertTrue(out.getOptions().isEmpty());
    }

    @Test
    public void notEnoughCandidates_stopsBeforeCallingTheGenerator() {
        final int[] generatorCalls = {0};
        ItineraryGenerator counting = new ItineraryGenerator() {
            @Override
            public DraftPlan generate(TripRequest r, List<Place> c) throws GenerationException {
                generatorCalls[0]++;
                throw new GenerationException(PlanError.TIMEOUT);
            }
        };
        List<Place> five = new ArrayList<>(TestData.threeZones().subList(0, 5)); // 5 < 2 ngày x 3
        PlanOutcome out = useCase(new FakePlaces(five), counting).execute(TestData.request(2));
        assertFalse(out.isSuccess());
        assertEquals(PlanError.NOT_ENOUGH_PLACES, out.getError());
        assertEquals(0, generatorCalls[0]);
    }

    @Test
    public void generatorFailureBecomesAnErrorOutcome() {
        PlanOutcome out = useCase(new FakePlaces(TestData.threeZones()), failing(PlanError.INVALID_RESPONSE))
                .execute(TestData.request(2));
        assertEquals(PlanError.INVALID_RESPONSE, out.getError());
    }

    @Test
    public void primaryAiFailureStillProducesAnOptionThroughFallback() {
        PlanOutcome out = useCase(new FakePlaces(TestData.threeZones()),
                new FallbackItineraryGenerator(failing(PlanError.NO_NETWORK), rule()))
                .execute(TestData.request(2));
        assertTrue("chế độ máy bay vẫn tạo được lịch trình", out.isSuccess());
        assertEquals(PlanSource.RULE, out.getOptions().get(0).getSource());
    }

    @Test
    public void cancellationStopsTheUseCase() {
        Thread.currentThread().interrupt();
        try {
            useCase(new FakePlaces(TestData.threeZones()), rule()).execute(TestData.request(2));
            org.junit.Assert.fail("phải ném CancellationException");
        } catch (CancellationException expected) {
            // đúng như mong đợi: dừng sớm, không tạo gì
        } finally {
            Thread.interrupted();
        }
    }
}
