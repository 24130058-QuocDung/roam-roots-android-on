package com.roamroots.app.planner.domain.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Lịch của một ngày: các điểm theo thứ tự đi. */
// Bất biến.
public final class DailySchedule {
    // Số thứ tự ngày, bắt đầu từ 1.
    private final int dayNumber;
    // Các điểm dừng theo thứ tự đi.
    private final List<ScheduleItem> items;

    public DailySchedule(int dayNumber, List<ScheduleItem> items) {
        this.dayNumber = dayNumber;
        this.items = Collections.unmodifiableList(new ArrayList<>(items));
    }

    public int getDayNumber() { return dayNumber; }
    public List<ScheduleItem> getItems() { return items; }

    /** Tổng thời gian tham quan + di chuyển (phút). */
    // Cộng thời gian ở lại từng điểm và thời gian di chuyển tới điểm đó (điểm đầu không có đoạn đường).
    public int getTotalMinutes() {
        int total = 0;
        for (ScheduleItem it : items) {
            total += it.getPlace().getVisitMinutes();
            if (it.getLegFromPrevious() != null) {
                total += it.getLegFromPrevious().getDurationMin();
            }
        }
        return total;
    }

    /** Tổng chi phí di chuyển trong ngày (VNĐ). */
    // Cộng chi phí các đoạn đường trong ngày.
    public double getTotalLegCost() {
        double total = 0;
        for (ScheduleItem it : items) {
            if (it.getLegFromPrevious() != null) {
                total += it.getLegFromPrevious().getCost();
            }
        }
        return total;
    }
}
