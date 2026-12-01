package com.roamroots.app.catalog.data;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Query;
import androidx.room.Upsert;

import java.util.List;

/**
 * Truy vấn bảng places. LƯU Ý QUAN TRỌNG: ghi danh mục bằng {@code @Upsert}, KHÔNG dùng
 * {@code OnConflictStrategy.REPLACE}. REPLACE là "xóa rồi thêm"; với khóa ngoại bật sẵn của Room nó sẽ
 * xóa dây chuyền (hoặc bị chặn) các mục lịch trình đang trỏ tới địa điểm đó.
 */
@Dao
public interface PlaceDao {
    @Query("SELECT * FROM places WHERE isActive = 1")
    List<PlaceEntity> findAllActive();

    /** Bản đồ (chức năng 1): tự phát lại khi danh mục đổi. */
    @Query("SELECT * FROM places WHERE isActive = 1 ORDER BY name")
    LiveData<List<PlaceEntity>> observeActive();

    @Query("SELECT * FROM places WHERE isActive = 1 AND zoneId IN (:zoneIds)")
    List<PlaceEntity> findActiveInZones(List<String> zoneIds);

    @Query("SELECT * FROM places WHERE id = :id")
    PlaceEntity findById(String id);

    @Upsert
    void upsertAll(List<PlaceEntity> places);

    @Query("SELECT id FROM places WHERE origin = :origin AND isActive = 1")
    List<String> activeIdsByOrigin(String origin);

    @Query("UPDATE places SET isActive = 0, updatedAt = :now WHERE id IN (:ids)")
    void deactivate(List<String> ids, long now);

    @Query("SELECT COUNT(*) FROM places")
    int count();
}
