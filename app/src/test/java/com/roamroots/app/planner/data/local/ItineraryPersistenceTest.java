package com.roamroots.app.planner.data.local;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import org.junit.Rule;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.roamroots.app.catalog.data.PlaceEntity;
import com.roamroots.app.catalog.domain.Place;
import com.roamroots.app.planner.domain.model.DailySchedule;
import com.roamroots.app.planner.domain.model.Itinerary;
import com.roamroots.app.planner.domain.model.ItinerarySummary;
import com.roamroots.app.planner.domain.model.Leg;
import com.roamroots.app.planner.domain.model.PlanSource;
import com.roamroots.app.planner.domain.model.ScheduleItem;
import com.roamroots.app.planner.domain.model.StorageException;
import com.roamroots.app.planner.domain.model.TravelStyle;
import com.roamroots.app.testutil.TestData;

import org.junit.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ItineraryPersistenceTest {
    /** Cho phép LiveData chạy trên luồng của JUnit (thư viện androidx.arch.core:core-testing). */
    @Rule public InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

    private final ItineraryMapper mapper = new ItineraryMapper();

    private static PlaceEntity entityOf(Place p) {
        PlaceEntity e = new PlaceEntity();
        e.id = p.getId(); e.name = p.getName(); e.zoneId = p.getZoneId(); e.category = p.getCategory();
        e.tags = ""; e.latitude = p.getLatitude(); e.longitude = p.getLongitude(); e.rating = p.getRating();
        e.priceLevel = p.getPriceLevel(); e.entryFee = p.getEntryFee(); e.visitMinutes = p.getVisitMinutes();
        e.imageUrl = ""; e.isActive = true;
        return e;
    }

    /** Mô phỏng truy vấn JOIN: các mục kèm địa điểm, sắp theo ngày rồi thứ tự. */
    private List<ScheduleItemWithPlace> rows(Itinerary it) {
        Map<String, Place> byId = new HashMap<>();
        for (Place p : it.getAllPlaces()) byId.put(p.getId(), p);
        List<ScheduleItemWithPlace> out = new ArrayList<>();
        for (ScheduleItemEntity e : mapper.toItemEntities(it)) {
            ScheduleItemWithPlace r = new ScheduleItemWithPlace();
            r.item = e;
            r.place = entityOf(byId.get(e.placeId));
            out.add(r);
        }
        return out;
    }

    @Test
    public void roundTripKeepsEverything() {
        Itinerary original = TestData.itinerary("it-1", 6_000_000L);
        Itinerary back = mapper.toDomain(mapper.toEntity(original), rows(original));

        assertEquals(original.getId(), back.getId());
        assertEquals(original.getTitle(), back.getTitle());
        assertEquals(original.getStartDate(), back.getStartDate());
        assertEquals(original.getEndDate(), back.getEndDate());
        assertEquals(original.getTotalDays(), back.getTotalDays());
        assertEquals(original.getTravelers(), back.getTravelers());
        assertEquals(original.getTotalBudget(), back.getTotalBudget());
        assertEquals(original.hasLodging(), back.hasLodging());
        assertEquals(original.getStyle(), back.getStyle());
        assertEquals(original.getSource(), back.getSource());
        assertEquals(original.getCreatedAt(), back.getCreatedAt());
        assertEquals(original.getZoneIds(), back.getZoneIds());
        assertEquals(original.getDays().size(), back.getDays().size());

        for (int d = 0; d < original.getDays().size(); d++) {
            List<ScheduleItem> a = original.getDays().get(d).getItems();
            List<ScheduleItem> b = back.getDays().get(d).getItems();
            assertEquals(a.size(), b.size());
            for (int i = 0; i < a.size(); i++) {
                assertEquals(a.get(i).getPlace().getId(), b.get(i).getPlace().getId());
                assertEquals(a.get(i).getOrderInDay(), b.get(i).getOrderInDay());
                assertEquals(a.get(i).getTimeSlot(), b.get(i).getTimeSlot());
                assertEquals(a.get(i).getArrivalMinutes(), b.get(i).getArrivalMinutes());
                Leg la = a.get(i).getLegFromPrevious();
                Leg lb = b.get(i).getLegFromPrevious();
                if (la == null) {
                    assertNull(lb);
                } else {
                    assertNotNull(lb);
                    assertEquals(la.getDistanceMeters(), lb.getDistanceMeters(), 1e-9);
                    assertEquals(la.getDurationMin(), lb.getDurationMin());
                    assertEquals(la.getCost(), lb.getCost(), 1e-9);
                    assertEquals(la.getMode(), lb.getMode());
                    assertEquals("chặng nối đúng điểm trước", a.get(i - 1).getPlace().getId(), lb.getFromPlaceId());
                    assertEquals(a.get(i).getPlace().getId(), lb.getToPlaceId());
                }
            }
        }
    }

    @Test
    public void firstItemOfEachDayHasNoLegAndCarriesNullColumns() {
        Itinerary it = TestData.itinerary("it-1", 1L);
        int nullLegs = 0;
        for (ScheduleItemEntity e : mapper.toItemEntities(it)) {
            if (e.orderInDay == 1) {
                assertNull(e.legMode);
                assertNull(e.legDistanceM);
                nullLegs++;
            } else {
                assertNotNull(e.legMode);
            }
        }
        assertEquals(it.getDays().size(), nullLegs);
    }

    @Test
    public void timeSlotIsStoredAsOrderedNumber() {
        for (ScheduleItemEntity e : mapper.toItemEntities(TestData.itinerary("x", 1))) {
            assertTrue(e.timeSlot >= 0 && e.timeSlot <= 3);
        }
    }

    @Test
    public void datesAreStoredAsEpochDays() {
        ItineraryEntity e = mapper.toEntity(TestData.itinerary("x", 1));
        assertEquals(java.time.LocalDate.of(2026, 11, 10).toEpochDay(), e.startEpochDay);
        assertEquals(e.startEpochDay + 1, e.endEpochDay);
    }

    @Test
    public void unknownStyleAndSourceFallBackInsteadOfCrashing() {
        Itinerary it = TestData.itinerary("x", 1);
        ItineraryEntity e = mapper.toEntity(it);
        e.style = "KIEU_MOI_CUA_BAN_SAU";
        e.source = null;
        Itinerary back = mapper.toDomain(e, rows(it));
        assertEquals(TravelStyle.CAN_BANG, back.getStyle());
        assertEquals(PlanSource.RULE, back.getSource());
    }

    @Test
    public void rowsWhosePlaceIsGoneAreDroppedNotFatal() {
        Itinerary it = TestData.itinerary("x", 1);
        List<ScheduleItemWithPlace> rs = rows(it);
        int before = rs.size();
        rs.get(0).place = null;
        Itinerary back = mapper.toDomain(mapper.toEntity(it), rs);
        int after = 0;
        for (DailySchedule d : back.getDays()) after += d.getItems().size();
        assertEquals(before - 1, after);
    }

    @Test
    public void summaryCarriesTheHeaderOnly() {
        ItinerarySummary s = mapper.toSummary(mapper.toEntity(TestData.itinerary("x", 1)));
        assertEquals("x", s.getId());
        assertEquals(2, s.getDays());
        assertEquals(PlanSource.RULE, s.getSource());
        assertEquals(2, s.getZoneIds().size());
    }

    // ------------------------------------------------------------------ repository với DAO giả

    static class FakeItineraryDao extends ItineraryDao {
        final Map<String, MutableLiveData<ItineraryEntity>> heads = new HashMap<>();
        final Map<String, MutableLiveData<List<ScheduleItemWithPlace>>> items = new HashMap<>();
        final MutableLiveData<List<ItineraryEntity>> all = new MutableLiveData<>();
        final List<String> deleted = new ArrayList<>();
        boolean failInsert;
        /** userId mà Repository truyền xuống ở lần gọi gần nhất, để kiểm tra dữ liệu luôn theo tài khoản. */
        int lastQueryUserId = -999;
        ItineraryEntity insertedHead;
        List<ScheduleItemEntity> insertedItems;

        @Override protected void insertItinerary(ItineraryEntity i) {
            if (failInsert) throw new RuntimeException("SQLite: disk full");
            insertedHead = i;
        }
        @Override protected void insertItems(List<ScheduleItemEntity> list) { insertedItems = list; }
        @Override public LiveData<ItineraryEntity> observeItinerary(String id, int userId) {
            lastQueryUserId = userId;
            if (!heads.containsKey(id)) heads.put(id, new MutableLiveData<ItineraryEntity>());
            return heads.get(id);
        }
        @Override public LiveData<List<ScheduleItemWithPlace>> observeItems(String id) {
            if (!items.containsKey(id)) items.put(id, new MutableLiveData<List<ScheduleItemWithPlace>>());
            return items.get(id);
        }
        @Override public LiveData<List<ItineraryEntity>> observeAll(int userId) {
            lastQueryUserId = userId;
            return all;
        }
        @Override public LiveData<Integer> observeItineraryCount(int userId) { return new MutableLiveData<>(0); }
        @Override public void deleteById(String id, int userId) {
            lastQueryUserId = userId;
            deleted.add(id);
        }
    }

    private final FakeItineraryDao dao = new FakeItineraryDao();
    /** Tài khoản đang đăng nhập giả lập; -1 nghĩa là chưa đăng nhập. */
    private int currentUser = 42;
    private final ItineraryRepositoryImpl repo = new ItineraryRepositoryImpl(dao, mapper, () -> currentUser);

    @Test
    public void saveWritesHeaderAndItems() {
        Itinerary it = TestData.itinerary("it-1", 1L);
        assertEquals("it-1", repo.save(it));
        assertEquals("it-1", dao.insertedHead.id);
        int expected = 0;
        for (DailySchedule d : it.getDays()) expected += d.getItems().size();
        assertEquals(expected, dao.insertedItems.size());
    }

    @Test
    public void saveStampsTheCurrentUserOnTheItinerary() {
        repo.save(TestData.itinerary("it-1", 1L));
        assertEquals(42, dao.insertedHead.userId);
    }

    @Test
    public void saveWithoutLoginIsRejectedAndWritesNothing() {
        currentUser = -1;
        try {
            repo.save(TestData.itinerary("it-1", 1L));
            org.junit.Assert.fail("chưa đăng nhập thì không được lưu");
        } catch (StorageException expected) {
            assertTrue(expected.getCause() instanceof IllegalStateException);
        }
        assertNull("không được ghi dòng nào", dao.insertedHead);
    }

    @Test
    public void readsAndDeletesAreScopedToTheCurrentUser() {
        repo.observe("it-1");
        assertEquals(42, dao.lastQueryUserId);
        currentUser = 7;
        repo.observeAll();
        assertEquals(7, dao.lastQueryUserId);
        currentUser = 9;
        repo.delete("it-1");
        assertEquals(9, dao.lastQueryUserId);
    }

    @Test
    public void saveFailureBecomesStorageException() {
        dao.failInsert = true;
        try {
            repo.save(TestData.itinerary("it-1", 1L));
            org.junit.Assert.fail("phải ném StorageException");
        } catch (StorageException expected) {
            assertNotNull(expected.getCause());
        }
    }

    @Test
    public void observeEmitsNothingUntilBothSourcesHaveLoaded() {
        final List<Itinerary> seen = new ArrayList<>();
        final boolean[] gotNull = {false};
        Itinerary it = TestData.itinerary("it-1", 1L);
        repo.observe("it-1").observeForever(new androidx.lifecycle.Observer<Itinerary>() {
            @Override public void onChanged(Itinerary i) { if (i == null) gotNull[0] = true; else seen.add(i); }
        });
        dao.heads.get("it-1").setValue(mapper.toEntity(it));
        assertTrue("mới có phần đầu: chưa phát", seen.isEmpty() && !gotNull[0]);
        dao.items.get("it-1").setValue(rows(it));
        assertEquals(1, seen.size());
        assertEquals("it-1", seen.get(0).getId());
    }

    @Test
    public void observeEmitsNullWhenTheItineraryDoesNotExist() {
        final boolean[] gotNull = {false};
        repo.observe("khong-co").observeForever(new androidx.lifecycle.Observer<Itinerary>() {
            @Override public void onChanged(Itinerary i) { if (i == null) gotNull[0] = true; }
        });
        dao.heads.get("khong-co").setValue(null);
        dao.items.get("khong-co").setValue(new ArrayList<ScheduleItemWithPlace>());
        assertTrue("Room phát null khi không có dòng, giao diện cần 'không tìm thấy'", gotNull[0]);
    }

    @Test
    public void observeReEmitsWhenTheCatalogChanges() {
        final List<Itinerary> seen = new ArrayList<>();
        Itinerary it = TestData.itinerary("it-1", 1L);
        repo.observe("it-1").observeForever(new androidx.lifecycle.Observer<Itinerary>() {
            @Override public void onChanged(Itinerary i) { if (i != null) seen.add(i); }
        });
        dao.heads.get("it-1").setValue(mapper.toEntity(it));
        List<ScheduleItemWithPlace> rs = rows(it);
        dao.items.get("it-1").setValue(rs);
        rs.get(0).place.name = "Tên đã sửa trong danh mục";
        dao.items.get("it-1").setValue(rs);   // Room phát lại khi bảng places đổi
        assertEquals(2, seen.size());
        assertEquals("Tên đã sửa trong danh mục", seen.get(1).getDays().get(0).getItems().get(0).getPlace().getName());
    }

    @Test
    public void observeAllMapsToSummariesAndDeleteDelegates() {
        final List<List<ItinerarySummary>> seen = new ArrayList<>();
        repo.observeAll().observeForever(new androidx.lifecycle.Observer<List<ItinerarySummary>>() {
            @Override public void onChanged(List<ItinerarySummary> l) { seen.add(l); }
        });
        List<ItineraryEntity> list = new ArrayList<>();
        list.add(mapper.toEntity(TestData.itinerary("a", 1)));
        list.add(mapper.toEntity(TestData.itinerary("b", 1)));
        dao.all.setValue(list);
        assertEquals(2, seen.get(0).size());
        assertEquals("a", seen.get(0).get(0).getId());
        repo.delete("a");
        assertEquals("a", dao.deleted.get(0));
    }
}
