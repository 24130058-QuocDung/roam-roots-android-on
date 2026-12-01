package com.roamroots.app.planner.presentation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import org.junit.Rule;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.roamroots.app.catalog.domain.Interest;
import com.roamroots.app.catalog.domain.InterestRepository;
import com.roamroots.app.catalog.domain.Place;
import com.roamroots.app.catalog.domain.PlaceRepository;
import com.roamroots.app.core.Event;
import com.roamroots.app.planner.data.generator.RuleBasedItineraryGenerator;
import com.roamroots.app.planner.data.route.HaversineDistanceCalculator;
import com.roamroots.app.planner.domain.generator.ItineraryGenerator;
import com.roamroots.app.planner.domain.generator.PlaceScorer;
import com.roamroots.app.planner.domain.model.DraftPlan;
import com.roamroots.app.planner.domain.model.FormInput;
import com.roamroots.app.planner.domain.model.GenerationException;
import com.roamroots.app.planner.domain.model.PlanError;
import com.roamroots.app.planner.domain.model.TravelStyle;
import com.roamroots.app.planner.domain.model.TripRequest;
import com.roamroots.app.planner.domain.policy.BudgetPolicy;
import com.roamroots.app.planner.domain.policy.TravelPolicy;
import com.roamroots.app.planner.domain.route.RouteOptimizer;
import com.roamroots.app.planner.domain.usecase.PlanTripUseCase;
import com.roamroots.app.planner.domain.validation.FormField;
import com.roamroots.app.planner.domain.validation.SoftWarning;
import com.roamroots.app.planner.domain.validation.TripRequestValidator;
import com.roamroots.app.planner.domain.validation.ValidationCode;
import com.roamroots.app.testutil.TestData;
import com.roamroots.app.testutil.TestExecutors;

import org.junit.Before;
import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

public class PlannerViewModelTest {
    private final TravelPolicy policy = TravelPolicy.defaults();
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-03T05:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"));

    /** Cho phép LiveData chạy trên luồng của JUnit (thư viện androidx.arch.core:core-testing). */
    @Rule public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private TestExecutors exec;
    private PlannerViewModel vm;
    private ItineraryGenerator generator;
    private DraftItineraryStore store;
    private final MutableLiveData<List<Interest>> interests = new MutableLiveData<>();

    @Before
    public void setUp() {
        exec = new TestExecutors();
        generator = new RuleBasedItineraryGenerator(new PlaceScorer(BudgetPolicy.defaults()), policy);
        build();
    }

    /** Dựng ViewModel với generator hiện tại (test có thể đổi generator rồi gọi lại). */
    private void build() {
        PlaceRepository places = new PlaceRepository() {
            @Override public List<Place> getCandidates(List<String> z, Set<Interest> i) { return TestData.threeZones(); }
        };
        final AtomicInteger ids = new AtomicInteger();
        PlanTripUseCase useCase = new PlanTripUseCase(places, generator,
                new RouteOptimizer(new HaversineDistanceCalculator(policy), policy), policy,
                "TP.HCM", clock, new Supplier<String>() {
                    @Override public String get() { return "draft-" + ids.incrementAndGet(); }
                });
        store = new DraftItineraryStore();
        InterestRepository interestRepo = new InterestRepository() {
            @Override public LiveData<List<Interest>> observeAll() { return interests; }
            @Override public List<Interest> getAll() { return Collections.emptyList(); }
        };
        vm = new PlannerViewModel(new TripRequestValidator(policy, BudgetPolicy.defaults(), clock),
                useCase, exec.executors, interestRepo, store);
    }

    private static long utc(int d) {
        return LocalDate.of(2026, 11, d).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
    }

    private static FormInput validForm() {
        return new FormInput(Collections.<String>emptyList(), utc(10), utc(12), 2, 6_000_000L,
                Collections.<Interest>emptySet(), TravelStyle.CAN_BANG, true);
    }

