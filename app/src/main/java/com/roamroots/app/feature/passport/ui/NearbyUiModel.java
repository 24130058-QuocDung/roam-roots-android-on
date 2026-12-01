package com.roamroots.app.feature.passport.ui;

import com.roamroots.app.core.model.LocationSample;
import com.roamroots.app.core.model.PassportPlace;
import com.roamroots.app.core.geo.Haversine;
import com.roamroots.app.feature.passport.domain.CheckInPolicy;

import java.util.List;

/** Thẻ "Địa điểm gần bạn": điểm chưa đóng dấu gần nhất so với vị trí hiện tại. */
// Ba trạng thái: NO_LOCATION (chưa có vị trí), NONE_LEFT (không còn điểm nào chờ), FOUND (có điểm gần
// nhất). Tạo qua compute().
public final class NearbyUiModel {
    // Ba trạng thái của thẻ.
    public enum State { NO_LOCATION, NONE_LEFT, FOUND }

    // Trạng thái.
    private final State state;
    // Mã điểm gần nhất (chỉ có khi FOUND).
    private final String placeId;
    // Tên điểm.
    private final String name;
    // Khóa ảnh điểm.
    private final String imageRef;
    // Khoảng cách làm tròn tới 10 m.
    private final int distanceMeters;
    // Đã nằm trong bán kính đóng dấu chưa.
    private final boolean canStamp;
    // Vĩ độ điểm (dùng dẫn đường).
    private final double latitude;
    // Kinh độ điểm.
    private final double longitude;

    // Private: tạo qua compute().
    private NearbyUiModel(State state, String placeId, String name, String imageRef,
                          int distanceMeters, boolean canStamp, double latitude, double longitude) {
        this.state = state;
        this.placeId = placeId;
        this.name = name;
        this.imageRef = imageRef;
        this.distanceMeters = distanceMeters;
        this.canStamp = canStamp;
        this.latitude = latitude;
        this.longitude = longitude;
    }

    public State getState() { return state; }
    public String getPlaceId() { return placeId; }
    public String getName() { return name; }
    public String getImageRef() { return imageRef; }
    public int getDistanceMeters() { return distanceMeters; }
    /** Trong bán kính đóng dấu (CheckInPolicy.ARRIVAL_RADIUS_METERS). */
    // Đủ gần để Service đóng dấu.
    public boolean canStamp() { return canStamp; }
    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }

    /**
     * @param pending các địa điểm còn chờ đóng dấu
     * @param sample  vị trí mới nhất, null nếu chưa có
     */
    // Các bước: không còn điểm chờ -> NONE_LEFT; chưa có vị trí -> NO_LOCATION; còn lại tìm điểm gần
    // nhất bằng công thức Haversine (khoảng cách trên mặt cầu), làm tròn 10 m, so với bán kính đóng
    // dấu.
    public static NearbyUiModel compute(List<PassportPlace> pending, LocationSample sample) {
        // Không còn điểm nào để đóng dấu.
        if (pending == null || pending.isEmpty()) {
            return new NearbyUiModel(State.NONE_LEFT, null, null, null, 0, false, 0, 0);
        }
        // Chưa có vị trí thiết bị.
        if (sample == null) {
            return new NearbyUiModel(State.NO_LOCATION, null, null, null, 0, false, 0, 0);
        }
        // Điểm gần nhất tìm được.
        PassportPlace best = null;
        // Khoảng cách nhỏ nhất, khởi tạo giá trị lớn nhất để điểm đầu tiên luôn nhỏ hơn.
        double bestDistance = Double.MAX_VALUE;
        for (PassportPlace p : pending) {
            // Khoảng cách từ người dùng tới điểm này (mét).
            double d = Haversine.distanceMeters(sample.getLatitude(), sample.getLongitude(),
                    p.getLatitude(), p.getLongitude());
            // Gần hơn kỷ lục thì cập nhật.
            if (d < bestDistance) {
                bestDistance = d;
                best = p;
            }
        }
        // Làm tròn tới bội số 10 m để số hiển thị không nhảy liên tục theo nhiễu GPS.
        int rounded = (int) (Math.round(bestDistance / 10.0) * 10);
        // canStamp = khoảng cách thực (chưa làm tròn) không vượt bán kính đóng dấu.
        return new NearbyUiModel(State.FOUND, best.getId(), best.getName(), best.getImageRef(), rounded,
                bestDistance <= CheckInPolicy.ARRIVAL_RADIUS_METERS, best.getLatitude(), best.getLongitude());
    }
}
