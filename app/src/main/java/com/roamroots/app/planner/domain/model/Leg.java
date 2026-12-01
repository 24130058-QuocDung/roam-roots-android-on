package com.roamroots.app.planner.domain.model;

/** Một chặng di chuyển giữa hai điểm liên tiếp, do RouteOptimizer tính (không phải do AI). */
// Bất biến.
public final class Leg {
    // Điểm xuất phát (rỗng nếu là điểm đầu).
    private final String fromPlaceId;
    // Điểm đến.
    private final String toPlaceId;
    // Khoảng cách (mét), tính theo đường chim bay.
    private final double distanceMeters;
    // Thời gian di chuyển (phút).
    private final int durationMin;
    // Phương tiện (đi bộ hoặc xe máy).
    private final TransportMode mode;
    // Chi phí di chuyển (VNĐ).
    private final double cost;

    public Leg(String fromPlaceId, String toPlaceId, double distanceMeters,
               int durationMin, TransportMode mode, double cost) {
        this.fromPlaceId = fromPlaceId;
        this.toPlaceId = toPlaceId;
        this.distanceMeters = distanceMeters;
        this.durationMin = durationMin;
        this.mode = mode;
        this.cost = cost;
    }

    public String getFromPlaceId() { return fromPlaceId; }
    public String getToPlaceId() { return toPlaceId; }
    public double getDistanceMeters() { return distanceMeters; }
    public int getDurationMin() { return durationMin; }
    public TransportMode getMode() { return mode; }
    public double getCost() { return cost; }
}