    private static FormInput invalidForm() {
        return new FormInput(Collections.<String>emptyList(), null, null, 0, 0,
                Collections.<Interest>emptySet(), TravelStyle.CAN_BANG, true);
    }

    @Test
    public void startsIdle() {
        assertEquals(PlannerUiState.Status.IDLE, vm.getUiState().getValue().status);
    }

    @Test
    public void invalidFormShowsFieldErrorsAndStartsNoWork() {
        vm.onGenerateClicked(invalidForm());
        PlannerUiState s = vm.getUiState().getValue();
        assertEquals(PlannerUiState.Status.INVALID, s.status);
        assertEquals(ValidationCode.REQUIRED, s.fieldErrors.get(FormField.DATES));
        assertEquals(ValidationCode.REQUIRED, s.fieldErrors.get(FormField.TRAVELERS));
        assertEquals(ValidationCode.REQUIRED, s.fieldErrors.get(FormField.BUDGET));
        assertEquals(0, exec.io.pending());
    }

    @Test
    public void successfulRunShowsLoadingThenPublishesDraftsOnce() {
        vm.onGenerateClicked(validForm());
        assertEquals(PlannerUiState.Status.LOADING, vm.getUiState().getValue().status);
        assertEquals(1, exec.io.pending());

        exec.io.runAll();          // luồng nền chạy xong
        exec.flushMain();          // kết quả về luồng chính

        assertEquals(PlannerUiState.Status.IDLE, vm.getUiState().getValue().status);
        assertEquals("các phương án nằm trong kho nháp", 1, store.observe().getValue().size());
        Event<Integer> event = vm.getOptionsReadyEvent().getValue();
        assertNotNull(event);
        assertEquals(Integer.valueOf(1), event.getContentIfNotHandled());
        assertNull("quay lại màn hình không báo lần nữa", event.getContentIfNotHandled());
    }

    @Test
    public void draftCardsMirrorTheStore() {
        vm.getDraftCards().observeForever(v -> { });
        assertTrue(vm.getDraftCards().getValue().isEmpty());
        vm.onGenerateClicked(validForm());
        exec.io.runAll();
        exec.flushMain();
        assertEquals(1, vm.getDraftCards().getValue().size());
        assertEquals("draft-1", vm.getDraftCards().getValue().get(0).getId());
    }

    @Test
    public void aNewRunReplacesThePreviousDrafts() {
        vm.onGenerateClicked(validForm());
        exec.io.runAll();
        exec.flushMain();
        assertEquals("draft-1", store.observe().getValue().get(0).getId());

        vm.onGenerateClicked(validForm());
        exec.io.runAll();
        exec.flushMain();
        assertEquals(1, store.observe().getValue().size());
        assertEquals("draft-2", store.observe().getValue().get(0).getId());
    }

    @Test
    public void doubleTapWhileLoadingStartsOnlyOneTask() {
        vm.onGenerateClicked(validForm());
        vm.onGenerateClicked(validForm());
        vm.onGenerateClicked(validForm());
        assertEquals(1, exec.io.pending());
    }

    @Test
    public void cancelBeforeTheWorkRunsLeavesNothingBehind() {
        vm.onGenerateClicked(validForm());
        vm.cancel();
        assertEquals(PlannerUiState.Status.IDLE, vm.getUiState().getValue().status);
        exec.io.runAll();
        exec.flushMain();
        assertTrue("việc đã hủy không được chạy", store.observe().getValue().isEmpty());
        assertNull(vm.getOptionsReadyEvent().getValue());
    }

    @Test
    public void aLateResultAfterCancelIsIgnored() {
        vm.onGenerateClicked(validForm());
        exec.io.runAll();          // việc đã chạy xong, kết quả đang chờ trên luồng chính
        vm.cancel();               // nhưng người dùng vừa bấm Hủy
        exec.flushMain();
        assertEquals(PlannerUiState.Status.IDLE, vm.getUiState().getValue().status);
        assertNull("không được báo kết quả sau khi hủy", vm.getOptionsReadyEvent().getValue());
        assertTrue(store.observe().getValue().isEmpty());
    }

