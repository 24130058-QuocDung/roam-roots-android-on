package com.roamroots.app.feature.passport.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import androidx.lifecycle.LiveData;

import com.roamroots.app.core.model.LocationSample;
import com.roamroots.app.core.model.PassportPlace;
import com.roamroots.app.core.time.TimeSource;
import com.roamroots.app.feature.passport.domain.model.Badge;
import com.roamroots.app.feature.passport.domain.model.CheckArrivalResult;
import com.roamroots.app.feature.passport.domain.model.IgnoreReason;
import com.roamroots.app.feature.passport.domain.model.PassportEntry;
import com.roamroots.app.feature.passport.domain.model.ResultType;
import com.roamroots.app.feature.passport.domain.model.StampResult;

import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

public class CheckArrivalUseCaseTest {

    /** Repository giả: ghi lại số lần gọi saveStamp và trả kết quả điều khiển được. */
    private static final class FakeRepository implements PassportRepository {
        int saveCalls;
        final List<String> savedPlaceIds = new ArrayList<>();
        StampResult nextResult = StampResult.stamped("stamp-1", Collections.<String>emptyList());
        int throwTimes;

        @Override public StampResult saveStamp(String placeId, double lat, double lng, float accuracy) {
            saveCalls++;
            if (throwTimes > 0) {
                throwTimes--;
                throw new IllegalStateException("DB lỗi");
            }
            savedPlaceIds.add(placeId);
            return nextResult;
        }
        @Override public void markRevealed(List<String> stampIds) {}
        @Override public LiveData<List<PassportPlace>> observePendingPlaces() { return null; }
        @Override public LiveData<List<PassportEntry>> observePassportEntries() { return null; }
        @Override public LiveData<Integer> observeUnrevealedCount() { return null; }
        @Override public LiveData<List<Badge>> observeUnlockedBadges() { return null; }
        @Override public LiveData<Map<String, String>> observeZoneNames() { return null; }
    }

    private FakeRepository repo;
    private CheckArrivalUseCase useCase;
    private PassportPlace place;
    /** Đồng hồ của mẫu: mỗi mẫu mới đến sau mẫu trước đủ lâu để được tính là một lần xác nhận riêng. */
    private long sampleTime;

    @Before public void setUp() {
        TimeSource clock = () -> TestData.NOW_MS;
        repo = new FakeRepository();
        useCase = new CheckArrivalUseCase(new CheckInPolicy(clock), repo);
        place = TestData.place("cho-ben-thanh", TestData.BASE_LAT, TestData.BASE_LNG);
        sampleTime = TestData.NOW_MS;
    }

    /** Mẫu hợp lệ cách điểm gốc offsetMeters mét về phía bắc, đến sau mẫu trước một khoảng đủ dài. */
    private LocationSample next(double offsetMeters) {
        sampleTime += CheckInPolicy.MIN_CONFIRM_GAP_MS + 1_000L;
        return new LocationSample(TestData.BASE_LAT + offsetMeters * TestData.DEG_PER_METER,
                TestData.BASE_LNG, 20f, false, sampleTime);
    }

    private List<PassportPlace> pending(PassportPlace... places) {
        return Arrays.asList(places);
    }

    @Test public void invalidSampleReturnsSingleIgnoredAndNeverSaves() {
        LocationSample mock = TestData.sample(20f, true, TestData.NOW_MS);
        List<CheckArrivalResult> results = useCase.execute(mock, pending(place));
        assertEquals(1, results.size());
        assertEquals(ResultType.IGNORED, results.get(0).getType());
        assertEquals(IgnoreReason.MOCK_LOCATION, results.get(0).getIgnoreReason());
        assertEquals(0, repo.saveCalls);
    }

    @Test public void farSampleIsNoMatch() {
        List<CheckArrivalResult> results = useCase.execute(next(500), pending(place));
        assertEquals(ResultType.NO_MATCH, results.get(0).getType());
        assertEquals("cho-ben-thanh", results.get(0).getPlaceId());
        assertEquals(0, repo.saveCalls);
    }

    @Test public void firstHitIsPendingSecondHitStamps() {
        CheckArrivalResult first = useCase.execute(next(50), pending(place)).get(0);
        assertEquals(ResultType.PENDING_CONFIRM, first.getType());
        assertEquals(0, repo.saveCalls);

        CheckArrivalResult second = useCase.execute(next(60), pending(place)).get(0);
        assertEquals(ResultType.STAMPED, second.getType());
        assertEquals(1, repo.saveCalls);
        assertEquals("stamp-1", second.getStampResult().getStampId());
    }

    @Test public void awayInBetweenResetsTheCounter() {
        useCase.execute(next(50), pending(place));                        // hit 1
        useCase.execute(next(500), pending(place));                       // xa: về 0
        CheckArrivalResult again = useCase.execute(next(50), pending(place)).get(0);
        assertEquals(ResultType.PENDING_CONFIRM, again.getType());                        // phải đếm lại từ đầu
        assertEquals(0, repo.saveCalls);
    }

