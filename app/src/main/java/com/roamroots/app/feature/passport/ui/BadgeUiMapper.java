package com.roamroots.app.feature.passport.ui;

import com.roamroots.app.feature.passport.domain.model.Badge;
import com.roamroots.app.feature.passport.domain.model.BadgeDef;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Ghép huy hiệu đã mở với danh mục: huy hiệu không có trong danh sách đã mở là khóa. Java thuần. */
// Chuyển (danh mục huy hiệu + huy hiệu đã mở) thành danh sách hiển thị đủ mọi huy hiệu.
public final class BadgeUiMapper {
    private BadgeUiMapper() {}

    /**
     * @param catalog mọi huy hiệu app có
     * @param unlocked các huy hiệu tài khoản đã mở
     * @return mỗi huy hiệu của danh mục một phần tử, đánh dấu đã mở/chưa mở kèm thời điểm mở
     */
    public static List<BadgeUiModel> merge(List<BadgeDef> catalog, List<Badge> unlocked) {
        // Bảng tra huy hiệu đã mở theo khóa để kiểm tra nhanh.
        Map<String, Badge> unlockedByKey = new HashMap<>();
        for (Badge b : unlocked) unlockedByKey.put(b.getKey(), b);

        // Định dạng ngày giờ kiểu Việt Nam.
        SimpleDateFormat format = new SimpleDateFormat("dd/MM/yyyy HH:mm", new Locale("vi", "VN"));
        List<BadgeUiModel> result = new ArrayList<>(catalog.size());
        for (BadgeDef def : catalog) {
            // Có trong bảng nghĩa là đã mở, null là chưa mở.
            Badge badge = unlockedByKey.get(def.getKey());
            boolean isUnlocked = badge != null;
            // Chưa mở thì ngày để trống.
            result.add(new BadgeUiModel(def.getKey(), def.getName(), def.getDescription(), def.getIconKey(),
                    isUnlocked, isUnlocked ? format.format(new Date(badge.getUnlockedAt())) : ""));
        }
        return result;
    }
}
