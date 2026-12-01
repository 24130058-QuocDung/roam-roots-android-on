package com.roamroots.app.catalog.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.roamroots.app.catalog.domain.Interest;
import com.roamroots.app.catalog.domain.Place;

import org.junit.Test;

import java.util.Arrays;

public class PlaceMapperTest {

    static CatalogSnapshot.PlaceRecord record(String id) {
        CatalogSnapshot.PlaceRecord r = new CatalogSnapshot.PlaceRecord();
        r.id = id;
        r.name = "Chợ Bến Thành";
        r.zoneId = "trung-tam";
        r.category = "checkin";
        r.tags = Arrays.asList("cho", "mua-sam");
        r.latitude = 10.7725;
        r.longitude = 106.6980;
        r.rating = 4.3f;
        r.priceLevel = 2;
        r.entryFee = 0;
        r.visitMinutes = 90;
        return r;
    }

    @Test
    public void validRecordBecomesNormalisedEntity() {
        PlaceEntity e = PlaceMapper.toEntity(record(" ben-thanh "), "seed", 123L);
        assertNotNull(e);
        assertEquals("ben-thanh", e.id);
        assertEquals("cho ben thanh", e.nameNoAccent);
        assertEquals("cho,mua-sam", e.tags);
        assertEquals("seed", e.origin);
        assertEquals(123L, e.updatedAt);
        assertTrue(e.isActive);
    }

    @Test
    public void invalidRecordsAreRejected() {
        CatalogSnapshot.PlaceRecord noId = record(null);
        assertNull(PlaceMapper.toEntity(noId, "seed", 0));

        CatalogSnapshot.PlaceRecord noName = record("a");
        noName.name = "  ";
        assertNull(PlaceMapper.toEntity(noName, "seed", 0));

        CatalogSnapshot.PlaceRecord noCategory = record("a");
        noCategory.category = null;
        assertNull(PlaceMapper.toEntity(noCategory, "seed", 0));

        CatalogSnapshot.PlaceRecord origin = record("a");
        origin.latitude = 0;
        origin.longitude = 0;
        assertNull("(0,0) gần như chắc chắn là dữ liệu thiếu", PlaceMapper.toEntity(origin, "seed", 0));

        CatalogSnapshot.PlaceRecord outOfRange = record("a");
        outOfRange.latitude = 190;
        assertNull(PlaceMapper.toEntity(outOfRange, "seed", 0));
    }

    @Test
    public void outOfRangeValuesAreClampedNotRejected() {
        CatalogSnapshot.PlaceRecord r = record("a");
        r.rating = 9f;
        r.priceLevel = 7;
        r.entryFee = -5;
        r.visitMinutes = 0;
        PlaceEntity e = PlaceMapper.toEntity(r, "seed", 0);
        assertEquals(5f, e.rating, 0f);
        assertEquals(3, e.priceLevel);
        assertEquals(0, e.entryFee);
        assertEquals(60, e.visitMinutes);
        r.rating = -1f;
        r.priceLevel = 0;
        e = PlaceMapper.toEntity(r, "seed", 0);
        assertEquals(0f, e.rating, 0f);
        assertEquals(1, e.priceLevel);
    }

    @Test
    public void entityRoundTripsToDomain() {
        PlaceEntity e = PlaceMapper.toEntity(record("ben-thanh"), "seed", 1L);
        Place p = PlaceMapper.toDomain(e);
        assertEquals("ben-thanh", p.getId());
        assertEquals("Chợ Bến Thành", p.getName());
        assertEquals("trung-tam", p.getZoneId());
        assertTrue(p.getTags().contains("mua-sam"));
        assertEquals(10.7725, p.getLatitude(), 1e-9);
        assertEquals(90, p.getVisitMinutes());
        assertTrue(p.isActive());
    }

    @Test
    public void inactiveFlagIsPreserved() {
        CatalogSnapshot.PlaceRecord r = record("a");
        r.active = false;
        assertFalse(PlaceMapper.toDomain(PlaceMapper.toEntity(r, "seed", 0)).isActive());
    }

    @Test
    public void interestRecordMapsAndMatches() {
        CatalogSnapshot.InterestRecord r = new CatalogSnapshot.InterestRecord();
        r.id = "history";
        r.label = "Lịch sử";
        r.categories = Arrays.asList("heritage");
        r.sortOrder = 1;
        InterestEntity e = PlaceMapper.toEntity(r, "seed");
        assertEquals("heritage", e.categoryIds);
        Interest i = PlaceMapper.toDomain(e);
        assertTrue(i.getCategoryIds().contains("heritage"));
        assertEquals("Lịch sử", i.getLabel());

        r.label = "";
        assertNull(PlaceMapper.toEntity(r, "seed"));
    }

    @Test
    public void nullEntityFieldsDoNotCrashTheMapper() {
        PlaceEntity e = new PlaceEntity();
        e.id = "x";
        Place p = PlaceMapper.toDomain(e);
        assertEquals("", p.getName());
        assertEquals(0, p.getTags().size());
    }
}
