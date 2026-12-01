package com.roamroots.app.map;

import org.osmdroid.util.GeoPoint;

import java.util.List;

/** Một vòng ranh giới của khu vực (đọc từ assets/zones_hcm.geojson). */
public final class ZoneShape {
    public final String zoneId;
    public final String name;
    public final List<GeoPoint> ring;

    public ZoneShape(String zoneId, String name, List<GeoPoint> ring) {
        this.zoneId = zoneId;
        this.name = name;
        this.ring = ring;
    }
}
