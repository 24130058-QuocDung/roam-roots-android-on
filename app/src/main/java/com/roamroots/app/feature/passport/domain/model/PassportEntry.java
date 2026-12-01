package com.roamroots.app.feature.passport.domain.model;

import com.roamroots.app.core.model.PassportPlace;

/** Một ô của sổ hộ chiếu: địa điểm kèm con dấu (null nếu chưa đến). */
public final class PassportEntry {
    private final PassportPlace place;
    private final Stamp stamp;

    public PassportEntry(PassportPlace place, Stamp stamp) {
        this.place = place;
        this.stamp = stamp;
    }

    public PassportPlace getPlace() { return place; }
    /** Có thể null. */
    public Stamp getStamp() { return stamp; }
    public boolean isStamped() { return stamp != null; }
}
