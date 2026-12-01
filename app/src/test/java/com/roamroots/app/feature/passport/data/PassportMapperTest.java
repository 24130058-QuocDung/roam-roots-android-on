package com.roamroots.app.feature.passport.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.roamroots.app.core.db.entity.BadgeEntity;
import com.roamroots.app.catalog.data.PlaceEntity;
import com.roamroots.app.core.db.relation.PassportEntryRow;
import com.roamroots.app.core.db.relation.StampStatRow;
import com.roamroots.app.feature.passport.domain.model.Badge;
import com.roamroots.app.feature.passport.domain.model.PassportEntry;
import com.roamroots.app.feature.passport.domain.model.StampStats;

import org.junit.Test;

import java.util.Arrays;

public class PassportMapperTest {
    private static PlaceEntity placeEntity() {
        PlaceEntity p = new PlaceEntity();
        p.id = "cho-ben-thanh"; p.name = "Chợ Bến Thành"; p.nameNoAccent = "cho ben thanh";
        p.zoneId = "trung-tam"; p.category = "market"; p.tags = ",mua-sam,";
        p.latitude = 10.7725; p.longitude = 106.6980; p.isStampable = true; p.isActive = true;
        return p;
    }

    private static StampStatRow stat(String zone, String category, int cnt) {
        StampStatRow r = new StampStatRow();
        r.zoneId = zone; r.category = category; r.cnt = cnt;
        return r;
    }

    @Test public void rowWithoutStampBecomesUnstampedEntry() {
        PassportEntryRow row = new PassportEntryRow();
        row.place = placeEntity();
        PassportEntry entry = PassportMapper.toEntry(row);
        assertFalse(entry.isStamped());
        assertNull(entry.getStamp());
        assertEquals("cho-ben-thanh", entry.getPlace().getId());
        assertTrue(entry.getPlace().hasTag("mua-sam"));
    }

    @Test public void rowWithStampCarriesStampFields() {
        PassportEntryRow row = new PassportEntryRow();
        row.place = placeEntity();
        row.stampId = "s1"; row.stampedAt = 1234L; row.isRevealed = false;
        row.stampLat = 10.77; row.stampLng = 106.69; row.stampAccuracy = 15f;
        PassportEntry entry = PassportMapper.toEntry(row);
        assertTrue(entry.isStamped());
        assertEquals("s1", entry.getStamp().getId());
        assertEquals("cho-ben-thanh", entry.getStamp().getPlaceId());
        assertEquals(1234L, entry.getStamp().getStampedAt());
        assertFalse(entry.getStamp().isRevealed());
        assertEquals(15f, entry.getStamp().getAccuracy(), 0.001f);
    }

    @Test public void revealedFlagIsReadFromRow() {
        PassportEntryRow row = new PassportEntryRow();
        row.place = placeEntity();
        row.stampId = "s1"; row.isRevealed = true;
        assertTrue(PassportMapper.toEntry(row).getStamp().isRevealed());
    }

    @Test public void badgeEntityMapsToDomain() {
        BadgeEntity e = new BadgeEntity();
        e.badgeKey = "first-stamp"; e.stampId = "s1"; e.unlockedAt = 99L;
        Badge b = PassportMapper.toBadge(e);
        assertEquals("first-stamp", b.getKey());
        assertEquals("s1", b.getStampId());
        assertEquals(99L, b.getUnlockedAt());
    }

    @Test public void statsAggregateByZoneAndCategory() {
        StampStats stats = PassportMapper.toStats(Arrays.asList(
                stat("trung-tam", "heritage", 2),
                stat("trung-tam", "market", 1),
                stat("cho-lon", "market", 1)), 9);
        assertEquals(4, stats.getTotal());
        assertEquals(3, stats.countInZone("trung-tam"));
        assertEquals(1, stats.countInZone("cho-lon"));
        assertEquals(0, stats.countInZone("khong-co"));
        assertEquals(2, stats.countInCategory("market"));
        assertEquals(2, stats.countInCategory("heritage"));
        assertEquals(9, stats.getTotalStampable());
    }
}
