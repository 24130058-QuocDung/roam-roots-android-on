package com.roamroots.app.core.model;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * Địa điểm ở dạng Domain mà chức năng Hộ chiếu dùng (đủ trường để đóng dấu: có imageRef, isStampable).
 * Dữ liệu gốc nằm ở bảng places của catalog; lớp này chỉ là bản chiếu bất biến.
 */
// Bất biến: mọi field là final, không có setter, nên truyền giữa các luồng an toàn.
// Hai địa điểm coi là bằng nhau khi cùng id (xem equals).
public final class PassportPlace {
    // Mã địa điểm (khóa chính trong bảng places).
    private final String id;
    // Tên hiển thị.
    private final String name;
    // Tên không dấu để tìm kiếm.
    private final String nameNoAccent;
    // Mã khu vực chứa địa điểm.
    private final String zoneId;
    // Nhóm địa điểm (ăn uống, lịch sử...).
    private final String category;
    // Các thẻ mô tả thêm.
    private final Set<String> tags;
    // Vĩ độ.
    private final double latitude;
    // Kinh độ.
    private final double longitude;
    // Điểm đánh giá 0 đến 5.
    private final float rating;
    // Mức giá 1 (rẻ) đến 3 (đắt).
    private final int priceLevel;
    // Phí vào cổng mỗi người (VNĐ), 0 là miễn phí.
    private final long entryFee;
    // Thời gian tham quan gợi ý (phút).
    private final int visitMinutes;
    // Tên tài nguyên ảnh của địa điểm (dùng cho con dấu).
    private final String imageRef;
    // Có thể đóng dấu hộ chiếu không.
    private final boolean stampable;
    // Còn hoạt động; địa điểm bị ẩn thì không hiện trong danh sách chờ.
    private final boolean active;

    // Hàm dựng nhận đủ các trường.
    public PassportPlace(String id, String name, String nameNoAccent, String zoneId, String category,
                 Set<String> tags, double latitude, double longitude, float rating, int priceLevel,
                 long entryFee, int visitMinutes, String imageRef, boolean stampable, boolean active) {
        this.id = id;
        this.name = name;
        this.nameNoAccent = nameNoAccent;
        this.zoneId = zoneId;
        this.category = category;
        // Sao chép tags vào tập không sửa được; null thành tập rỗng. Sao chép để người gọi đổi tập gốc
        // cũng không ảnh hưởng đối tượng này.
        this.tags = tags == null ? Collections.<String>emptySet()
                : Collections.unmodifiableSet(new HashSet<>(tags));
        this.latitude = latitude;
        this.longitude = longitude;
        this.rating = rating;
        this.priceLevel = priceLevel;
        this.entryFee = entryFee;
        this.visitMinutes = visitMinutes;
        this.imageRef = imageRef;
        this.stampable = stampable;
        this.active = active;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getNameNoAccent() { return nameNoAccent; }
    public String getZoneId() { return zoneId; }
    public String getCategory() { return category; }
    public Set<String> getTags() { return tags; }
    public boolean hasTag(String tag) { return tags != null && tags.contains(tag); }
    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
    public float getRating() { return rating; }
    public int getPriceLevel() { return priceLevel; }
    public long getEntryFee() { return entryFee; }
    public int getVisitMinutes() { return visitMinutes; }
    public String getImageRef() { return imageRef; }
    public boolean isStampable() { return stampable; }
    public boolean isActive() { return active; }

    // So sánh theo id: cùng địa điểm thì bằng nhau dù các trường khác khác (ví dụ khác phiên bản dữ
    // liệu).
    @Override
    public boolean equals(Object o) {
        return o instanceof PassportPlace && id.equals(((PassportPlace) o).id);
    }

    // Phải nhất quán với equals: băm theo id.
    @Override
    public int hashCode() {
        return id.hashCode();
    }
}
