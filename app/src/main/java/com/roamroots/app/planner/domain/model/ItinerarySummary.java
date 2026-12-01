package com.roamroots.app.planner.domain.model;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Bản tóm tắt một lịch trình cho danh sách Lịch sử (không kéo theo các điểm).
 * Tên khu vực để giao diện tự tra từ zoneIds (tên khu thuộc dữ liệu của bản đồ).
 */
// Chỉ giữ thông tin cần cho thẻ trong danh sách.
public final class ItinerarySummary {
    // Mã lịch trình.
    private final String id;
    // Tên.
    private final String title;
    // Các khu.
    private final List<String> zoneIds;
    // Ngày đi.
    private final LocalDate startDate;
    // Ngày về.
    private final LocalDate endDate;
    // Nguồn tạo.
    private final PlanSource source;
    // Thời điểm tạo.
    private final long createdAt;
    // Số người.
    private final int travelers;
    // Tổng ngân sách.
    private final long totalBudget;
    // Phong cách.
    private final TravelStyle style;

    /** Giữ constructor cũ cho code và test sẵn có; số người, ngân sách, phong cách lấy giá trị mặc định. */
    // Hàm dựng rút gọn: số người = 1, ngân sách = 0, phong cách cân bằng.
    public ItinerarySummary(String id, String title, List<String> zoneIds, LocalDate startDate,
                            LocalDate endDate, PlanSource source, long createdAt) {
        this(id, title, zoneIds, startDate, endDate, source, createdAt, 1, 0L, TravelStyle.CAN_BANG);
    }

    public ItinerarySummary(String id, String title, List<String> zoneIds, LocalDate startDate,
                            LocalDate endDate, PlanSource source, long createdAt,
                            int travelers, long totalBudget, TravelStyle style) {
        this.travelers = travelers;
        this.totalBudget = totalBudget;
        this.style = style;
        this.id = id;
        this.title = title;
        this.zoneIds = Collections.unmodifiableList(new ArrayList<>(zoneIds));
        this.startDate = startDate;
        this.endDate = endDate;
        this.source = source;
        this.createdAt = createdAt;
    }

    /** Tóm tắt một lịch trình đầy đủ (dùng cho thẻ phương án nháp, chưa có trong DB). */
    public static ItinerarySummary of(Itinerary it) {
        return new ItinerarySummary(it.getId(), it.getTitle(), it.getZoneIds(), it.getStartDate(),
                it.getEndDate(), it.getSource(), it.getCreatedAt(), it.getTravelers(),
                it.getTotalBudget(), it.getStyle());
    }

    public String getId() { return id; }
    public String getTitle() { return title; }
    public List<String> getZoneIds() { return zoneIds; }
    public LocalDate getStartDate() { return startDate; }
    public LocalDate getEndDate() { return endDate; }
    public PlanSource getSource() { return source; }
    public long getCreatedAt() { return createdAt; }
    public int getTravelers() { return travelers; }
    public long getTotalBudget() { return totalBudget; }
    public TravelStyle getStyle() { return style; }

    // Số ngày = khoảng ngày + 1.
    public int getDays() {
        return (int) ChronoUnit.DAYS.between(startDate, endDate) + 1;
    }
}
