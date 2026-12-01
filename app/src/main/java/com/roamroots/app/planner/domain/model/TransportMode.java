package com.roamroots.app.planner.domain.model;

/** Phương tiện của một chặng. */
public enum TransportMode {
    WALK, MOTORBIKE;

    public static TransportMode fromName(String name) {
        for (TransportMode m : values()) {
            if (m.name().equals(name)) {
                return m;
            }
        }
        return MOTORBIKE;
    }
}
