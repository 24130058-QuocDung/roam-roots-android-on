package com.roamroots.app.core;

import static org.junit.Assert.assertEquals;

import com.roamroots.app.core.geo.Haversine;

import org.junit.Test;

public class HaversineTest {
    @Test public void samePointIsZero() {
        assertEquals(0.0, Haversine.distanceMeters(10.7725, 106.6980, 10.7725, 106.6980), 0.001);
    }

    @Test public void oneDegreeOfLatitudeIsAbout111Km() {
        double d = Haversine.distanceMeters(10.0, 106.0, 11.0, 106.0);
        assertEquals(111_195.0, d, 200.0);
    }

    @Test public void isSymmetric() {
        double a = Haversine.distanceMeters(10.7725, 106.6980, 10.7798, 106.6990);
        double b = Haversine.distanceMeters(10.7798, 106.6990, 10.7725, 106.6980);
        assertEquals(a, b, 0.0001);
    }

    @Test public void benThanhToNhaThoDucBaIsAbout800Meters() {
        double d = Haversine.distanceMeters(10.7725, 106.6980, 10.7798, 106.6990);
        assertEquals(820.0, d, 100.0);
    }
}
