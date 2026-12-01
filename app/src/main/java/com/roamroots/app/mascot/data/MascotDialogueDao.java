package com.roamroots.app.mascot.data;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

@Dao
public interface MascotDialogueDao {
    @Query("SELECT text FROM mascot_dialogues WHERE event = :event LIMIT 1")
    String getText(String event);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void save(MascotDialogueEntity dialogue);
}
