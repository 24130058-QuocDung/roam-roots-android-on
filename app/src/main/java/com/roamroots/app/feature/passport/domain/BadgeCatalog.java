package com.roamroots.app.feature.passport.domain;

import com.roamroots.app.feature.passport.domain.model.BadgeDef;
import com.roamroots.app.feature.passport.domain.model.BadgeDef.ConditionType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * Danh sách tĩnh toàn bộ huy hiệu. Các luật dưới đây là VÍ DỤ cho MVP: nhóm cần chốt lại theo dữ liệu địa điểm thật
 * (zoneId, category phải trùng với seed_hcm.json).
 */
// @Singleton: chỉ tạo một lần cho toàn app. Danh sách tạo trong hàm dựng và không sửa được.
@Singleton
public class BadgeCatalog {
    // Toàn bộ định nghĩa huy hiệu.
    private final List<BadgeDef> all;

    // Năm huy hiệu mẫu: Dấu chân đầu tiên (1 dấu bất kỳ), Khám phá trung tâm (3 dấu ở trung-tam), Người
    // Chợ Lớn (2 dấu ở cho-lon), Nhà sử học (3 dấu nhóm heritage), Hoàn tất hộ chiếu (đóng đủ mọi
    // điểm).
    @Inject
    public BadgeCatalog() {
        List<BadgeDef> list = new ArrayList<>();
        list.add(new BadgeDef("first-stamp", "Dấu chân đầu tiên",
                "Đóng con dấu đầu tiên trong hộ chiếu.", "badge_first_stamp",
                ConditionType.TOTAL_COUNT, 1, null));
        list.add(new BadgeDef("trung-tam-3", "Khám phá trung tâm",
                "Đóng dấu 3 địa điểm ở khu trung tâm.", "badge_trung_tam",
                ConditionType.ZONE_COUNT, 3, "trung-tam"));
        list.add(new BadgeDef("cho-lon-2", "Người Chợ Lớn",
                "Đóng dấu 2 địa điểm ở Chợ Lớn.", "badge_cho_lon",
                ConditionType.ZONE_COUNT, 2, "cho-lon"));
        list.add(new BadgeDef("heritage-3", "Nhà sử học",
                "Đóng dấu 3 di tích lịch sử.", "badge_heritage",
                ConditionType.CATEGORY_COUNT, 3, "heritage"));
        list.add(new BadgeDef("all-stamps", "Hoàn tất hộ chiếu",
                "Đóng dấu mọi địa điểm trong hộ chiếu.", "badge_all_stamps",
                ConditionType.ALL_STAMPS, 0, null));
        list.add(new BadgeDef("dai-hoc-nong-lam", "Sinh viên Nông Lâm",
                "Đóng dấu tại Trường Đại học Nông Lâm TP.HCM.", "badge_nong_lam",
                ConditionType.PLACE_STAMPED, 0, "dai-hoc-nong-lam-tphcm"));
        // Khóa danh sách lại, bên ngoài chỉ đọc.
        this.all = Collections.unmodifiableList(list);
    }

    /** Toàn bộ huy hiệu, theo thứ tự khai báo. */
    public List<BadgeDef> all() {
        return all;
    }

    /** Tìm theo khóa; không thấy trả null. @param key khóa huy hiệu */
    public BadgeDef find(String key) {
        for (BadgeDef def : all) {
            if (def.getKey().equals(key)) return def;
        }
        return null;
    }
}
