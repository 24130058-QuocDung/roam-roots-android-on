package com.roamroots.app.catalog.data;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Query;
import androidx.room.Upsert;

import java.util.List;

@Dao
public interface InterestDao {
    @Query("SELECT * FROM interests ORDER BY sortOrder, id")
    LiveData<List<InterestEntity>> observeAll();

    @Query("SELECT * FROM interests ORDER BY sortOrder, id")
    List<InterestEntity> getAll();

    @Upsert
    void upsertAll(List<InterestEntity> interests);
}
