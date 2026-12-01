package com.roamroots.app.catalog.domain;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * Một địa điểm trong danh mục dùng chung của app (bản đồ, hộ chiếu, AI Planner đều đọc bảng này).
 * Bất biến: dữ liệu chỉ đổi qua đồng bộ danh mục, không đổi trong lúc chạy.
 */
// Dùng mẫu Builder (xem Place.builder(id)): hàm dựng private, mọi field final nên không thể sửa sau khi
// tạo. equals/hashCode theo id.
public final class Place {
    // Mã địa điểm (duy nhất).
    private final String id;
    // Tên.
    private final String name;
    // Mã khu vực.
    private final String zoneId;
    // Nhóm địa điểm (ăn uống, lịch sử...).
    private final String category;
    // Các thẻ mô tả thêm.
    private final Set<String> tags;
    // Vĩ độ.
    private final double latitude;
    // Kinh độ.
    private final double longitude;
    // Điểm đánh giá.
    private final float rating;
    private final int priceLevel;     // 1 (rẻ) .. 3 (đắt)
    private final long entryFee;      // VNĐ mỗi người, 0 nếu miễn phí
    private final int visitMinutes;   // thời gian tham quan gợi ý
    // Địa chỉ ảnh.
    private final String imageUrl;
    private final String description;
    // Còn hoạt động hay đã ẩn.
    private final boolean active;

    // Chỉ Builder gọi được. Tags được sao chép vào tập không sửa được.
    private Place(Builder b) {
        this.id = b.id;
        this.name = b.name;
        this.zoneId = b.zoneId;
        this.category = b.category;
        this.tags = Collections.unmodifiableSet(new HashSet<>(b.tags));
        this.latitude = b.latitude;
        this.longitude = b.longitude;
        this.rating = b.rating;
        this.priceLevel = b.priceLevel;
        this.entryFee = b.entryFee;
        this.visitMinutes = b.visitMinutes;
        this.imageUrl = b.imageUrl;
        this.description = b.description;
        this.active = b.active;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getZoneId() { return zoneId; }
    public String getCategory() { return category; }
    public Set<String> getTags() { return tags; }
    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
    public float getRating() { return rating; }
    public int getPriceLevel() { return priceLevel; }
    public long getEntryFee() { return entryFee; }
    public int getVisitMinutes() { return visitMinutes; }
    public String getImageUrl() { return imageUrl; }
    /** Đoạn giới thiệu ngắn; rỗng nếu chưa có. */
    public String getDescription() { return description; }
    public boolean isActive() { return active; }

    // Có phải điểm ẩm thực không (so nhóm với hằng Categories.FOOD).
    public boolean isFood() {
        return Categories.FOOD.equals(category);
    }

    // Hai địa điểm bằng nhau khi cùng id.
    @Override
    public boolean equals(Object o) {
        return o instanceof Place && id.equals(((Place) o).id);
    }

    // Nhất quán với equals.
    @Override
    public int hashCode() {
        return id.hashCode();
    }

    // Chỉ in id, gọn cho nhật ký.
    @Override
    public String toString() {
        return "Place{" + id + "}";
    }

    /** Bắt đầu dựng một địa điểm với id bắt buộc. */
    public static Builder builder(String id) {
        return new Builder(id);
    }

    /** Builder để dựng Place trong mapper và unit test mà không phải nhớ thứ tự 13 tham số. */
    // Các giá trị mặc định hợp lý: nhóm check-in, mức giá 1, tham quan 60 phút, còn hoạt động. Mỗi hàm
    // setter trả về chính Builder để nối chuỗi.
    public static final class Builder {
        // Mã (bắt buộc).
        private final String id;
        private String name = "";
        private String zoneId = "";
        private String category = Categories.CHECKIN;
        // Tập thẻ đang gom.
        private final Set<String> tags = new HashSet<>();
        private double latitude;
        private double longitude;
        private float rating = 0f;
        private int priceLevel = 1;
        private long entryFee = 0;
        private int visitMinutes = 60;
        private String imageUrl = "";
        private String description = "";
        private boolean active = true;

        // Private: tạo qua Place.builder(id).
        private Builder(String id) { this.id = id; }

        public Builder name(String v) { this.name = v; return this; }
        public Builder zoneId(String v) { this.zoneId = v; return this; }
        public Builder category(String v) { this.category = v; return this; }
        // Thay toàn bộ các thẻ.
        public Builder tags(Set<String> v) { this.tags.clear(); this.tags.addAll(v); return this; }
        // Thêm một thẻ.
        public Builder tag(String v) { this.tags.add(v); return this; }
        // Đặt vĩ độ và kinh độ cùng lúc.
        public Builder location(double lat, double lng) { this.latitude = lat; this.longitude = lng; return this; }
        public Builder rating(float v) { this.rating = v; return this; }
        public Builder priceLevel(int v) { this.priceLevel = v; return this; }
        public Builder entryFee(long v) { this.entryFee = v; return this; }
        public Builder visitMinutes(int v) { this.visitMinutes = v; return this; }
        public Builder imageUrl(String v) { this.imageUrl = v; return this; }
        // Mô tả; null được đổi thành chuỗi rỗng.
        public Builder description(String v) { this.description = v == null ? "" : v; return this; }
        public Builder active(boolean v) { this.active = v; return this; }

        // Tạo đối tượng Place cuối cùng.
        public Place build() { return new Place(this); }
    }
}
