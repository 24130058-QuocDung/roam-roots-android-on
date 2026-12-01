package com.roamroots.app.db;

import static org.junit.Assert.assertEquals;

import android.database.Cursor;

import androidx.room.testing.MigrationTestHelper;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.IOException;

/**
 * Kiểm thử chuỗi migration 4 -> 5 -> 6 trên SQLite thật của thiết bị.
 * Cần các tệp schema trong {@code app/schemas/com.roamroots.app.db.AppDatabase/4.json}, {@code 5.json}
 * và {@code 6.json} (Room tự sinh {@code 6.json} khi build lần đầu sau khi tăng version; nhớ commit tệp đó).
 */
@RunWith(AndroidJUnit4.class)
public class MigrationTest {
    private static final String DB_NAME = "migration-test";

    @Rule
    public MigrationTestHelper helper = new MigrationTestHelper(
            InstrumentationRegistry.getInstrumentation(), AppDatabase.class);

    // Hàm tiện ích thực thi câu truy vấn COUNT(*) và trả về số lượng dòng kết quả.
    private static long count(SupportSQLiteDatabase db, String sql) {
        try (Cursor c = db.query(sql)) {
            c.moveToFirst();
            return c.getLong(0);
        }
    }

    @Test
    public void legacyDataGoesToTheFirstAccountAndAccountsCanShareAPlace() throws IOException {
        // 1. Tạo cơ sở dữ liệu mẫu ở phiên bản 4 (chưa có userId ở stamps/badges/itineraries và chưa có firebaseUid ở users).
        SupportSQLiteDatabase db = helper.createDatabase(DB_NAME, 4);
        db.execSQL("INSERT INTO users (userId, name, email, passwordHash, status, phone, city, avatarUrl, travelTitle) "
                + "VALUES (3, 'A', 'a@x.com', 'h', 'ACTIVE', '', '', '', '')");
        db.execSQL("INSERT INTO users (userId, name, email, passwordHash, status, phone, city, avatarUrl, travelTitle) "
                + "VALUES (7, 'B', 'b@x.com', 'h', 'ACTIVE', '', '', '', '')");
        db.execSQL("INSERT INTO places (id, name, nameNoAccent, zoneId, category, tags, latitude, longitude, rating, "
                + "priceLevel, entryFee, visitMinutes, imageUrl, imageRef, description, isStampable, isActive, origin, updatedAt) "
                + "VALUES ('p1', 'P1', 'p1', 'trung-tam', 'HISTORY', '', 10.77, 106.69, 4.5, 1, 0, 60, '', '', '', 1, 1, 'seed', 0)");
        db.execSQL("INSERT INTO stamps (id, placeId, stampedAt, latitude, longitude, accuracy, isRevealed) "
                + "VALUES ('s1', 'p1', 1, 10.77, 106.69, 5, 1)");
        db.execSQL("INSERT INTO badges (badgeKey, stampId, unlockedAt) VALUES ('FIRST_STAMP', 's1', 10)");
        db.execSQL("INSERT INTO itineraries (id, title, zoneIds, startEpochDay, endEpochDay, travelers, totalBudget, "
                + "hasLodging, style, source, createdAt) VALUES ('i1', 't', '', 1, 2, 2, 100, 0, 'CAN_BANG', 'RULE', 5)");
        db.close();

        // 2. Chạy tuần tự MIGRATION_4_5 và MIGRATION_5_6 để nâng lên phiên bản 6 và đối chiếu schema với 6.json.
        db = helper.runMigrationsAndValidate(DB_NAME, 6, true,
                Migrations.MIGRATION_4_5, Migrations.MIGRATION_5_6);

        // 3. Kiểm tra dữ liệu từ bản 4 được gán đúng cho tài khoản đầu tiên (userId = 3).
        assertEquals(1, count(db, "SELECT COUNT(*) FROM stamps WHERE userId = 3"));
        assertEquals(1, count(db, "SELECT COUNT(*) FROM badges WHERE userId = 3 AND badgeKey = 'FIRST_STAMP'"));
        assertEquals(1, count(db, "SELECT COUNT(*) FROM itineraries WHERE userId = 3"));

        // 4. Kiểm tra MIGRATION_5_6: cột firebaseUid đã tồn tại trên bảng users, nhận giá trị NULL mặc định
        // cho tài khoản cũ và lưu được chuỗi UID khi liên kết với Firebase Authentication.
        db.execSQL("UPDATE users SET firebaseUid = 'fb-uid-3' WHERE userId = 3");
        assertEquals(1, count(db, "SELECT COUNT(*) FROM users WHERE firebaseUid = 'fb-uid-3'"));

        // 5. Tài khoản thứ hai đóng dấu cùng địa điểm: được phép vì ràng buộc UNIQUE tính theo từng tài khoản.
        db.execSQL("INSERT INTO stamps (id, placeId, stampedAt, latitude, longitude, accuracy, isRevealed, userId) "
                + "VALUES ('s2', 'p1', 2, 10.77, 106.69, 5, 0, 7)");
        assertEquals(2, count(db, "SELECT COUNT(*) FROM stamps WHERE placeId = 'p1'"));
        db.close();
    }
}