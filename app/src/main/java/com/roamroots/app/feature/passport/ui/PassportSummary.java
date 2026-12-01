package com.roamroots.app.feature.passport.ui;

import java.util.Collections;
import java.util.List;

/** Số liệu tổng hợp cho phần đầu màn Hộ chiếu: tiến độ dấu, huy hiệu, rank. */
// Bất biến.
public final class PassportSummary {
    // Số điểm đã đóng dấu.
    private final int stampedCount;
    // Tổng số điểm đóng dấu được.
    private final int totalCount;
    // Số huy hiệu đã mở.
    private final int unlockedBadgeCount;
    // Hạng (Newbie, Explorer, Local).
    private final String rank;
    // Huy hiệu hiển thị ở đầu màn.
    private final List<BadgeUiModel> featuredBadges;

    public PassportSummary(int stampedCount, int totalCount, int unlockedBadgeCount, String rank,
                           List<BadgeUiModel> featuredBadges) {
        this.stampedCount = stampedCount;
        this.totalCount = totalCount;
        this.unlockedBadgeCount = unlockedBadgeCount;
        this.rank = rank;
        this.featuredBadges = Collections.unmodifiableList(featuredBadges);
    }

    public int getStampedCount() { return stampedCount; }
    public int getTotalCount() { return totalCount; }
    public int getUnlockedBadgeCount() { return unlockedBadgeCount; }
    public String getRank() { return rank; }
    /** Huy hiệu đã mở xếp trước, huy hiệu chưa mở xếp sau (hiện mờ). */
    public List<BadgeUiModel> getFeaturedBadges() { return featuredBadges; }

    /** Phần trăm hoàn thành 0..100 cho thanh tiến độ. */
    // Phần trăm = số đã đóng / tổng x 100, làm tròn và kẹp tối đa 100; tổng bằng 0 thì trả 0 (tránh
    // chia cho 0).
    public int getProgressPercent() {
        if (totalCount <= 0) return 0;
        return Math.min(100, Math.round(stampedCount * 100f / totalCount));
    }
}
