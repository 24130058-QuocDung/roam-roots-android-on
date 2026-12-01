package com.roamroots.app.catalog.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.SharedPreferences;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.room.RoomDatabase;

import org.junit.Test;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class CatalogSyncTest {

    // ---- DAO giả trong bộ nhớ ----
    static class FakePlaceDao implements PlaceDao {
        final Map<String, PlaceEntity> rows = new LinkedHashMap<>();
        final List<Integer> deactivateChunks = new ArrayList<>();

        @Override public List<PlaceEntity> findAllActive() {
            List<PlaceEntity> out = new ArrayList<>();
            for (PlaceEntity e : rows.values()) if (e.isActive) out.add(e);
            return out;
        }
        @Override public List<PlaceEntity> findActiveInZones(List<String> zoneIds) {
            List<PlaceEntity> out = new ArrayList<>();
            for (PlaceEntity e : rows.values()) if (e.isActive && zoneIds.contains(e.zoneId)) out.add(e);
            return out;
        }
        @Override public PlaceEntity findById(String id) { return rows.get(id); }
        @Override public void upsertAll(List<PlaceEntity> places) { for (PlaceEntity e : places) rows.put(e.id, e); }
        @Override public List<String> activeIdsByOrigin(String origin) {
            List<String> out = new ArrayList<>();
            for (PlaceEntity e : rows.values()) if (e.isActive && origin.equals(e.origin)) out.add(e.id);
            return out;
        }
        @Override public void deactivate(List<String> ids, long now) {
            deactivateChunks.add(ids.size());
            for (String id : ids) { rows.get(id).isActive = false; rows.get(id).updatedAt = now; }
        }
        @Override public int count() { return rows.size(); }
        @Override public LiveData<List<PlaceEntity>> observeActive() { return new MutableLiveData<>(findAllActive()); }
    }

    static class FakeInterestDao implements InterestDao {
        final Map<String, InterestEntity> rows = new LinkedHashMap<>();
        @Override public LiveData<List<InterestEntity>> observeAll() { return new MutableLiveData<>(new ArrayList<>(rows.values())); }
        @Override public List<InterestEntity> getAll() { return new ArrayList<>(rows.values()); }
        @Override public void upsertAll(List<InterestEntity> interests) { for (InterestEntity e : interests) rows.put(e.id, e); }
    }

    static class FakePrefs implements SharedPreferences {
        final Map<String, Integer> map = new HashMap<>();
        @Override public int getInt(String key, int def) { return map.containsKey(key) ? map.get(key) : def; }
        @Override public Editor edit() {
            return new Editor() {
                @Override public Editor putInt(String k, int v) { map.put(k, v); return this; }
                @Override public void apply() { }
                @Override public Editor putString(String key, String value) { return this; }
                @Override public Editor putStringSet(String key, java.util.Set<String> values) { return this; }
                @Override public Editor putLong(String key, long value) { return this; }
                @Override public Editor putFloat(String key, float value) { return this; }
                @Override public Editor putBoolean(String key, boolean value) { return this; }
                @Override public Editor remove(String key) { return this; }
                @Override public Editor clear() { return this; }
                @Override public boolean commit() { return true; }
            };
        }
        @Override public Map<String, ?> getAll() { return map; }
        @Override public String getString(String key, String defValue) { return defValue; }
        @Override public java.util.Set<String> getStringSet(String key, java.util.Set<String> defValues) { return defValues; }
        @Override public long getLong(String key, long defValue) { return defValue; }
        @Override public float getFloat(String key, float defValue) { return defValue; }
        @Override public boolean getBoolean(String key, boolean defValue) { return defValue; }
        @Override public boolean contains(String key) { return map.containsKey(key); }
        @Override public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener) { }
        @Override public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener) { }
    }

    static class MemorySource implements CatalogSource {
        final String id;
        CatalogSnapshot snapshot = new CatalogSnapshot();
        IOException failWith;
        MemorySource(String id) { this.id = id; }
        @Override public String id() { return id; }
        @Override public CatalogSnapshot load() throws IOException {
            if (failWith != null) throw failWith;
            return snapshot;
        }
    }

    static class FakeRoomDatabase extends RoomDatabase {
        @Override protected androidx.sqlite.db.SupportSQLiteOpenHelper createOpenHelper(androidx.room.DatabaseConfiguration config) { return null; }
        @Override protected androidx.room.InvalidationTracker createInvalidationTracker() { return null; }
        @Override public void clearAllTables() { }
        @Override public void runInTransaction(Runnable body) { body.run(); }
        @Override public <V> V runInTransaction(java.util.concurrent.Callable<V> body) {
            try { return body.call(); } catch (Exception e) { throw new RuntimeException(e); }
        }
    }

    private final FakePlaceDao placeDao = new FakePlaceDao();
    private final FakeInterestDao interestDao = new FakeInterestDao();
    private final FakePrefs prefs = new FakePrefs();
    private final CatalogSync sync = new CatalogSync(new FakeRoomDatabase(), placeDao, interestDao, prefs,
            Clock.fixed(Instant.parse("2026-11-03T00:00:00Z"), ZoneOffset.UTC));

    private static CatalogSnapshot snapshot(int version, String... ids) {
        CatalogSnapshot s = new CatalogSnapshot();
        s.version = version;
        for (String id : ids) s.places.add(PlaceMapperTest.record(id));
        return s;
    }

    @Test
    public void firstSyncInsertsEverythingAndRecordsTheVersion() throws Exception {
        MemorySource src = new MemorySource("seed");
        src.snapshot = snapshot(1, "a", "b", "c");
        CatalogSnapshot.InterestRecord ir = new CatalogSnapshot.InterestRecord();
        ir.id = "history"; ir.label = "Lịch sử";
        src.snapshot.interests.add(ir);

        CatalogSync.Result r = sync.sync(src);
        assertTrue(r.applied);
        assertEquals(3, r.upserted);
        assertEquals(3, placeDao.count());
        assertEquals(1, interestDao.rows.size());
        assertEquals(1, prefs.getInt("catalog_version_seed", 0));
    }

    @Test
    public void sameVersionIsSkippedSoRunningOnEveryLaunchIsCheap() throws Exception {
        MemorySource src = new MemorySource("seed");
        src.snapshot = snapshot(1, "a");
        assertTrue(sync.sync(src).applied);
        // đổi nội dung nhưng quên tăng version: phải bị bỏ qua
        src.snapshot.places.get(0).name = "Tên mới";
        assertFalse(sync.sync(src).applied);
        assertEquals("Chợ Bến Thành", placeDao.rows.get("a").name);
    }

    @Test
    public void emptyPlacesTableIsReseededEvenIfVersionWasRecorded() throws Exception {
        MemorySource src = new MemorySource("seed");
        src.snapshot = snapshot(1, "a", "b");
        sync.sync(src);
        placeDao.rows.clear();                       // DB bị tạo lại nhưng SharedPreferences vẫn nhớ version 1
        sync.sync(src);
        assertEquals(2, placeDao.count());
    }

    @Test
    public void newerVersionUpdatesExistingPlacesById() throws Exception {
        MemorySource src = new MemorySource("seed");
        src.snapshot = snapshot(1, "a");
        sync.sync(src);
        src.snapshot = snapshot(2, "a");
        src.snapshot.places.get(0).name = "Tên mới";
        src.snapshot.places.get(0).latitude = 10.80;
        CatalogSync.Result r = sync.sync(src);
        assertTrue(r.applied);
        assertEquals(1, placeDao.count());
        assertEquals("Tên mới", placeDao.rows.get("a").name);
        assertEquals(10.80, placeDao.rows.get("a").latitude, 1e-9);
        assertEquals("ten moi", placeDao.rows.get("a").nameNoAccent);
    }

    @Test
    public void placesMissingFromTheNewSnapshotAreSoftDeletedNotRemoved() throws Exception {
        MemorySource src = new MemorySource("seed");
        src.snapshot = snapshot(1, "a", "b");
        sync.sync(src);
        src.snapshot = snapshot(2, "a");
        CatalogSync.Result r = sync.sync(src);
        assertEquals(1, r.deactivated);
        assertNotNull("không xóa cứng", placeDao.rows.get("b"));
        assertFalse(placeDao.rows.get("b").isActive);
        assertTrue(placeDao.rows.get("a").isActive);
    }

    @Test
    public void aPlaceThatReturnsIsReactivated() throws Exception {
        MemorySource src = new MemorySource("seed");
        src.snapshot = snapshot(1, "a", "b");
        sync.sync(src);
        src.snapshot = snapshot(2, "a");
        sync.sync(src);
        src.snapshot = snapshot(3, "a", "b");
        sync.sync(src);
        assertTrue(placeDao.rows.get("b").isActive);
    }

    @Test
    public void aSourceOnlyDeactivatesItsOwnPlaces() throws Exception {
        MemorySource seed = new MemorySource("seed");
        seed.snapshot = snapshot(1, "a");
        sync.sync(seed);
        MemorySource remote = new MemorySource("remote");
        remote.snapshot = snapshot(1, "r1");
        sync.sync(remote);
        // nguồn remote cập nhật mà không còn r1: a của seed không được đụng tới
        remote.snapshot = snapshot(2, "r2");
        sync.sync(remote);
        assertTrue(placeDao.rows.get("a").isActive);
        assertFalse(placeDao.rows.get("r1").isActive);
        assertTrue(placeDao.rows.get("r2").isActive);
    }

    @Test
    public void invalidAndDuplicateRecordsAreSkippedWithoutFailingTheSync() throws Exception {
        MemorySource src = new MemorySource("seed");
        src.snapshot = snapshot(1, "ok", "ok");
        CatalogSnapshot.PlaceRecord bad = PlaceMapperTest.record("bad");
        bad.latitude = 0; bad.longitude = 0;
        src.snapshot.places.add(bad);
        CatalogSync.Result r = sync.sync(src);
        assertEquals(1, r.upserted);
        assertEquals(1, r.skippedInvalid);
        assertEquals(1, placeDao.count());
    }

    @Test
    public void inactiveRecordIsStoredInactive() throws Exception {
        MemorySource src = new MemorySource("seed");
        src.snapshot = snapshot(1, "a");
        src.snapshot.places.get(0).active = false;
        sync.sync(src);
        assertFalse(placeDao.rows.get("a").isActive);
    }

    @Test
    public void failedLoadPropagatesAndDoesNotRecordTheVersion() {
        MemorySource src = new MemorySource("seed");
        src.failWith = new IOException("hỏng file");
        try {
            sync.sync(src);
            org.junit.Assert.fail("phải ném IOException");
        } catch (IOException expected) {
            assertEquals(0, prefs.getInt("catalog_version_seed", 0));
            assertEquals(0, placeDao.count());
        }
    }

    @Test
    public void largeDeactivationIsSplitIntoChunksUnderTheSqliteLimit() throws Exception {
        MemorySource src = new MemorySource("seed");
        String[] ids = new String[1200];
        for (int i = 0; i < ids.length; i++) ids[i] = "p" + i;
        src.snapshot = snapshot(1, ids);
        sync.sync(src);
        src.snapshot = snapshot(2, "p0");
        CatalogSync.Result r = sync.sync(src);
        assertEquals(1199, r.deactivated);
        for (int size : placeDao.deactivateChunks) assertTrue(size <= 500);
        assertEquals(3, placeDao.deactivateChunks.size());
    }
}
