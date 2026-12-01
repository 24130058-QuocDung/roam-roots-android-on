package com.roamroots.app.feature.passport.domain.model;

/** Một huy hiệu đã mở khóa. */
public final class Badge {
    private final String key;
    private final long unlockedAt;
    private final String stampId;

    public Badge(String key, long unlockedAt, String stampId) {
        this.key = key;
        this.unlockedAt = unlockedAt;
        this.stampId = stampId;
    }

    public String getKey() { return key; }
    public long getUnlockedAt() { return unlockedAt; }
    public String getStampId() { return stampId; }
}
