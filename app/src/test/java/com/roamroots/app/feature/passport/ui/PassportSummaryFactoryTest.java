package com.roamroots.app.feature.passport.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.roamroots.app.core.model.PassportPlace;
import com.roamroots.app.feature.passport.domain.BadgeCatalog;
import com.roamroots.app.feature.passport.domain.model.Badge;
import com.roamroots.app.feature.passport.domain.model.PassportEntry;
import com.roamroots.app.feature.passport.domain.model.Stamp;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class PassportSummaryFactoryTest {
    private final BadgeCatalog catalog = new BadgeCatalog();

    private static PassportPlace place(String id) {
        return new PassportPlace(id, id, id, "trung-tam", "heritage", Collections.<String>emptySet(),
                10.77, 106.70, 4f, 1, 0L, 30, null, true, true);
    }

    private static List<PassportEntry> entries(int total, int stamped) {
        List<PassportEntry> list = new ArrayList<>();
        for (int i = 0; i < total; i++) {
            Stamp s = i < stamped ? new Stamp("s" + i, "p" + i, 1000L, 10.77, 106.70, 20f, true) : null;
            list.add(new PassportEntry(place("p" + i), s));
        }
        return list;
    }

    @Test public void countsStampedAndTotal() {
        PassportSummary s = PassportSummaryFactory.create(entries(20, 3), Collections.<Badge>emptyList(), catalog.all());
        assertEquals(3, s.getStampedCount());
        assertEquals(20, s.getTotalCount());
        assertEquals(15, s.getProgressPercent());
    }

    @Test public void progressIsZeroWhenThereIsNothingToStamp() {
        PassportSummary s = PassportSummaryFactory.create(entries(0, 0), Collections.<Badge>emptyList(), catalog.all());
        assertEquals(0, s.getProgressPercent());
    }

    @Test public void ranksFollowThresholds() {
        assertEquals("Newbie", PassportSummaryFactory.rankFor(0));
        assertEquals("Newbie", PassportSummaryFactory.rankFor(2));
        assertEquals("Explorer", PassportSummaryFactory.rankFor(3));
        assertEquals("Explorer", PassportSummaryFactory.rankFor(7));
        assertEquals("Local", PassportSummaryFactory.rankFor(8));
    }

    @Test public void unlockedBadgesComeFirstAndAreCounted() {
        List<Badge> unlocked = Collections.singletonList(new Badge("heritage-3", 5L, "s0"));
        PassportSummary s = PassportSummaryFactory.create(entries(5, 3), unlocked, catalog.all());
        assertEquals(1, s.getUnlockedBadgeCount());
        assertEquals(catalog.all().size(), s.getFeaturedBadges().size());
        assertTrue(s.getFeaturedBadges().get(0).isUnlocked());
        assertEquals("heritage-3", s.getFeaturedBadges().get(0).getKey());
        assertFalse(s.getFeaturedBadges().get(1).isUnlocked());
    }
}
