package com.roamroots.app.feature.passport.ui;

import com.roamroots.app.feature.passport.domain.model.Badge;
import com.roamroots.app.feature.passport.domain.model.BadgeDef;
import com.roamroots.app.feature.passport.domain.model.PassportEntry;

import java.util.ArrayList;
import java.util.List;

/** Tính PassportSummary từ dữ liệu Domain. Java thuần, test được. */
// Tính phần tóm tắt đầu màn Hộ chiếu: số dấu, tổng điểm, số huy hiệu đã mở, hạng, và danh sách huy hiệu
// nổi bật.
public final class PassportSummaryFactory {
    // Ba hạng: người mới, người khám phá, người địa phương.
    static final String RANK_NEWBIE = "Newbie";
    static final String RANK_EXPLORER = "Explorer";
    static final String RANK_LOCAL = "Local";
    /** Số dấu tối thiểu để lên rank. Nhóm chỉnh theo quy mô dữ liệu thật. */
    // Từ 3 dấu trở lên: hạng Explorer.
    static final int EXPLORER_FROM = 3;
    // Từ 8 dấu trở lên: hạng Local.
    static final int LOCAL_FROM = 8;

    private PassportSummaryFactory() {}

    /**
     * @param entries mọi điểm, kèm dấu nếu có
     * @param unlocked huy hiệu đã mở
     * @param catalog danh mục huy hiệu
     */
    public static PassportSummary create(List<PassportEntry> entries, List<Badge> unlocked,
                                         List<BadgeDef> catalog) {
        // Đếm số điểm đã có dấu.
        int stamped = 0;
        for (PassportEntry e : entries) {
            if (e.isStamped()) stamped++;
        }

        // Ghép danh mục với huy hiệu đã mở.
        List<BadgeUiModel> merged = BadgeUiMapper.merge(catalog, unlocked);
        // Huy hiệu "nổi bật": đưa huy hiệu ĐÃ MỞ lên trước, chưa mở xếp sau.
        List<BadgeUiModel> featured = new ArrayList<>(merged.size());
        for (BadgeUiModel b : merged) if (b.isUnlocked()) featured.add(b);
        // Tại thời điểm này featured mới chỉ chứa huy hiệu đã mở nên kích thước chính là số huy hiệu đã
        // mở.
        int unlockedCount = featured.size();
        for (BadgeUiModel b : merged) if (!b.isUnlocked()) featured.add(b);

        // entries.size() là tổng điểm đóng dấu được.
        return new PassportSummary(stamped, entries.size(), unlockedCount, rankFor(stamped), featured);
    }

    /** Hạng theo số dấu: >= 8 Local, >= 3 Explorer, còn lại Newbie. */
    static String rankFor(int stamped) {
        if (stamped >= LOCAL_FROM) return RANK_LOCAL;
        if (stamped >= EXPLORER_FROM) return RANK_EXPLORER;
        return RANK_NEWBIE;
    }
}
