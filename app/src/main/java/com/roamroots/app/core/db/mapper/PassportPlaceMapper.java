package com.roamroots.app.core.db.mapper;

import com.roamroots.app.catalog.data.PlaceEntity;
import com.roamroots.app.core.model.PassportPlace;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Đổi PlaceEntity (catalog) sang model PassportPlace của Hộ chiếu. */
// Chỉ giữ các trường Hộ chiếu cần (có imageRef, isStampable). Danh sách tags tách từ chuỗi phân cách
// bằng dấu phẩy.
public final class PassportPlaceMapper {
    private PassportPlaceMapper() {}

    /** Entity -> PassportPlace; null được đổi thành chuỗi rỗng bằng nz(). */
    public static PassportPlace toDomain(PlaceEntity e) {
        return new PassportPlace(e.id, nz(e.name), nz(e.nameNoAccent), nz(e.zoneId), nz(e.category),
                split(e.tags), e.latitude, e.longitude, e.rating, e.priceLevel, e.entryFee,
                e.visitMinutes, e.imageRef, e.isStampable, e.isActive);
    }

    /** Đổi cả danh sách, giữ nguyên thứ tự. */
    public static List<PassportPlace> toDomain(List<PlaceEntity> entities) {
        List<PassportPlace> list = new ArrayList<>(entities.size());
        for (PlaceEntity e : entities) list.add(toDomain(e));
        return list;
    }

    // Tách "a,b,c" thành tập; bỏ phần tử rỗng và khoảng trắng.
    private static Set<String> split(String csv) {
        Set<String> out = new HashSet<>();
        if (csv == null) return out;
        for (String s : csv.split(",")) {
            if (!s.trim().isEmpty()) out.add(s.trim());
        }
        return out;
    }

    // null -> chuỗi rỗng.
    private static String nz(String s) {
        return s == null ? "" : s;
    }
}
