package com.roamroots.app.feature.passport.domain.model;

/** Một con dấu đã đóng. isRevealed bằng false nghĩa là chưa chạy animation. */
// Model Domain bất biến (field final, không setter).
public final class Stamp {
    // Mã con dấu (UUID).
    private final String id;
    // Địa điểm được đóng dấu.
    private final String placeId;
    // Thời điểm đóng (mili giây epoch).
    private final long stampedAt;
    // Vĩ độ thiết bị lúc đóng dấu.
    private final double latitude;
    // Kinh độ thiết bị lúc đóng dấu.
    private final double longitude;
    // Sai số vị trí (mét) lúc đóng; dùng để kiểm tra độ tin cậy.
    private final float accuracy;
    // Đã chạy animation đóng dấu chưa.
    private final boolean revealed;

    // Gán đủ các trường.
    public Stamp(String id, String placeId, long stampedAt, double latitude, double longitude,
                 float accuracy, boolean revealed) {
        this.id = id;
        this.placeId = placeId;
        this.stampedAt = stampedAt;
        this.latitude = latitude;
        this.longitude = longitude;
        this.accuracy = accuracy;
        this.revealed = revealed;
    }

    public String getId() { return id; }
    public String getPlaceId() { return placeId; }
    public long getStampedAt() { return stampedAt; }
    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
    public float getAccuracy() { return accuracy; }
    public boolean isRevealed() { return revealed; }
}
