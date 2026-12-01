package com.roamroots.app.feature.passport.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.roamroots.app.core.model.PassportPlace;
import com.roamroots.app.feature.passport.domain.BadgeCatalog;
import com.roamroots.app.feature.passport.domain.model.Badge;
import com.roamroots.app.feature.passport.domain.model.PassportEntry;
import com.roamroots.app.feature.passport.domain.model.Stamp;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class PassportUiStateFactoryTest {
    private final BadgeCatalog catalog = new BadgeCatalog();

    private static PassportPlace place(String id, String zone) {
        return new PassportPlace(id, "Tên " + id, id, zone, "heritage", Collections.<String>emptySet(),
                10.77, 106.70, 4f, 1, 0L, 30, "img_" + id, true, true);
    }

    private static PassportEntry unstamped(String id, String zone) {
        return new PassportEntry(place(id, zone), null);
    }

    private static PassportEntry stamped(String id, String zone, boolean revealed) {
        Stamp s = new Stamp("s-" + id, id, 1_700_000_000_000L, 10.77, 106.70, 20f, revealed);
        return new PassportEntry(place(id, zone), s);
    }

    private static Map<String, String> zones() {
        Map<String, String> z = new HashMap<>();
        z.put("trung-tam", "Khu trung tâm");
        z.put("cho-lon", "Chợ Lớn");
        return z;
    }

    @Test public void emptyEntriesGiveNoPages() {
        PassportUiState state = PassportUiStateFactory.create(Collections.<PassportEntry>emptyList(), zones(),
                Collections.<Badge>emptyList(), catalog.all());
        assertTrue(state.getPages().isEmpty());
        assertFalse(state.hasUnrevealed());
        assertEquals(0, state.getStartPageIndex());
    }

    @Test public void pagesHoldSixStampsAndZonesNeverShareAPage() {
        List<PassportEntry> entries = new ArrayList<>();
        for (int i = 1; i <= 7; i++) entries.add(unstamped("a" + i, "trung-tam"));
        entries.add(unstamped("b1", "cho-lon"));
        PassportUiState state = PassportUiStateFactory.create(entries, zones(),
                Collections.<Badge>emptyList(), catalog.all());
        assertEquals(3, state.getPages().size());
        assertEquals(6, state.getPages().get(0).size());
        assertEquals(1, state.getPages().get(1).size());
        assertEquals("Khu trung tâm", state.getPages().get(1).get(0).getZoneName());
        assertEquals("Chợ Lớn", state.getPages().get(2).get(0).getZoneName());
    }

    @Test public void unstampedModelIsNotStampedAndHasNoDate() {
        PassportUiState state = PassportUiStateFactory.create(
                Collections.singletonList(unstamped("a1", "trung-tam")), zones(),
                Collections.<Badge>emptyList(), catalog.all());
        StampUiModel m = state.getPages().get(0).get(0);
        assertFalse(m.isStamped());
        assertEquals("", m.getStampedAtText());
        assertNull(m.getStampId());
        assertFalse(m.isUnrevealedStamp());
    }

    @Test public void unknownZoneFallsBackToZoneId() {
        PassportUiState state = PassportUiStateFactory.create(
                Collections.singletonList(unstamped("x1", "khu-la")), zones(),
                Collections.<Badge>emptyList(), catalog.all());
        assertEquals("khu-la", state.getPages().get(0).get(0).getZoneName());
    }

    @Test public void startPageIsFirstPageWithAnUnrevealedStamp() {
        List<PassportEntry> entries = new ArrayList<>();
        for (int i = 1; i <= 6; i++) entries.add(stamped("a" + i, "trung-tam", true));   // trang 0 đã xem hết
        entries.add(stamped("a7", "trung-tam", false));                                  // trang 1 có dấu mới
        PassportUiState state = PassportUiStateFactory.create(entries, zones(),
                Collections.<Badge>emptyList(), catalog.all());
        assertTrue(state.hasUnrevealed());
        assertEquals(1, state.getStartPageIndex());
        assertEquals(1, state.unrevealedStamps().size());
        assertEquals("a7", state.unrevealedStamps().get(0).getPlaceId());
    }

    @Test public void revealedStampsDoNotCarryNewBadge() {
        List<Badge> badges = Collections.singletonList(new Badge("first-stamp", 5L, "s-a1"));
        PassportUiState state = PassportUiStateFactory.create(
                Collections.singletonList(stamped("a1", "trung-tam", true)), zones(), badges, catalog.all());
        assertNull(state.getPages().get(0).get(0).getNewBadgeKey());
    }

    @Test public void unrevealedStampCarriesItsBadgeNames() {
        List<Badge> badges = new ArrayList<>();
        badges.add(new Badge("first-stamp", 5L, "s-a1"));
        badges.add(new Badge("trung-tam-3", 5L, "s-a1"));
        PassportUiState state = PassportUiStateFactory.create(
                Collections.singletonList(stamped("a1", "trung-tam", false)), zones(), badges, catalog.all());
        StampUiModel m = state.getPages().get(0).get(0);
        assertEquals("first-stamp", m.getNewBadgeKey());
        assertEquals("Dấu chân đầu tiên, Khám phá trung tâm", m.getNewBadgeName());
    }

    @Test public void identicalInputGivesEqualPagesSoAdapterCanSkipRedraw() {
        List<PassportEntry> entries = Collections.singletonList(stamped("a1", "trung-tam", false));
        PassportUiState one = PassportUiStateFactory.create(entries, zones(), Collections.<Badge>emptyList(), catalog.all());
        PassportUiState two = PassportUiStateFactory.create(entries, zones(), Collections.<Badge>emptyList(), catalog.all());
        assertEquals(one.getPages(), two.getPages());
    }

    @Test public void revealingChangesThePages() {
        PassportUiState before = PassportUiStateFactory.create(
                Collections.singletonList(stamped("a1", "trung-tam", false)), zones(),
                Collections.<Badge>emptyList(), catalog.all());
        PassportUiState after = PassportUiStateFactory.create(
                Collections.singletonList(stamped("a1", "trung-tam", true)), zones(),
                Collections.<Badge>emptyList(), catalog.all());
        assertFalse(before.getPages().equals(after.getPages()));
        assertFalse(after.hasUnrevealed());
    }
}
