package com.roamroots.app.planner.presentation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import org.junit.Rule;
import org.junit.Before;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.roamroots.app.planner.domain.model.BudgetWarning;
import com.roamroots.app.planner.domain.model.Itinerary;
import com.roamroots.app.planner.domain.model.ItinerarySummary;
import com.roamroots.app.planner.domain.model.PlanSource;
import com.roamroots.app.planner.domain.policy.BudgetPolicy;
import com.roamroots.app.planner.domain.repository.ItineraryRepository;
import com.roamroots.app.planner.domain.usecase.BudgetReconciler;
import com.roamroots.app.planner.domain.usecase.PredictBudgetUseCase;
import com.roamroots.app.testutil.TestData;
import com.roamroots.app.testutil.TestExecutors;

import org.junit.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ResultAndHistoryViewModelTest {

    static class FakeRepo implements ItineraryRepository {
        final Map<String, MutableLiveData<Itinerary>> byId = new HashMap<>();
        final MutableLiveData<List<ItinerarySummary>> all = new MutableLiveData<>();
        final List<String> deleted = new ArrayList<>();
        final List<Itinerary> saved = new ArrayList<>();
        boolean failSave;
        int observeCalls;

        @Override public String save(Itinerary it) {
            if (failSave) throw new com.roamroots.app.planner.domain.model.StorageException(new RuntimeException("disk full"));
            saved.add(it);
            return it.getId();
        }
        @Override public LiveData<Itinerary> observe(String id) {
            observeCalls++;
            if (!byId.containsKey(id)) byId.put(id, new MutableLiveData<Itinerary>());
            return byId.get(id);
        }
        @Override public LiveData<List<ItinerarySummary>> observeAll() { return all; }
        @Override public void delete(String id) { deleted.add(id); }
    }

    /** Cho phép LiveData chạy trên luồng của JUnit (thư viện androidx.arch.core:core-testing). */
    @Rule public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private final FakeRepo repo = new FakeRepo();
    private final DraftItineraryStore store = new DraftItineraryStore();
    private final TestExecutors resultExec = new TestExecutors();
    private final ResultViewModel result = new ResultViewModel(repo,
            new PredictBudgetUseCase(BudgetPolicy.defaults()), new BudgetReconciler(), store,
            resultExec.executors);

    /** LiveData thật chỉ chuyển dữ liệu khi có người quan sát, nên test phải quan sát như Fragment. */
    @Before
    public void observeLikeAFragment() {
        result.getUiState().observeForever(v -> { });
    }

    @Test
    public void resultShowsLoadingThenSuccessWithBudget() {
        result.load("it-1");
        assertEquals(ResultUiState.Status.LOADING, result.getUiState().getValue().status);
        repo.byId.get("it-1").setValue(TestData.itinerary("it-1", 10_000_000L));
        ResultUiState s = result.getUiState().getValue();
        assertEquals(ResultUiState.Status.SUCCESS, s.status);
        assertEquals(10_000_000L, s.budget.getTotal());
        assertEquals("it-1", s.itinerary.getId());
        assertNotNull(s.warning);
    }

    @Test
    public void tooLowBudgetSurfacesAsAWarning() {
        result.load("it-1");
        repo.byId.get("it-1").setValue(TestData.itinerary("it-1", 500_000L));
        assertEquals(BudgetWarning.TOO_LOW, result.getUiState().getValue().warning);
    }

    @Test
    public void deletedItineraryShowsNotFound() {
        result.load("it-1");
        repo.byId.get("it-1").setValue(TestData.itinerary("it-1", 10_000_000L));
        repo.byId.get("it-1").setValue(null);
        assertEquals(ResultUiState.Status.NOT_FOUND, result.getUiState().getValue().status);
    }

    @Test
    public void loadingTheSameIdAgainDoesNotResubscribe() {
        result.load("it-1");
        result.load("it-1");   // xoay màn hình
        assertEquals(1, repo.observeCalls);
    }

    @Test
    public void switchingItineraryDropsTheOldSubscription() {
        result.load("a");
        result.load("b");
        repo.byId.get("b").setValue(TestData.itinerary("b", 10_000_000L));
        repo.byId.get("a").setValue(TestData.itinerary("a", 10_000_000L));   // cập nhật muộn của a
        assertEquals("b", result.getUiState().getValue().itinerary.getId());
    }

    @Test
    public void budgetIsRecomputedWheneverTheItineraryChanges() {
        result.load("it-1");
        repo.byId.get("it-1").setValue(TestData.itinerary("it-1", 10_000_000L));
        long first = result.getUiState().getValue().budget.getTransport();
        repo.byId.get("it-1").setValue(TestData.itinerary("it-1", 20_000_000L));
        assertTrue(result.getUiState().getValue().budget.getTransport() > first);
    }

    // ------------------------------------------------------------------ phương án nháp

    @Test
    public void aDraftIsShownFromMemoryAndNothingIsSavedByViewingIt() {
        store.replace(java.util.Arrays.asList(
                TestData.itinerary("d1", 10_000_000L), TestData.itinerary("d2", 10_000_000L)));
        result.load("d2");
        ResultUiState s = result.getUiState().getValue();
        assertEquals(ResultUiState.Status.SUCCESS, s.status);
        assertTrue("là nháp nên hiện nút chọn", s.isDraft);
        assertEquals("d2", s.itinerary.getId());
        assertEquals("không đụng tới Room khi xem nháp", 0, repo.observeCalls);
        assertTrue("xem nháp không được lưu", repo.saved.isEmpty());
        assertEquals(0, resultExec.io.pending());
    }

    @Test
    public void choosingADraftSavesOnlyThatOneThenDiscardsTheOthers() {
        store.replace(java.util.Arrays.asList(
                TestData.itinerary("d1", 10_000_000L), TestData.itinerary("d2", 10_000_000L)));
        result.load("d2");

        result.onChooseClicked();
        assertTrue("chưa chạy xong thì chưa lưu", repo.saved.isEmpty());
        assertEquals("ghi DB ở luồng nền", 1, resultExec.io.pending());

        resultExec.io.runAll();
        resultExec.flushMain();

        assertEquals(1, repo.saved.size());
        assertEquals("d2", repo.saved.get(0).getId());
        assertTrue("các phương án còn lại bị bỏ", store.observe().getValue().isEmpty());
        assertEquals(Boolean.TRUE, result.getSaveEvent().getValue().getContentIfNotHandled());
    }

    @Test
    public void aFailedSaveKeepsTheDraftsAndReportsFailure() {
        repo.failSave = true;
        store.replace(java.util.Collections.singletonList(TestData.itinerary("d1", 10_000_000L)));
        result.load("d1");

        result.onChooseClicked();
        resultExec.io.runAll();
        resultExec.flushMain();

        assertTrue(repo.saved.isEmpty());
        assertEquals("còn nháp để bấm lại", 1, store.observe().getValue().size());
        assertEquals(Boolean.FALSE, result.getSaveEvent().getValue().getContentIfNotHandled());

        repo.failSave = false;     // bấm lại
        result.onChooseClicked();
        resultExec.io.runAll();
        resultExec.flushMain();
        assertEquals(1, repo.saved.size());
    }

    @Test
    public void tappingChooseTwiceSavesOnce() {
        store.replace(java.util.Collections.singletonList(TestData.itinerary("d1", 10_000_000L)));
        result.load("d1");
        result.onChooseClicked();
        result.onChooseClicked();
        assertEquals(1, resultExec.io.pending());
    }

    @Test
    public void aSavedItineraryIsNotADraftAndChooseDoesNothing() {
        result.load("it-1");
        repo.byId.get("it-1").setValue(TestData.itinerary("it-1", 10_000_000L));
        assertEquals(false, result.getUiState().getValue().isDraft);
        result.onChooseClicked();
        assertEquals(0, resultExec.io.pending());
        assertTrue(repo.saved.isEmpty());
    }

    // ------------------------------------------------------------------ lịch sử

    private static ItinerarySummary summary(String id) {
        LocalDate d = LocalDate.of(2026, 11, 10);
        return new ItinerarySummary(id, "t", Collections.<String>emptyList(), d, d, PlanSource.RULE, 0);
    }

    @Test
    public void historyMapsEmptyAndNonEmptyLists() {
        TestExecutors exec = new TestExecutors();
        HistoryViewModel history = new HistoryViewModel(repo, exec.executors);
        history.getItems().observeForever(v -> { });
        assertNull(history.getItems().getValue());
        repo.all.setValue(Collections.<ItinerarySummary>emptyList());
        assertEquals(HistoryUiState.Status.EMPTY, history.getItems().getValue().status);
        repo.all.setValue(java.util.Arrays.asList(summary("a"), summary("b")));
        assertEquals(HistoryUiState.Status.SUCCESS, history.getItems().getValue().status);
        assertEquals(2, history.getItems().getValue().items.size());
    }

    @Test
    public void deleteRunsOnTheBackgroundExecutorNotOnTheCallingThread() {
        TestExecutors exec = new TestExecutors();
        HistoryViewModel history = new HistoryViewModel(repo, exec.executors);
        history.onDelete("a");
        assertEquals("chưa chạy trên luồng gọi", 0, repo.deleted.size());
        assertEquals(1, exec.io.pending());
        exec.io.runAll();
        assertEquals("a", repo.deleted.get(0));
    }
}
