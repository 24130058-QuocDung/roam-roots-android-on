package com.roamroots.app.db;

import android.content.Context;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

import com.roamroots.app.account.data.User;
import com.roamroots.app.account.data.UserDao;
import com.roamroots.app.catalog.data.InterestDao;
import com.roamroots.app.catalog.data.InterestEntity;
import com.roamroots.app.catalog.data.PlaceDao;
import com.roamroots.app.catalog.data.PlaceEntity;
import com.roamroots.app.core.db.dao.BadgeDao;
import com.roamroots.app.core.db.dao.StampDao;
import com.roamroots.app.core.db.entity.BadgeEntity;
import com.roamroots.app.core.db.entity.StampEntity;
import com.roamroots.app.mascot.data.MascotDialogueDao;
import com.roamroots.app.mascot.data.MascotDialogueEntity;
import com.roamroots.app.planner.data.local.ItineraryDao;
import com.roamroots.app.planner.data.local.ItineraryEntity;
import com.roamroots.app.planner.data.local.ScheduleItemEntity;

/**
 * Cơ sở dữ liệu duy nhất của app. Thêm entity và DAO mới vào đúng khai báo này và tăng version;
 * không tạo thêm file Room thứ hai vì khóa ngoại không đi qua được giữa hai cơ sở dữ liệu.
 *
 * <p>Version 3 -> 4: thêm bảng users (tài khoản, chức năng 6 và 7).</p>
 * <p>Version 4 -> 5: stamps, badges, itineraries có userId, mỗi tài khoản một hộ chiếu và lịch sử riêng
 * (xem {@link Migrations#MIGRATION_4_5}).</p>
 *
 * <p>Version 6 -> 7: thêm bảng mascot_dialogues cho Bé Méo (xem {@link Migrations#MIGRATION_6_7}).</p>
 *
 * <p>Khi đổi schema: tăng version và viết Migration trong {@link Migrations}, thêm test trong androidTest.
 * Không dùng fallbackToDestructiveMigration() cho phiên bản đã có người dùng.</p>
 */
@Database(entities = {PlaceEntity.class, InterestEntity.class, ItineraryEntity.class,
        ScheduleItemEntity.class, StampEntity.class, BadgeEntity.class, User.class, MascotDialogueEntity.class}, version = 7, exportSchema = true)
public abstract class AppDatabase extends RoomDatabase {
    public abstract PlaceDao placeDao();

    public abstract InterestDao interestDao();

    public abstract ItineraryDao itineraryDao();

    public abstract StampDao stampDao();

    public abstract BadgeDao badgeDao();

    public abstract UserDao userDao();

    public abstract MascotDialogueDao mascotDialogueDao();

    public static AppDatabase create(Context context) {
        return Room.databaseBuilder(context, AppDatabase.class, "roamroots.db")
                .addMigrations(Migrations.MIGRATION_4_5, Migrations.MIGRATION_5_6, Migrations.MIGRATION_6_7)
                .fallbackToDestructiveMigrationFrom(1, 2, 3)
                .build();
    }
}
