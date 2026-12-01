package com.roamroots.app.planner.data.local;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * Bảng itineraries. Ngày lưu dạng số ngày kể từ epoch (LocalDate.toEpochDay) để so sánh/sắp xếp đúng.
 * KHÔNG có cột ngân sách: ngân sách tính khi hiển thị từ totalBudget, nên không lỗi thời.
 */
@Entity(tableName = "itineraries", indices = {@Index("userId")})
public class ItineraryEntity {
    @PrimaryKey
    @NonNull
    public String id = "";
    /** Chủ sở hữu (users.userId): mỗi tài khoản chỉ thấy lịch trình của mình. */
    @ColumnInfo(defaultValue = "0")
    public int userId;
    public String title;
    /** Mã khu vực nối bằng dấu phẩy; rỗng = toàn thành phố. */
    public String zoneIds;
    public long startEpochDay;
    public long endEpochDay;
    public int travelers;
    public long totalBudget;
    public boolean hasLodging;
    public String style;
    public String source;
    public long createdAt;
}
