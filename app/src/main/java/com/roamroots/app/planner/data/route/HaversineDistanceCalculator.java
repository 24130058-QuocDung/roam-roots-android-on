package com.roamroots.app.planner.data.route;

import com.roamroots.app.catalog.domain.Place;
import com.roamroots.app.core.geo.Haversine;
import com.roamroots.app.planner.domain.policy.TravelPolicy;
import com.roamroots.app.planner.domain.route.DistanceCalculator;

/** Khoảng cách chim bay (Haversine) nhân hệ số đường vòng lấy từ {@link TravelPolicy}. */
public class HaversineDistanceCalculator implements DistanceCalculator {
    private final double detourFactor;

    public HaversineDistanceCalculator(TravelPolicy policy) {
        this.detourFactor = policy.detourFactor;
    }

    @Override
    public double meters(Place a, Place b) {
        return Haversine.distanceMeters(a.getLatitude(), a.getLongitude(),
                b.getLatitude(), b.getLongitude()) * detourFactor;
    }
}
