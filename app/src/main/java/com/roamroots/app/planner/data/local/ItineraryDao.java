package com.roamroots.app.planner.data.local;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Transaction;

import java.util.List;

/** Truy vấn lịch trình. Là lớp trừu tượng (không phải interface) để có phương thức @Transaction. */
// Room tự sinh phần cài đặt cho các hàm @Query/@Insert.
@Dao
public abstract class ItineraryDao {

    // Chèn phần đầu lịch trình.
    @Insert
    protected abstract void insertItinerary(ItineraryEntity itinerary);

    // Chèn cả lô điểm dừng.
    @Insert
    protected abstract void insertItems(List<ScheduleItemEntity> items);

    /** Chèn lịch trình cùng mọi mục trong MỘT transaction: lỗi ở đâu cũng hoàn tác toàn bộ. */
    @Transaction
    public void insertItineraryWithItems(ItineraryEntity itinerary, List<ScheduleItemEntity> items) {
        insertItinerary(itinerary);
        insertItems(items);
    }

    /** Lọc theo userId: tài khoản khác không mở được lịch trình của người khác dù biết id. */
    @Query("SELECT * FROM itineraries WHERE id = :id AND userId = :userId")
    public abstract LiveData<ItineraryEntity> observeItinerary(String id, int userId);

    // @Transaction để Room nạp phần địa điểm kèm theo (quan hệ) trong cùng một giao dịch, tránh đọc dữ
    // liệu nửa cũ nửa mới. Sắp theo ngày rồi thứ tự trong ngày.
    @Transaction
    @Query("SELECT * FROM schedule_items WHERE itineraryId = :id ORDER BY dayNumber, orderInDay")
    public abstract LiveData<List<ScheduleItemWithPlace>> observeItems(String id);

    // Mới nhất lên đầu (createdAt giảm dần).
    @Query("SELECT * FROM itineraries WHERE userId = :userId ORDER BY createdAt DESC")
    public abstract LiveData<List<ItineraryEntity>> observeAll(int userId);

    /** Số lịch trình đã lưu của tài khoản, để hiện ở Hồ sơ. */
    @Query("SELECT COUNT(*) FROM itineraries WHERE userId = :userId")
    public abstract LiveData<Integer> observeItineraryCount(int userId);

    // Xóa kèm điều kiện userId để không thể xóa lịch trình của người khác.
    @Query("DELETE FROM itineraries WHERE id = :id AND userId = :userId")
    public abstract void deleteById(String id, int userId);
}
