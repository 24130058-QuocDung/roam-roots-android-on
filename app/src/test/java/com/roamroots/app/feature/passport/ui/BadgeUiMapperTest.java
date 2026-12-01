package com.roamroots.app.feature.passport.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.roamroots.app.feature.passport.domain.BadgeCatalog;
import com.roamroots.app.feature.passport.domain.model.Badge;

import org.junit.Test;

import java.util.Collections;
import java.util.List;

public class BadgeUiMapperTest {
    private final BadgeCatalog catalog = new BadgeCatalog();

    @Test public void everyCatalogBadgeAppearsEvenWhenNoneUnlocked() {
        List<BadgeUiModel> list = BadgeUiMapper.merge(catalog.all(), Collections.<Badge>emptyList());
        assertEquals(catalog.all().size(), list.size());
        for (BadgeUiModel m : list) {
            assertFalse(m.isUnlocked());
            assertEquals("", m.getUnlockedAtText());
        }
    }

    @Test public void unlockedBadgeIsMarkedAndFormatted() {
        List<BadgeUiModel> list = BadgeUiMapper.merge(catalog.all(),
                Collections.singletonList(new Badge("first-stamp", 1_700_000_000_000L, "s1")));
        BadgeUiModel first = list.get(0);
        assertEquals("first-stamp", first.getKey());
        assertTrue(first.isUnlocked());
        assertFalse(first.getUnlockedAtText().isEmpty());
        assertFalse(list.get(1).isUnlocked());
    }
}
