package com.roamroots.app.core.db.entity;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;

/** Huy hiệu đã mở của một tài khoản. Khóa chính (userId, badgeKey): mỗi tài khoản mở một huy hiệu tối đa một lần. */
@Entity(tableName = "badges",
        primaryKeys = {"userId", "badgeKey"},
        foreignKeys = @ForeignKey(entity = StampEntity.class, parentColumns = "id",
                childColumns = "stampId", onDelete = ForeignKey.CASCADE),
        indices = {@Index("stampId")})
public class BadgeEntity {
    @ColumnInfo(defaultValue = "0")
    public int userId;
    @NonNull
    public String badgeKey = "";
    @NonNull
    public String stampId = "";
    public long unlockedAt;
}
