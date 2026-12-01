package com.roamroots.app.mascot.data;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "mascot_dialogues")
public class MascotDialogueEntity {
    @PrimaryKey @NonNull public String event = "";
    @NonNull public String text = "";
}
