package com.roamroots.app.db;

import androidx.annotation.NonNull;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

/**
 * Các migration thật của {@link AppDatabase}. Không dùng fallbackToDestructiveMigration cho các phiên bản đã
 * phát hành: nâng version mà không có Migration thì app sẽ báo lỗi chứ không âm thầm xóa tài khoản, con dấu, lịch trình.
 */
public final class Migrations {
    private Migrations() { }

    /**
     * Version 4 sang 5: hộ chiếu và lịch trình thuộc về từng tài khoản.
     *
     * <ul>
     *   <li>stamps, itineraries: thêm cột userId; stamps đổi UNIQUE(placeId) thành UNIQUE(userId, placeId).</li>
     *   <li>badges: khóa chính đổi từ (badgeKey) sang (userId, badgeKey) nên phải dựng lại bảng. Bảng badges là
     *       bảng CON (khóa ngoại tới stamps) nên DROP nó không kéo theo xóa dữ liệu bảng khác.</li>
     *   <li>Dữ liệu cũ (từ bản chưa phân tài khoản) được gán cho tài khoản đầu tiên (userId nhỏ nhất) để không mất.
     *       Nếu chưa có tài khoản nào thì gán userId 0: không tài khoản nào khớp nên dòng đó không hiện ra, nhưng cũng không mất.</li>
     * </ul>
     */
    public static final Migration MIGRATION_4_5 = new Migration(4, 5) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            // stamps
            db.execSQL("ALTER TABLE `stamps` ADD COLUMN `userId` INTEGER NOT NULL DEFAULT 0");
            db.execSQL("UPDATE `stamps` SET `userId` = COALESCE((SELECT MIN(`userId`) FROM `users`), 0)");
            db.execSQL("DROP INDEX IF EXISTS `index_stamps_placeId`");
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_stamps_userId_placeId` ON `stamps` (`userId`, `placeId`)");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_stamps_placeId` ON `stamps` (`placeId`)");

            // itineraries
            db.execSQL("ALTER TABLE `itineraries` ADD COLUMN `userId` INTEGER NOT NULL DEFAULT 0");
            db.execSQL("UPDATE `itineraries` SET `userId` = COALESCE((SELECT MIN(`userId`) FROM `users`), 0)");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_itineraries_userId` ON `itineraries` (`userId`)");

            // badges: dựng lại với khóa chính (userId, badgeKey); userId lấy từ con dấu đã mở huy hiệu đó
            db.execSQL("CREATE TABLE `badges_new` (`userId` INTEGER NOT NULL DEFAULT 0, `badgeKey` TEXT NOT NULL, "
                    + "`stampId` TEXT NOT NULL, `unlockedAt` INTEGER NOT NULL, PRIMARY KEY(`userId`, `badgeKey`), "
                    + "FOREIGN KEY(`stampId`) REFERENCES `stamps`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )");
            db.execSQL("INSERT INTO `badges_new` (`userId`, `badgeKey`, `stampId`, `unlockedAt`) "
                    + "SELECT s.`userId`, b.`badgeKey`, b.`stampId`, b.`unlockedAt` "
                    + "FROM `badges` b JOIN `stamps` s ON s.`id` = b.`stampId`");
            db.execSQL("DROP TABLE `badges`");
            db.execSQL("ALTER TABLE `badges_new` RENAME TO `badges`");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_badges_stampId` ON `badges` (`stampId`)");
        }
    };
    public static final Migration MIGRATION_5_6 = new Migration(5, 6) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE `users` ADD COLUMN `firebaseUid` TEXT");
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_users_firebaseUid` ON `users` (`firebaseUid`)");
        }
    };

    /** Version 6 sang 7: thêm bảng lời thoại tùy chỉnh cho Bé Méo, không ảnh hưởng dữ liệu cũ. */
    public static final Migration MIGRATION_6_7 = new Migration(6, 7) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("CREATE TABLE IF NOT EXISTS `mascot_dialogues` (`event` TEXT NOT NULL, `text` TEXT NOT NULL, PRIMARY KEY(`event`))");
        }
    };
}
