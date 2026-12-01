package com.roamroots.app.catalog.data;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/** Bảng interests: các sở thích hiện trên form. Thêm sở thích mới = thêm một dòng. */
@Entity(tableName = "interests")
public class InterestEntity {
    @PrimaryKey
    @NonNull
    public String id = "";
    public String label;
    /** Các nhóm danh mục mà sở thích này kéo vào, nối bằng dấu phẩy. */
    public String categoryIds;
    public int sortOrder;
    public String origin;
}
