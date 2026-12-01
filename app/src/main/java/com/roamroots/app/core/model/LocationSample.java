package com.roamroots.app.core.model;

/** Một mẫu vị trí ở dạng Domain, đổi từ Location của Android ở tầng Data. */
public final class LocationSample {
    private final double latitude;
    private final double longitude;
    private final float accuracy;
    private final boolean mock;
    private final long elapsedRealtimeMillis;

    public LocationSample(double latitude, double longitude, float accuracy,
                          boolean mock, long elapsedRealtimeMillis) {
        this.latitude = latitude;
        this.longitude = longitude;
        this.accuracy = accuracy;
        this.mock = mock;
        this.elapsedRealtimeMillis = elapsedRealtimeMillis;
    }

    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
    public float getAccuracy() { return accuracy; }
    public boolean isMock() { return mock; }
    public long getElapsedRealtimeMillis() { return elapsedRealtimeMillis; }
}
