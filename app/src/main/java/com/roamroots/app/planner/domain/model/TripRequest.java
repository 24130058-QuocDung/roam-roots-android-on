package com.roamroots.app.planner.domain.model;

import com.roamroots.app.catalog.domain.Interest;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Yêu cầu của người dùng SAU KHI đã kiểm tra: đầu vào duy nhất của toàn bộ nghiệp vụ. */
// Khác với FormInput (dữ liệu thô từ form, có thể sai/thiếu), TripRequest chỉ tồn tại khi dữ liệu đã
// hợp lệ: ngày đã đổi sang LocalDate, các danh sách đã sao chép sang bản không sửa được.
public final class TripRequest {
    // Khu vực muốn đi.
    private final List<String> zoneIds;
    // Ngày đi.
    private final LocalDate startDate;
    // Ngày về.
    private final LocalDate endDate;
    // Số người.
    private final int travelers;
    // Tổng ngân sách (VNĐ).
    private final long totalBudget;
    // Sở thích đã chọn.
    private final Set<Interest> interests;
    // Phong cách.
    private final TravelStyle style;
    // Có tính chi phí lưu trú không.
    private final boolean hasLodging;

    // Sao chép danh sách và tập vào bản không sửa được để đối tượng bất biến thật sự.
    public TripRequest(List<String> zoneIds, LocalDate startDate, LocalDate endDate, int travelers,
                       long totalBudget, Set<Interest> interests, TravelStyle style,
                       boolean hasLodging) {
        this.zoneIds = Collections.unmodifiableList(new ArrayList<>(zoneIds));
        this.startDate = startDate;
        this.endDate = endDate;
        this.travelers = travelers;
        this.totalBudget = totalBudget;
        this.interests = Collections.unmodifiableSet(new HashSet<>(interests));
        this.style = style;
        this.hasLodging = hasLodging;
    }

    public List<String> getZoneIds() { return zoneIds; }
    public LocalDate getStartDate() { return startDate; }
    public LocalDate getEndDate() { return endDate; }
    public int getTravelers() { return travelers; }
    public long getTotalBudget() { return totalBudget; }
    public Set<Interest> getInterests() { return interests; }
    public TravelStyle getStyle() { return style; }
    public boolean hasLodging() { return hasLodging; }

    /** Số ngày = số ngày giữa hai mốc + 1 (đi và về cùng ngày tính là 1 ngày). */
    public int getDays() {
        return (int) ChronoUnit.DAYS.between(startDate, endDate) + 1;
    }

    /** Số đêm lưu trú nếu có tính lưu trú, ngược lại 0. */
    // Chỉ có đêm lưu trú khi tính lưu trú; số đêm = số ngày - 1, không âm.
    public int getNights() {
        return hasLodging ? Math.max(0, getDays() - 1) : 0;
    }

    /** Ngân sách bình quân mỗi người mỗi ngày (VNĐ). */
    // Chia tổng ngân sách cho (số người x số ngày). Ép long trước khi nhân để không tràn số nguyên.
    public long getBudgetPerPersonPerDay() {
        return totalBudget / ((long) travelers * getDays());
    }
}
