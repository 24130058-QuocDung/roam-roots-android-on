package com.roamroots.app.catalog.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.roamroots.app.catalog.domain.CandidatePolicy;
import com.roamroots.app.catalog.domain.Interest;
import com.roamroots.app.catalog.domain.Place;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class RoomPlaceRepositoryTest {
    private final CatalogSyncTest.FakePlaceDao dao = new CatalogSyncTest.FakePlaceDao();
    private final RoomPlaceRepository repo = new RoomPlaceRepository(dao, new CandidatePolicy());

    private void add(String id, String zone, String category, boolean active) {
        PlaceEntity e = new PlaceEntity();
        e.id = id; e.name = id; e.zoneId = zone; e.category = category; e.tags = "";
        e.isActive = active; e.latitude = 10; e.longitude = 106;
        dao.rows.put(id, e);
    }

    private static boolean has(List<Place> l, String id) {
        for (Place p : l) if (p.getId().equals(id)) return true;
        return false;
    }

    @Test
    public void emptyZoneListMeansWholeCity() {
        add("a", "z1", "heritage", true);
        add("b", "z2", "heritage", true);
        List<Place> out = repo.getCandidates(Collections.<String>emptyList(), Collections.<Interest>emptySet());
        assertEquals(2, out.size());
    }

    @Test
    public void zoneFilterApplies() {
        add("a", "z1", "heritage", true);
        add("b", "z2", "heritage", true);
        List<Place> out = repo.getCandidates(Arrays.asList("z1"), Collections.<Interest>emptySet());
        assertTrue(has(out, "a"));
        assertFalse(has(out, "b"));
    }

    @Test
    public void inactiveAndLodgingAreNeverCandidates() {
        add("closed", "z1", "heritage", false);
        add("hotel", "z1", "stay", true);
        add("ok", "z1", "heritage", true);
        List<Place> out = repo.getCandidates(Collections.<String>emptyList(), Collections.<Interest>emptySet());
        assertEquals(1, out.size());
        assertEquals("ok", out.get(0).getId());
    }

    @Test
    public void interestsFilterButFoodStays() {
        add("h", "z1", "heritage", true);
        add("c", "z1", "checkin", true);
        add("f", "z1", "food", true);
        Set<Interest> history = new HashSet<>();
        history.add(new Interest("history", "Lịch sử", Collections.singleton("heritage")));
        List<Place> out = repo.getCandidates(Collections.<String>emptyList(), history);
        assertTrue(has(out, "h"));
        assertTrue(has(out, "f"));
        assertFalse(has(out, "c"));
    }

    @Test
    public void editingTheCatalogChangesTheCandidatesImmediately() {
        add("a", "z1", "heritage", true);
        assertEquals(1, repo.getCandidates(Collections.<String>emptyList(), Collections.<Interest>emptySet()).size());
        dao.rows.get("a").isActive = false;      // quản trị viên ẩn địa điểm
        assertEquals(0, repo.getCandidates(Collections.<String>emptyList(), Collections.<Interest>emptySet()).size());
        add("new", "z1", "heritage", true);      // và thêm địa điểm mới
        assertEquals("new", repo.getCandidates(Collections.<String>emptyList(),
                Collections.<Interest>emptySet()).get(0).getId());
    }
}
