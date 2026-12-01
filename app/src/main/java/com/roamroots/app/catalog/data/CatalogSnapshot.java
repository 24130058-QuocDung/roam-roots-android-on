package com.roamroots.app.catalog.data;

import java.util.ArrayList;
import java.util.List;

/**
 * Một bản danh mục đọc từ một nguồn (file JSON trong assets, hoặc từ xa). Là DTO cho Gson,
 * không đi lên Domain. Trường để public và không đổi tên vì Gson đọc bằng reflection.
 *
 * <p>{@code version} tăng mỗi khi nội dung đổi; CatalogSync bỏ qua bản có version không mới hơn
 * bản đã áp dụng, nên chạy lại nhiều lần vẫn an toàn.</p>
 */
public class CatalogSnapshot {
    public int version;
    public List<PlaceRecord> places = new ArrayList<>();
    public List<InterestRecord> interests = new ArrayList<>();

    public static class PlaceRecord {
        public String id;
        public String name;
        public String zoneId;
        public String category;
        public List<String> tags = new ArrayList<>();
        public double latitude;
        public double longitude;
        public float rating;
        public int priceLevel = 1;
        public long entryFee;
        public int visitMinutes = 60;
        public String imageUrl = "";
        public String imageRef = "";
        /** Đoạn giới thiệu ngắn về địa điểm. */
        public String description = "";
        /** true = cho phép đóng dấu hộ chiếu. */
        public boolean stampable = false;
        /** false = ẩn địa điểm khỏi mọi chức năng (ví dụ đóng cửa) mà không xóa dữ liệu. */
        public boolean active = true;
    }

    public static class InterestRecord {
        public String id;
        public String label;
        public List<String> categories = new ArrayList<>();
        public int sortOrder;
    }
}
