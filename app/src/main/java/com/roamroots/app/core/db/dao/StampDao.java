package com.roamroots.app.core.db.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.roamroots.app.catalog.data.PlaceEntity;
import com.roamroots.app.core.db.entity.StampEntity;
import com.roamroots.app.core.db.relation.PassportEntryRow;
import com.roamroots.app.core.db.relation.StampStatRow;

import java.util.List;

@Dao
public interface StampDao {

    /** OR IGNORE + UNIQUE(userId, placeId): trả -1 nếu tài khoản này đã có con dấu ở địa điểm đó. Gọi ở luồng nền. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    long insertStamp(StampEntity stamp);

    /** Điểm chờ của một tài khoản: đóng dấu được, đang hoạt động, chưa có dấu. Room phát lại mỗi khi places hoặc stamps đổi. */
    @Query("SELECT * FROM places WHERE isStampable = 1 AND isActive = 1 "
            + "AND id NOT IN (SELECT placeId FROM stamps WHERE userId = :userId) ORDER BY id")
    LiveData<List<PlaceEntity>> queryPendingPlaces(int userId);

    /** Sổ hộ chiếu: mỗi địa điểm đóng dấu được một dòng; địa điểm đã ngừng hoạt động vẫn hiện nếu đã có dấu. */
    @Query("SELECT p.*, s.id AS stampId, s.stampedAt AS stampedAt, s.isRevealed AS isRevealed, "
            + "s.latitude AS stampLat, s.longitude AS stampLng, s.accuracy AS stampAccuracy "
            + "FROM places p LEFT JOIN stamps s ON s.placeId = p.id AND s.userId = :userId "
            + "WHERE p.isStampable = 1 AND (p.isActive = 1 OR s.id IS NOT NULL) "
            + "ORDER BY p.zoneId, p.id")
    LiveData<List<PassportEntryRow>> queryPassportEntries(int userId);

    /** Số con dấu chưa xem (cho chấm than ở Home). */
    @Query("SELECT COUNT(*) FROM stamps WHERE userId = :userId AND isRevealed = 0")
    LiveData<Integer> queryUnrevealedCount(int userId);

    /** Thống kê cho BadgePolicy. Chạy trong transaction đóng dấu. */
    @Query("SELECT p.zoneId AS zoneId, p.category AS category, COUNT(*) AS cnt "
            + "FROM stamps s JOIN places p ON p.id = s.placeId WHERE s.userId = :userId "
            + "GROUP BY p.zoneId, p.category")
    List<StampStatRow> statsForBadges(int userId);

    @Query("SELECT COUNT(*) FROM places WHERE isStampable = 1 AND isActive = 1")
    int queryTotalStampable();

    /** isRevealed: 1 là đã xem, 0 là chưa. */
    @Query("UPDATE stamps SET isRevealed = :isRevealed WHERE userId = :userId AND id IN (:stampIds)")
    void updateIsRevealed(int userId, List<String> stampIds, int isRevealed);

    @Query("SELECT COUNT(*) FROM stamps WHERE userId = :userId")
    int countAll(int userId);

    /** Số con dấu đã đóng của tài khoản, để hiện ở Hồ sơ. */
    @Query("SELECT COUNT(*) FROM stamps WHERE userId = :userId")
    LiveData<Integer> observeStampCount(int userId);

    /** Xóa con dấu của MỘT tài khoản (huy hiệu đi kèm bị xóa theo khóa ngoại CASCADE). */
    @Query("DELETE FROM stamps WHERE userId = :userId")
    void deleteAll(int userId);
    @Query("SELECT placeId FROM stamps WHERE userId = :userId")
    List<String> stampedPlaceIds(int userId);
}
