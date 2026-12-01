package com.roamroots.app.core.db.relation;

import androidx.annotation.Nullable;
import androidx.room.Embedded;

import com.roamroots.app.catalog.data.PlaceEntity;

/** Một dòng kết quả LEFT JOIN places và stamps. Các cột stamp rỗng nghĩa là chưa đến. */
public class PassportEntryRow {
    @Embedded public PlaceEntity place;
    @Nullable public String stampId;
    @Nullable public Long stampedAt;
    @Nullable public Boolean isRevealed;
    @Nullable public Double stampLat;
    @Nullable public Double stampLng;
    @Nullable public Float stampAccuracy;
}
