package com.roamroots.app.account.domain;

/** Số liệu hiển thị ở Hồ sơ: số dấu đã đóng, số huy hiệu đã mở, số lịch trình đã tạo. */
public class UserStatistics {
    public final int stamps;
    public final int badges;
    public final int itineraries;

    public UserStatistics(int stamps, int badges, int itineraries) {
        this.stamps = stamps;
        this.badges = badges;
        this.itineraries = itineraries;
    }
}
