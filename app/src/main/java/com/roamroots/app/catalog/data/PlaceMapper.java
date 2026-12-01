package com.roamroots.app.catalog.data;

import com.roamroots.app.catalog.domain.Interest;
import com.roamroots.app.catalog.domain.Place;
import com.roamroots.app.core.text.VietnameseText;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/** Đổi qua lại giữa bản ghi nguồn, Entity của Room và model Domain. Nơi duy nhất làm việc này. */
// Quy ước lưu trữ: các danh sách (tags, categoryIds) được lưu trong Room thành MỘT chuỗi ngăn cách bằng
// dấu phẩy;
// split/join là cặp hàm đổi qua lại. Giá trị null trong Entity được đổi thành chuỗi rỗng khi lên Domain
// để tầng trên khỏi kiểm tra null.
public final class PlaceMapper {
    private PlaceMapper() { }

    /** Entity -> Domain (bất biến, dựng bằng Builder). */
    public static Place toDomain(PlaceEntity e) {
        return Place.builder(e.id).name(nz(e.name)).zoneId(nz(e.zoneId)).category(nz(e.category))
                .tags(split(e.tags)).location(e.latitude, e.longitude).rating(e.rating)
                .priceLevel(e.priceLevel).entryFee(e.entryFee).visitMinutes(e.visitMinutes)
                .imageUrl(nz(e.imageUrl)).description(nz(e.description)).active(e.isActive).build();
    }

    /** Entity sở thích -> Domain: mã, nhãn hiển thị và tập mã nhóm địa điểm tương ứng. */
    public static Interest toDomain(InterestEntity e) {
        return new Interest(e.id, nz(e.label), split(e.categoryIds));
    }

    /**
     * Đổi bản ghi nguồn thành Entity, đồng thời CHUẨN HÓA dữ liệu. Trả null nếu bản ghi không dùng được
     * (thiếu id/tên/nhóm hoặc tọa độ vô lý), để một dòng hỏng không làm hỏng cả lần đồng bộ.
     */
    // Các bước:
    public static PlaceEntity toEntity(CatalogSnapshot.PlaceRecord r, String origin, long now) {
        // Bước 1: thiếu mã, tên hoặc nhóm thì bỏ bản ghi này (trả null).
        if (isBlank(r.id) || isBlank(r.name) || isBlank(r.category)) {
            return null;
        }
        // Bước 2: tọa độ ngoài phạm vi hợp lệ (vĩ độ trong [-90,90], kinh độ trong [-180,180]) hoặc
        // đúng (0,0) là giá trị mặc định do quên điền: bỏ.
        if (Math.abs(r.latitude) > 90 || Math.abs(r.longitude) > 180
                || (r.latitude == 0 && r.longitude == 0)) {
            return null;
        }
        // Bước 3: dựng Entity với dữ liệu đã chuẩn hóa.
        PlaceEntity e = new PlaceEntity();
        e.id = r.id.trim();
        e.name = r.name.trim();
        // Tên không dấu, tính sẵn để tìm kiếm không phân biệt dấu.
        e.nameNoAccent = VietnameseText.stripAccents(r.name);
        e.zoneId = r.zoneId == null ? "" : r.zoneId.trim();
        e.category = r.category.trim();
        e.tags = join(r.tags);
        e.latitude = r.latitude;
        e.longitude = r.longitude;
        // Điểm đánh giá kẹp trong [0, 5].
        e.rating = Math.max(0f, Math.min(5f, r.rating));
        // Mức giá kẹp trong [1, 3].
        e.priceLevel = Math.max(1, Math.min(3, r.priceLevel));
        // Phí vào cổng không âm.
        e.entryFee = Math.max(0, r.entryFee);
        // Thời gian tham quan phải dương; thiếu thì mặc định 60 phút.
        e.visitMinutes = r.visitMinutes > 0 ? r.visitMinutes : 60;
        e.imageUrl = r.imageUrl == null ? "" : r.imageUrl;
        e.imageRef = r.imageRef == null ? "" : r.imageRef;
        e.description = r.description == null ? "" : r.description.trim();
        // Điểm có đóng dấu hộ chiếu được không.
        e.isStampable = r.stampable;
        e.isActive = r.active;
        // Nguồn dữ liệu (ví dụ "seed") để biết bản ghi từ đâu tới.
        e.origin = origin;
        // Thời điểm đồng bộ.
        e.updatedAt = now;
        return e;
    }

    // Bản ghi sở thích: thiếu mã hoặc nhãn thì bỏ, còn lại chuẩn hóa tương tự.
    public static InterestEntity toEntity(CatalogSnapshot.InterestRecord r, String origin) {
        if (isBlank(r.id) || isBlank(r.label)) {
            return null;
        }
        InterestEntity e = new InterestEntity();
        e.id = r.id.trim();
        e.label = r.label.trim();
        e.categoryIds = join(r.categories);
        e.sortOrder = r.sortOrder;
        e.origin = origin;
        return e;
    }

    /**
     * Chuỗi "a,b,c" -> tập {a,b,c}; bỏ khoảng trắng và phần tử rỗng. null hoặc rỗng cho tập rỗng.
     */
    static Set<String> split(String csv) {
        if (csv == null || csv.trim().isEmpty()) {
            return Collections.emptySet();
        }
        Set<String> out = new HashSet<>();
        for (String s : csv.split(",")) {
            if (!s.trim().isEmpty()) {
                out.add(s.trim());
            }
        }
        return out;
    }

    /** Danh sách -> chuỗi "a,b,c"; bỏ phần tử null/rỗng. Ngược lại của split. */
    static String join(java.util.List<String> items) {
        if (items == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (String s : items) {
            if (s == null || s.trim().isEmpty()) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append(',');
            }
            sb.append(s.trim());
        }
        return sb.toString();
    }

    // Null hoặc chỉ toàn khoảng trắng.
    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    // "null to zero-length": null thành chuỗi rỗng.
    private static String nz(String s) {
        return s == null ? "" : s;
    }
}
