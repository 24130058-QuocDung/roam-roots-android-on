package com.roamroots.app.planner.data.local;

import androidx.room.Embedded;
import androidx.room.Relation;

import com.roamroots.app.catalog.data.PlaceEntity;

/** Một dòng đọc ra: mục lịch trình kèm địa điểm đầy đủ (kết quả ghép bảng). */
public class ScheduleItemWithPlace {
    @Embedded
    public ScheduleItemEntity item;

    @Relation(parentColumn = "placeId", entityColumn = "id")
    public PlaceEntity place;
}
