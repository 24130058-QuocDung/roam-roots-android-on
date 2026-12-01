package com.roamroots.app.planner.domain.model;

import com.roamroots.app.catalog.domain.Place;

/** Một điểm trong ngày. Tham chiếu Place dùng chung, không sao chép dữ liệu địa điểm. */
public final class ScheduleItem {
    private final Place place;
    private final int orderInDay;        // bắt đầu từ 1
    private final TimeSlot timeSlot;
    private final int arrivalMinutes;    // phút kể từ 00:00
    private final Leg legFromPrevious;   // null với điểm đầu ngày

    public ScheduleItem(Place place, int orderInDay, TimeSlot timeSlot,
                        int arrivalMinutes, Leg legFromPrevious) {
        this.place = place;
        this.orderInDay = orderInDay;
        this.timeSlot = timeSlot;
        this.arrivalMinutes = arrivalMinutes;
        this.legFromPrevious = legFromPrevious;
    }

    public Place getPlace() { return place; }
    public int getOrderInDay() { return orderInDay; }
    public TimeSlot getTimeSlot() { return timeSlot; }
    public int getArrivalMinutes() { return arrivalMinutes; }
    public Leg getLegFromPrevious() { return legFromPrevious; }
}
