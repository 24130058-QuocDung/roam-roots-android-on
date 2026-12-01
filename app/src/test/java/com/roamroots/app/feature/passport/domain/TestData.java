package com.roamroots.app.feature.passport.domain;

import com.roamroots.app.core.model.LocationSample;
import com.roamroots.app.core.model.PassportPlace;

import java.util.Collections;

/** Dữ liệu dựng sẵn cho test. */
final class TestData {
    static final long NOW_MS = 1_000_000L;
    static final double BASE_LAT = 10.7725;
    static final double BASE_LNG = 106.6980;
    /** Một độ vĩ độ xấp xỉ 111.195 m. */
    static final double DEG_PER_METER = 1.0 / 111_195.0;

    private TestData() {}

    static PassportPlace place(String id, double lat, double lng) {
        return new PassportPlace(id, id, id, "trung-tam", "heritage", Collections.<String>emptySet(),
                lat, lng, 4.0f, 1, 0L, 30, null, true, true);
    }

    static PassportPlace place(String id, String zoneId, String category) {
        return new PassportPlace(id, id, id, zoneId, category, Collections.<String>emptySet(),
                BASE_LAT, BASE_LNG, 4.0f, 1, 0L, 30, null, true, true);
    }

    /** Mẫu hợp lệ cách điểm gốc offsetMeters mét về phía bắc. */
    static LocationSample sampleNorth(double offsetMeters) {
        return new LocationSample(BASE_LAT + offsetMeters * DEG_PER_METER, BASE_LNG, 20f, false, NOW_MS);
    }

     static LocationSample sample(float accuracy, boolean mock, long elapsedMs) {
        return new LocationSample(BASE_LAT, BASE_LNG, accuracy, mock, elapsedMs);
    }
}