    @Test
    public void aStaleResultCannotOverwriteANewerRun() {
        vm.onGenerateClicked(validForm());
        exec.io.runAll();          // kết quả lượt 1 chờ ở luồng chính
        vm.cancel();
        vm.onGenerateClicked(validForm());   // lượt 2
        exec.flushMain();          // kết quả lượt 1 về trước: phải bị bỏ
        assertEquals("vẫn đang tải lượt 2", PlannerUiState.Status.LOADING, vm.getUiState().getValue().status);
        assertNull(vm.getOptionsReadyEvent().getValue());
        exec.io.runAll();
        exec.flushMain();
        assertEquals(PlannerUiState.Status.IDLE, vm.getUiState().getValue().status);
        assertNotNull(vm.getOptionsReadyEvent().getValue());
    }

    @Test
    public void generatorErrorShowsErrorAndRetryWorks() {
        final boolean[] fail = {true};
        final ItineraryGenerator real = generator;
        generator = new ItineraryGenerator() {
            @Override public DraftPlan generate(TripRequest r, List<Place> c) throws GenerationException {
                if (fail[0]) throw new GenerationException(PlanError.TIMEOUT);
                return real.generate(r, c);
            }
        };
        build();
        vm.onGenerateClicked(validForm());
        exec.io.runAll();
        exec.flushMain();
        PlannerUiState s = vm.getUiState().getValue();
        assertEquals(PlannerUiState.Status.ERROR, s.status);
        assertEquals(PlanError.TIMEOUT, s.planError);

        fail[0] = false;           // "Thử lại"
        vm.onGenerateClicked(validForm());
        assertEquals(PlannerUiState.Status.LOADING, vm.getUiState().getValue().status);
        exec.io.runAll();
        exec.flushMain();
        assertEquals(PlannerUiState.Status.IDLE, vm.getUiState().getValue().status);
        assertNotNull(vm.getOptionsReadyEvent().getValue());
    }

    @Test
    public void unexpectedBugBecomesUnknownErrorInsteadOfCrashing() {
        generator = new ItineraryGenerator() {
            @Override public DraftPlan generate(TripRequest r, List<Place> c) { throw new IllegalStateException("bug"); }
        };
        build();
        vm.onGenerateClicked(validForm());
        exec.io.runAll();
        exec.flushMain();
        assertEquals(PlanError.UNKNOWN, vm.getUiState().getValue().planError);
    }

    @Test
    public void softWarningIsKeptThroughLoadingAndError() {
        generator = new ItineraryGenerator() {
            @Override public DraftPlan generate(TripRequest r, List<Place> c) throws GenerationException {
                throw new GenerationException(PlanError.NO_NETWORK);
            }
        };
        build();
        FormInput lowBudget = new FormInput(Collections.<String>emptyList(), utc(10), utc(12), 2, 300_000L,
                Collections.<Interest>emptySet(), TravelStyle.CAN_BANG, true);
        vm.onGenerateClicked(lowBudget);
        assertTrue(vm.getUiState().getValue().softWarnings.contains(SoftWarning.BUDGET_LOW));
        exec.io.runAll();
        exec.flushMain();
        assertTrue(vm.getUiState().getValue().softWarnings.contains(SoftWarning.BUDGET_LOW));
    }

    @Test
    public void leavingTheScreenCancelsTheRunningWork() {
        vm.onGenerateClicked(validForm());
        vm.onCleared();
        exec.io.runAll();
        exec.flushMain();
        assertTrue(store.observe().getValue().isEmpty());
        assertNull(vm.getOptionsReadyEvent().getValue());
    }

    @Test
    public void interestChipsComeFromTheDatabase() {
        assertNull(vm.getInterests().getValue());
        interests.setValue(Collections.singletonList(new Interest("coffee", "Cà phê", Collections.<String>emptySet())));
        assertEquals("Cà phê", vm.getInterests().getValue().get(0).getLabel());
    }
}