    @Test public void radiusBoundaryInsideAndOutside() {
        assertEquals(ResultType.PENDING_CONFIRM,
                useCase.execute(next(190), pending(place)).get(0).getType());
        useCase.reset();
        assertEquals(ResultType.NO_MATCH,
                useCase.execute(next(215), pending(place)).get(0).getType());
    }

    @Test public void alreadyStampedFromRepositoryIsReported() {
        repo.nextResult = StampResult.alreadyStamped();
        useCase.execute(next(10), pending(place));
        CheckArrivalResult r = useCase.execute(next(10), pending(place)).get(0);
        assertEquals(ResultType.ALREADY_STAMPED, r.getType());
    }

    @Test public void stampedResultCarriesNewBadgeKeys() {
        repo.nextResult = StampResult.stamped("s9", Arrays.asList("first-stamp", "trung-tam-3"));
        useCase.execute(next(10), pending(place));
        CheckArrivalResult r = useCase.execute(next(10), pending(place)).get(0);
        assertEquals(Arrays.asList("first-stamp", "trung-tam-3"), r.getStampResult().getNewBadgeKeys());
    }

    @Test public void onlyTheNearestPlaceInRadiusIsStamped() {
        // Mẫu cách "place" 30 m nhưng cách "other" 70 m: chỉ "place" được đóng dấu.
        PassportPlace other = TestData.place("nha-tho", TestData.BASE_LAT + 100 * TestData.DEG_PER_METER, TestData.BASE_LNG);
        useCase.execute(next(30), pending(place, other));
        List<CheckArrivalResult> results = useCase.execute(next(30), pending(place, other));
        assertEquals(ResultType.STAMPED, results.get(0).getType());
        assertEquals(ResultType.NO_MATCH, results.get(1).getType());
        assertEquals(Arrays.asList("cho-ben-thanh"), repo.savedPlaceIds);
    }

    @Test public void sameSampleDeliveredTwiceCountsOnce() {
        LocationSample s = next(10);
        useCase.execute(s, pending(place));
        CheckArrivalResult again = useCase.execute(s, pending(place)).get(0);   // LiveData phát lại cùng mẫu
        assertEquals(ResultType.PENDING_CONFIRM, again.getType());
        assertEquals(0, repo.saveCalls);
    }

    @Test public void samplesTooCloseInTimeCountOnce() {
        LocationSample first = next(10);
        LocationSample tooSoon = new LocationSample(first.getLatitude(), first.getLongitude(), 20f, false,
                first.getElapsedRealtimeMillis() + CheckInPolicy.MIN_CONFIRM_GAP_MS - 1);
        useCase.execute(first, pending(place));
        assertEquals(ResultType.PENDING_CONFIRM, useCase.execute(tooSoon, pending(place)).get(0).getType());
        assertEquals(0, repo.saveCalls);
        // Mẫu đủ xa về thời gian thì mới tính lần xác nhận thứ hai.
        assertEquals(ResultType.STAMPED, useCase.execute(next(10), pending(place)).get(0).getType());
    }

    @Test public void stationaryUserGetsStampedWithoutMoving() {
        useCase.execute(next(0), pending(place));
        assertEquals(ResultType.STAMPED, useCase.execute(next(0), pending(place)).get(0).getType());
    }

    @Test public void retainHitsDropsCountersOfPlacesNoLongerPending() {
        useCase.execute(next(50), pending(place));                        // hit 1
        useCase.retainHits(new HashSet<String>());                                        // điểm không còn chờ
        CheckArrivalResult r = useCase.execute(next(50), pending(place)).get(0);
        assertEquals(ResultType.PENDING_CONFIRM, r.getType());
    }

    @Test public void retainHitsKeepsCountersOfStillPendingPlaces() {
        useCase.execute(next(50), pending(place));                        // hit 1
        useCase.retainHits(new HashSet<>(Arrays.asList("cho-ben-thanh")));
        CheckArrivalResult r = useCase.execute(next(50), pending(place)).get(0);
        assertEquals(ResultType.STAMPED, r.getType());
    }

    @Test public void repositoryFailureKeepsCounterSoNextSampleRetries() {
        useCase.execute(next(50), pending(place));                        // hit 1
        repo.throwTimes = 1;
        try {
            useCase.execute(next(50), pending(place));                    // hit 2: saveStamp lỗi
            fail("Phải ném lỗi từ repository");
        } catch (IllegalStateException expected) {
            // đúng như mong đợi
        }
        CheckArrivalResult retry = useCase.execute(next(50), pending(place)).get(0);
        assertEquals(ResultType.STAMPED, retry.getType());
        assertEquals(2, repo.saveCalls);
    }

    @Test public void stampedPlaceStartsFromZeroIfItShowsUpAgain() {
        useCase.execute(next(50), pending(place));
        useCase.execute(next(50), pending(place));                        // STAMPED, bộ đếm xóa
        CheckArrivalResult r = useCase.execute(next(50), pending(place)).get(0);
        assertEquals(ResultType.PENDING_CONFIRM, r.getType());
        assertTrue(repo.saveCalls == 1);
    }

    @Test public void emptyPendingListGivesEmptyResults() {
        assertTrue(useCase.execute(next(50), Collections.<PassportPlace>emptyList()).isEmpty());
    }
}
