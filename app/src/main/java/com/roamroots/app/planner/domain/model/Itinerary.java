package com.roamroots.app.planner.domain.model;

import com.roamroots.app.catalog.domain.Place;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Một lịch trình hoàn chỉnh đã lưu. Ngân sách KHÔNG nằm trong lớp này: nó được tính khi hiển thị
 * từ totalBudget, nên không lỗi thời khi đổi chính sách phân bổ.
 */
// Gồm phần đầu (id, tên, khu, ngày, số người, ngân sách, phong cách, nguồn tạo, thời điểm tạo) và danh
// sách các ngày. Bất biến.
public final class Itinerary {
    // Mã lịch trình (UUID).
    private final String id;
    // Tên chuyến đi.
    private final String title;
    // Các khu vực đã chọn.
    private final List<String> zoneIds;
    // Ngày đi.
    private final LocalDate startDate;
    // Ngày về.
    private final LocalDate endDate;
    // Số người.
    private final int travelers;
    // Tổng ngân sách.
    private final long totalBudget;
    // Có tính lưu trú.
    private final boolean hasLodging;
    // Phong cách.
    private final TravelStyle style;
    // Cách tạo: bằng AI hay bằng thuật toán dự phòng.
    private final PlanSource source;
    // Thời điểm tạo (mili giây); dùng để sắp xếp mới nhất lên đầu.
    private final long createdAt;
    // Lịch từng ngày.
    private final List<DailySchedule> days;

    // Sao chép các danh sách vào bản không sửa được.
    public Itinerary(String id, String title, List<String> zoneIds, LocalDate startDate,
                     LocalDate endDate, int travelers, long totalBudget, boolean hasLodging,
                     TravelStyle style, PlanSource source, long createdAt,
                     List<DailySchedule> days) {
        this.id = id;
        this.title = title;
        this.zoneIds = Collections.unmodifiableList(new ArrayList<>(zoneIds));
        this.startDate = startDate;
        this.endDate = endDate;
        this.travelers = travelers;
        this.totalBudget = totalBudget;
        this.hasLodging = hasLodging;
        this.style = style;
        this.source = source;
        this.createdAt = createdAt;
        this.days = Collections.unmodifiableList(new ArrayList<>(days));
    }

    public String getId() { return id; }
    public String getTitle() { return title; }
    public List<String> getZoneIds() { return zoneIds; }
    public LocalDate getStartDate() { return startDate; }
    public LocalDate getEndDate() { return endDate; }
    public int getTravelers() { return travelers; }
    public long getTotalBudget() { return totalBudget; }
    public boolean hasLodging() { return hasLodging; }
    public TravelStyle getStyle() { return style; }
    public PlanSource getSource() { return source; }
    public long getCreatedAt() { return createdAt; }
    public List<DailySchedule> getDays() { return days; }

    /** Số ngày theo khoảng ngày (không phụ thuộc số ngày có điểm). */
    // Tính theo khoảng ngày chứ không theo số ngày có điểm, vì có thể có ngày trống.
    public int getTotalDays() {
        return (int) ChronoUnit.DAYS.between(startDate, endDate) + 1;
    }

    /**
     * Gộp mọi đoạn đường của mọi ngày (điểm đầu mỗi ngày không có đoạn nên bị bỏ qua). Dùng để tính
     * tổng chi phí di chuyển.
     */
    public List<Leg> getAllLegs() {
        List<Leg> legs = new ArrayList<>();
        for (DailySchedule d : days) {
            for (ScheduleItem it : d.getItems()) {
                if (it.getLegFromPrevious() != null) {
                    legs.add(it.getLegFromPrevious());
                }
            }
        }
        return legs;
    }

    /**
     * Gộp mọi địa điểm của mọi ngày theo thứ tự đi, có thể trùng nếu một điểm xuất hiện nhiều ngày.
     */
    public List<Place> getAllPlaces() {
        List<Place> places = new ArrayList<>();
        for (DailySchedule d : days) {
            for (ScheduleItem it : d.getItems()) {
                places.add(it.getPlace());
            }
        }
        return places;
    }
}
