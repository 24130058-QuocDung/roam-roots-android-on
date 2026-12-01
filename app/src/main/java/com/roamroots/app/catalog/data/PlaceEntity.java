package com.roamroots.app.catalog.data;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * Bảng places: danh mục địa điểm DÙNG CHUNG của app (bản đồ, hộ chiếu, AI Planner).
 *
 * <p>Cột {@code origin} cho biết dòng đến từ nguồn danh mục nào (seed trong app, từ xa, ...), nên nhiều
 * nguồn sống chung được và mỗi nguồn chỉ được vô hiệu hóa địa điểm của chính nó. Địa điểm KHÔNG BAO GIỜ
 * bị xóa cứng: chỉ đặt {@code isActive = false}, vì lịch trình cũ và con dấu hộ chiếu vẫn trỏ tới nó.</p>
 */
@Entity(tableName = "places", indices = {@Index("zoneId"), @Index("category")})
public class PlaceEntity {
    @PrimaryKey
    @NonNull
    public String id = "";
    public String name;
    /** Tên không dấu, dùng cho tìm kiếm của bản đồ. */
    public String nameNoAccent;
    public String zoneId;
    public String category;
    /** Các nhãn, nối bằng dấu phẩy. */
    public String tags;
    public double latitude;
    public double longitude;
    public float rating;
    public int priceLevel;
    public long entryFee;
    public int visitMinutes;
    public String imageUrl;
    /** Tên drawable của ảnh con dấu (ví dụ place_cho_ben_thanh). Rỗng thì dùng ảnh thay thế. */
    public String imageRef;
    /** Đoạn giới thiệu ngắn (1-2 câu) hiển thị ở lịch trình và hộ chiếu. */
    public String description;
    /** true = địa điểm cho phép đóng dấu hộ chiếu khi người dùng đến gần. */
    public boolean isStampable;
    public boolean isActive;
    public String origin;
    /** Thời điểm cập nhật gần nhất (epoch ms), để sau này hợp nhất theo "ghi sau thắng". */
    public long updatedAt;
}
