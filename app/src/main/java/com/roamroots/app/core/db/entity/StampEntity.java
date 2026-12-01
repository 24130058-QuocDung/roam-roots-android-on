package com.roamroots.app.core.db.entity;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

import com.roamroots.app.catalog.data.PlaceEntity;

/**
 * Con dấu hộ chiếu của MỘT tài khoản. UNIQUE(userId, placeId): mỗi tài khoản chỉ đóng dấu một địa điểm một lần;
 * hai tài khoản khác nhau có hộ chiếu riêng. Chỉ số riêng cho placeId phục vụ khóa ngoại tới places.
 */
@Entity(tableName = "stamps",
        foreignKeys = @ForeignKey(entity = PlaceEntity.class, parentColumns = "id",
                childColumns = "placeId", onDelete = ForeignKey.RESTRICT),
        indices = {@Index(value = {"userId", "placeId"}, unique = true),
                @Index("placeId")})
public class StampEntity {
    @PrimaryKey
    @NonNull
    public String id = "";
    /** Chủ sở hữu (users.userId). Mặc định 0 chỉ để migration 4 sang 5 thêm cột được; code luôn ghi giá trị thật. */
    @ColumnInfo(defaultValue = "0")
    public int userId;
    @NonNull
    public String placeId = "";
    public long stampedAt;
    public double latitude;
    public double longitude;
    public float accuracy;
    /** false = người dùng chưa xem animation đóng dấu (hiện chấm than ở Home). */
    public boolean isRevealed;
}
