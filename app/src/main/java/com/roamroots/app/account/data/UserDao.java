package com.roamroots.app.account.data;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

@Dao
public interface UserDao {
    @Query("SELECT * FROM users WHERE email = :email LIMIT 1")
    User findByEmail(String email);

    @Query("SELECT * FROM users WHERE firebaseUid = :uid LIMIT 1")
    User findByFirebaseUid(String uid);

    @Query("SELECT * FROM users WHERE userId = :id LIMIT 1")
    User findById(int id);

    @Query("SELECT * FROM users WHERE userId = :id LIMIT 1")
    LiveData<User> observeById(int id);

    @Insert
    long insert(User user);

    @Update
    void update(User user);
}