package com.roamroots.app.feature.passport.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.roamroots.app.core.model.LocationSample;
import com.roamroots.app.core.model.PassportPlace;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class NearbyUiModelTest {
    private static final double BASE_LAT = 10.7725;
    private static final double BASE_LNG = 106.6980;
    private static final double DEG_PER_METER = 1.0 / 111_195.0;

    private static PassportPlace placeNorth(String id, double meters) {
        return new PassportPlace(id, id, id, "trung-tam", "heritage", Collections.<String>emptySet(),
                BASE_LAT + meters * DEG_PER_METER, BASE_LNG, 4f, 1, 0L, 30, null, true, true);
    }

    private static LocationSample here() {
        return new LocationSample(BASE_LAT, BASE_LNG, 20f, false, 1000L);
    }

    @Test public void noPendingPlacesMeansAllDone() {
        assertEquals(NearbyUiModel.State.NONE_LEFT,
                NearbyUiModel.compute(Collections.<PassportPlace>emptyList(), here()).getState());
    }

    @Test public void noLocationYetMeansNoLocation() {
        assertEquals(NearbyUiModel.State.NO_LOCATION,
                NearbyUiModel.compute(Collections.singletonList(placeNorth("a", 100)), null).getState());
    }

    @Test public void picksTheNearestPlace() {
        List<PassportPlace> pending = Arrays.asList(placeNorth("far", 900), placeNorth("near", 120), placeNorth("mid", 400));
        NearbyUiModel m = NearbyUiModel.compute(pending, here());
        assertEquals(NearbyUiModel.State.FOUND, m.getState());
        assertEquals("near", m.getPlaceId());
    }

    @Test public void withinRadiusCanStamp() {
        NearbyUiModel m = NearbyUiModel.compute(Collections.singletonList(placeNorth("a", 120)), here());
        assertTrue(m.canStamp());
        assertEquals(120, m.getDistanceMeters());
    }

    @Test public void outsideRadiusCannotStamp() {
        NearbyUiModel m = NearbyUiModel.compute(Collections.singletonList(placeNorth("a", 500)), here());
        assertFalse(m.canStamp());
    }

    @Test public void distanceIsRoundedToTenMeters() {
        NearbyUiModel m = NearbyUiModel.compute(Collections.singletonList(placeNorth("a", 123)), here());
        assertEquals(120, m.getDistanceMeters());
    }
}
