package com.roamroots.app.feature.passport.data;

import com.roamroots.app.core.db.entity.BadgeEntity;
import com.roamroots.app.core.db.mapper.PassportPlaceMapper;
import com.roamroots.app.core.db.relation.PassportEntryRow;
import com.roamroots.app.core.db.relation.StampStatRow;
import com.roamroots.app.core.model.PassportPlace;
import com.roamroots.app.feature.passport.domain.model.Badge;
import com.roamroots.app.feature.passport.domain.model.PassportEntry;
import com.roamroots.app.feature.passport.domain.model.Stamp;
import com.roamroots.app.feature.passport.domain.model.StampStats;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Đổi Entity và dòng truy vấn của Room sang model Domain. Domain không được biết Room. */
// Các hàm tĩnh đổi dữ liệu Room (Entity, dòng truy vấn) sang model Domain. Các cột có thể null (do LEFT
// JOIN) được đổi thành giá trị mặc định.
public final class PassportMapper {
    private PassportMapper() {}

    /**
     * Một dòng truy vấn (điểm LEFT JOIN con dấu) -> PassportEntry. Chưa đóng dấu thì stamp = null.
     */
    public static PassportEntry toEntry(PassportEntryRow row) {
        // Phần địa điểm luôn có.
        PassportPlace place = PassportPlaceMapper.toDomain(row.place);
        // Mặc định chưa có dấu.
        Stamp stamp = null;
        // Có stampId nghĩa là phép JOIN tìm được con dấu của tài khoản này; các cột còn lại có thể null
        // nên đổi sang 0/false.
        if (row.stampId != null) {
            stamp = new Stamp(
                    row.stampId,
                    row.place.id,
                    row.stampedAt == null ? 0L : row.stampedAt,
                    row.stampLat == null ? 0d : row.stampLat,
                    row.stampLng == null ? 0d : row.stampLng,
                    row.stampAccuracy == null ? 0f : row.stampAccuracy,
                    Boolean.TRUE.equals(row.isRevealed));
        }
        // Ghép lại thành mục hiển thị.
        return new PassportEntry(place, stamp);
    }

    /** Đổi cả danh sách, giữ thứ tự. */
    public static List<PassportEntry> toEntries(List<PassportEntryRow> rows) {
        List<PassportEntry> list = new ArrayList<>(rows.size());
        for (PassportEntryRow row : rows) list.add(toEntry(row));
        return list;
    }

    /** BadgeEntity -> Badge (khóa, thời điểm mở, con dấu gây ra). */
    public static Badge toBadge(BadgeEntity e) {
        return new Badge(e.badgeKey, e.unlockedAt, e.stampId);
    }

    /** Đổi cả danh sách huy hiệu. */
    public static List<Badge> toBadges(List<BadgeEntity> entities) {
        List<Badge> list = new ArrayList<>(entities.size());
        for (BadgeEntity e : entities) list.add(toBadge(e));
        return list;
    }

    /** Gộp các dòng (khu vực, danh mục, số dấu) thành thống kê cho BadgePolicy. */
    // Mỗi dòng đầu vào là (khu, nhóm, số dấu). Cộng dồn thành: tổng số dấu, số dấu theo khu, số dấu
    // theo nhóm.
    public static StampStats toStats(List<StampStatRow> rows, int totalStampable) {
        return toStats(rows, totalStampable, java.util.Collections.<String>emptySet());
    }

    /** Như trên, kèm mã các địa điểm đã có dấu. */
    public static StampStats toStats(List<StampStatRow> rows, int totalStampable,
                                     java.util.Set<String> stampedPlaceIds) {
        // Tổng số con dấu.
        int total = 0;
        // Số dấu theo từng khu.
        Map<String, Integer> byZone = new HashMap<>();
        // Số dấu theo từng nhóm địa điểm.
        Map<String, Integer> byCategory = new HashMap<>();
        for (StampStatRow r : rows) {
            // Cộng vào tổng.
            total += r.cnt;
            Integer z = byZone.get(r.zoneId);
            // Cộng vào khu; khu chưa có trong bảng bắt đầu từ 0.
            byZone.put(r.zoneId, (z == null ? 0 : z) + r.cnt);
            Integer c = byCategory.get(r.category);
            // Cộng vào nhóm tương tự.
            byCategory.put(r.category, (c == null ? 0 : c) + r.cnt);
        }
        // totalStampable là tổng điểm có thể đóng dấu, dùng cho huy hiệu "đóng đủ mọi dấu".
        return new StampStats(total, byZone, byCategory, totalStampable, stampedPlaceIds);
    }
}