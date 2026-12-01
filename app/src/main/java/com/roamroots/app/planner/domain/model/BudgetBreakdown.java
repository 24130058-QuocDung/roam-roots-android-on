package com.roamroots.app.planner.domain.model;

/** Phân bổ ngân sách thành bốn hạng mục (VNĐ). Tính khi hiển thị, không lưu DB. */
// Bất biến. Bốn hạng mục cộng lại bằng tổng (total).
public final class BudgetBreakdown {
    // Chi phí di chuyển.
    private final long transport;
    // Chi phí lưu trú (0 nếu không tính lưu trú).
    private final long lodging;
    // Chi phí ăn uống.
    private final long food;
    // Vé tham quan và các khoản phát sinh.
    private final long visitsAndExtra;
    // Tổng ngân sách.
    private final long total;
    // Ngân sách bình quân mỗi người mỗi ngày.
    private final long perPersonPerDay;
    // true nếu ngân sách quá thấp để thực hiện chuyến đi.
    private final boolean tooLow;

    public BudgetBreakdown(long transport, long lodging, long food, long visitsAndExtra,
                           long total, long perPersonPerDay, boolean tooLow) {
        this.transport = transport;
        this.lodging = lodging;
        this.food = food;
        this.visitsAndExtra = visitsAndExtra;
        this.total = total;
        this.perPersonPerDay = perPersonPerDay;
        this.tooLow = tooLow;
    }

    public long getTransport() { return transport; }
    public long getLodging() { return lodging; }
    public long getFood() { return food; }
    public long getVisitsAndExtra() { return visitsAndExtra; }
    public long getTotal() { return total; }
    public long getPerPersonPerDay() { return perPersonPerDay; }
    public boolean isTooLow() { return tooLow; }
}
