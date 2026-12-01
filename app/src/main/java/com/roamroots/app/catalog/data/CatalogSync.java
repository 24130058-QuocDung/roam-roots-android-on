package com.roamroots.app.catalog.data;

import android.content.SharedPreferences;

import androidx.room.RoomDatabase;

import java.io.IOException;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Hợp nhất một {@link CatalogSource} vào Room. Đây là cơ chế làm cho DANH MỤC ĐỊA ĐIỂM THAY ĐỔI ĐƯỢC
 * mà không phát hành lại app: sửa file/nguồn, tăng {@code version}, lần chạy sau tự áp dụng.
 *
 * <ul>
 *   <li><b>Idempotent:</b> version không mới hơn bản đã áp dụng thì bỏ qua.</li>
 *   <li><b>Upsert theo id:</b> sửa tên, tọa độ, giá... đều được; id giữ nguyên nên con dấu hộ chiếu và
 *       lịch trình cũ vẫn đúng.</li>
 *   <li><b>Xóa mềm:</b> địa điểm của nguồn này mà không còn trong bản mới bị đặt isActive = false (không
 *       xóa cứng).</li>
 *   <li><b>Một transaction:</b> lỗi giữa chừng thì không để lại danh mục dở dang.</li>
 *   <li><b>Bỏ dòng hỏng:</b> bản ghi sai dữ liệu bị bỏ qua và được đếm, không làm hỏng cả lần đồng bộ.</li>
 * </ul>
 * CHẠY Ở LUỒNG NỀN (gọi từ Application.onCreate qua AppExecutors).
 */
public class CatalogSync {
    private static final int CHUNK = 500; // SQLite giới hạn số biến trong mệnh đề IN

    /** Kết quả một lần đồng bộ, để ghi log. */
    public static final class Result {
        public final boolean applied;
        public final int upserted;
        public final int deactivated;
        public final int skippedInvalid;

        Result(boolean applied, int upserted, int deactivated, int skippedInvalid) {
            this.applied = applied;
            this.upserted = upserted;
            this.deactivated = deactivated;
            this.skippedInvalid = skippedInvalid;
        }
    }

    private final RoomDatabase db;
    private final PlaceDao placeDao;
    private final InterestDao interestDao;
    private final SharedPreferences prefs;
    private final Clock clock;

    public CatalogSync(RoomDatabase db, PlaceDao placeDao, InterestDao interestDao,
                       SharedPreferences prefs, Clock clock) {
        this.db = db;
        this.placeDao = placeDao;
        this.interestDao = interestDao;
        this.prefs = prefs;
        this.clock = clock;
    }

    public Result sync(final CatalogSource source) throws IOException {
        final CatalogSnapshot snapshot = source.load();
        final String versionKey = "catalog_version_" + source.id();
        // Bảng places rỗng (ví dụ DB vừa bị tạo lại khi nâng version Room) thì nạp lại dù prefs đã ghi version.
        if (snapshot.version <= prefs.getInt(versionKey, 0) && placeDao.count() > 0) {
            return new Result(false, 0, 0, 0);
        }

        final String origin = source.id();
        final long now = clock.millis();
        final List<PlaceEntity> places = new ArrayList<>();
        final Set<String> incomingIds = new HashSet<>();
        int skipped = 0;
        for (CatalogSnapshot.PlaceRecord r : snapshot.places) {
            PlaceEntity e = PlaceMapper.toEntity(r, origin, now);
            if (e == null) {
                skipped++;
            } else if (incomingIds.add(e.id)) {
                places.add(e);
            }
        }
        final List<InterestEntity> interests = new ArrayList<>();
        for (CatalogSnapshot.InterestRecord r : snapshot.interests) {
            InterestEntity e = PlaceMapper.toEntity(r, origin);
            if (e == null) {
                skipped++;
            } else {
                interests.add(e);
            }
        }

        final int[] deactivated = {0};
        db.runInTransaction(new Runnable() {
            @Override
            public void run() {
                placeDao.upsertAll(places);
                interestDao.upsertAll(interests);
                List<String> missing = new ArrayList<>();
                for (String id : placeDao.activeIdsByOrigin(origin)) {
                    if (!incomingIds.contains(id)) {
                        missing.add(id);
                    }
                }
                for (int i = 0; i < missing.size(); i += CHUNK) {
                    placeDao.deactivate(missing.subList(i, Math.min(i + CHUNK, missing.size())), now);
                }
                deactivated[0] = missing.size();
            }
        });
        // Ghi version SAU khi transaction thành công: lỗi thì lần sau thử lại.
        prefs.edit().putInt(versionKey, snapshot.version).apply();
        return new Result(true, places.size(), deactivated[0], skipped);
    }
}
