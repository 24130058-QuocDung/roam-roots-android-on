package com.roamroots.app.planner.data.local;

import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

import com.roamroots.app.catalog.data.PlaceEntity;

/**
 * Bảng schedule_items: một điểm trong một ngày. CHỈ lưu placeId, không sao chép dữ liệu địa điểm,
 * nên sửa danh mục (đổi tọa độ, tên...) được phản ánh ngay trong lịch trình cũ.
 *
 * <p>Xóa lịch trình thì các mục xóa theo (CASCADE). Địa điểm thì RESTRICT: không thể xóa cứng một địa
 * điểm còn được lịch trình dùng, đúng với quy ước chỉ ẩn bằng isActive.</p>
 */
@Entity(tableName = "schedule_items",
        foreignKeys = {
                @ForeignKey(entity = ItineraryEntity.class, parentColumns = "id",
                        childColumns = "itineraryId", onDelete = ForeignKey.CASCADE),
                @ForeignKey(entity = PlaceEntity.class, parentColumns = "id",
                        childColumns = "placeId", onDelete = ForeignKey.RESTRICT)},
        indices = {@Index("itineraryId"), @Index("placeId")})
public class ScheduleItemEntity {
    @PrimaryKey(autoGenerate = true)
    public long id;
    public String itineraryId;
    public int dayNumber;
    public int orderInDay;
    /** 0 Sáng, 1 Trưa, 2 Chiều, 3 Tối: lưu số để sắp theo thời gian, không sắp theo chữ cái. */
    public int timeSlot;
    public int arrivalMinutes;
    public String placeId;
    // Chặng từ điểm trước; null ở điểm đầu ngày.
    public Double legDistanceM;
    public Integer legDurationMin;
    public Double legCost;
    public String legMode;
}
