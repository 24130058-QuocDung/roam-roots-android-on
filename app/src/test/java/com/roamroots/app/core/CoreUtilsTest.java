package com.roamroots.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.roamroots.app.core.geo.Haversine;
import com.roamroots.app.core.text.VietnameseText;

import org.junit.Test;

public class CoreUtilsTest {

    @Test
    public void haversine_oneDegreeOfLatitudeIsAbout111km() {
        assertEquals(111_195.0, Haversine.distanceMeters(0, 0, 1, 0), 150.0);
    }

    @Test
    public void haversine_samePointIsZero() {
        assertEquals(0.0, Haversine.distanceMeters(10.77, 106.69, 10.77, 106.69), 1e-6);
    }

    @Test
    public void haversine_isSymmetric() {
        double ab = Haversine.distanceMeters(10.7725, 106.6980, 10.7798, 106.6990);
        double ba = Haversine.distanceMeters(10.7798, 106.6990, 10.7725, 106.6980);
        assertEquals(ab, ba, 1e-6);
    }

    @Test
    public void stripAccents_handlesDStroke() {
        assertEquals("pho bo dac biet", VietnameseText.stripAccents("Phở Bò Đặc Biệt"));
        assertEquals("dinh doc lap", VietnameseText.stripAccents("Dinh Độc Lập"));
    }

    @Test
    public void stripAccents_nullIsEmpty() {
        assertEquals("", VietnameseText.stripAccents(null));
    }

    @Test
    public void event_isReadOnlyOnce() {
        Event<String> e = new Event<>("abc");
        assertEquals("abc", e.peekContent());
        assertEquals("abc", e.getContentIfNotHandled());
        assertNull(e.getContentIfNotHandled());
    }
}
