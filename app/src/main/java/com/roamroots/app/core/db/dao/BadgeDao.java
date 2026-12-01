package com.roamroots.app.core.db.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.roamroots.app.core.db.entity.BadgeEntity;

import java.util.List;

@Dao
public interface BadgeDao {
    /** OR IGNORE: huy hiệu đã mở (cùng userId, badgeKey) thì bỏ qua, không lỗi. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    void insertBadges(List<BadgeEntity> badges);

    @Query("SELECT * FROM badges WHERE userId = :userId ORDER BY unlockedAt DESC")
    LiveData<List<BadgeEntity>> queryUnlockedBadges(int userId);

    /** Số huy hiệu đã mở của tài khoản, để hiện ở Hồ sơ. */
    @Query("SELECT COUNT(*) FROM badges WHERE userId = :userId")
    LiveData<Integer> observeBadgeCount(int userId);

    @Query("SELECT badgeKey FROM badges WHERE userId = :userId")
    List<String> unlockedKeys(int userId);

    @Query("DELETE FROM badges WHERE userId = :userId")
    void deleteAll(int userId);
}
