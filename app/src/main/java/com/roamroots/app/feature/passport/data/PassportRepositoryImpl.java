package com.roamroots.app.feature.passport.data;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.roamroots.app.account.data.SessionManager;
import com.roamroots.app.core.util.LiveDataMap;
import com.roamroots.app.db.AppDatabase;
import com.roamroots.app.core.db.dao.BadgeDao;
import com.roamroots.app.core.db.dao.StampDao;
import com.roamroots.app.core.db.entity.BadgeEntity;
import com.roamroots.app.core.db.entity.StampEntity;
import com.roamroots.app.core.db.mapper.PassportPlaceMapper;
import com.roamroots.app.core.model.PassportPlace;
import com.roamroots.app.feature.passport.domain.BadgePolicy;
import com.roamroots.app.feature.passport.domain.PassportRepository;
import com.roamroots.app.feature.passport.domain.model.Badge;
import com.roamroots.app.feature.passport.domain.model.PassportEntry;
import com.roamroots.app.feature.passport.domain.model.StampResult;
import com.roamroots.app.feature.passport.domain.model.StampStats;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * Bản cài đặt PassportRepository dùng Room. Giữ tính nguyên tử của việc đóng dấu và xét huy hiệu.
 * Mọi dữ liệu thuộc về tài khoản đang đăng nhập: userId đọc từ {@link SessionManager} mỗi lần gọi, nên các
 * tài khoản có hộ chiếu riêng. Màn hình và Service được tạo lại sau mỗi lần đăng nhập nên luôn gọi với userId mới.
 */
@Singleton
public class PassportRepositoryImpl implements PassportRepository {
    // Cơ sở dữ liệu, dùng để mở transaction.
    private final AppDatabase db;
    // Truy vấn con dấu.
    private final StampDao stampDao;
    // Truy vấn huy hiệu.
    private final BadgeDao badgeDao;
    // Luật mở khóa huy hiệu (Domain).
    private final BadgePolicy badgePolicy;
    // Cho biết tài khoản đang đăng nhập.
    private final SessionManager session;

    @Inject
    public PassportRepositoryImpl(AppDatabase db, BadgePolicy badgePolicy, SessionManager session) {
        this.db = db;
        this.stampDao = db.stampDao();
        this.badgeDao = db.badgeDao();
        this.badgePolicy = badgePolicy;
        this.session = session;
    }

    // Điểm còn chờ của tài khoản hiện tại. LiveDataMap đổi Entity sang Domain mỗi lần Room phát.
    @Override
    public LiveData<List<PassportPlace>> observePendingPlaces() {
        return LiveDataMap.map(stampDao.queryPendingPlaces(session.getUserId()), entities -> PassportPlaceMapper.toDomain(entities));
    }

    // Mọi điểm đóng dấu được, kèm con dấu của tài khoản hiện tại nếu có.
    @Override
    public LiveData<List<PassportEntry>> observePassportEntries() {
        return LiveDataMap.map(stampDao.queryPassportEntries(session.getUserId()), rows -> PassportMapper.toEntries(rows));
    }

    // Số con dấu chưa xem animation (cho chấm đỏ).
    @Override
    public LiveData<Integer> observeUnrevealedCount() {
        return stampDao.queryUnrevealedCount(session.getUserId());
    }

    // Huy hiệu đã mở của tài khoản hiện tại, mới nhất trước.
    @Override
    public LiveData<List<Badge>> observeUnlockedBadges() {
        return LiveDataMap.map(badgeDao.queryUnlockedBadges(session.getUserId()), entities -> PassportMapper.toBadges(entities));
    }

    /**
     * Tên khu vực hiển thị. Hiện là danh sách cố định cho 4 khu; khi có bảng zones hoặc
     * zones_hcm.geojson thì đọc từ đó. zoneId phải trùng zoneId trong places_hcm.json.
     */
    // LinkedHashMap giữ đúng thứ tự khu. Trả MutableLiveData tĩnh vì danh sách không đổi.
    @Override
    public LiveData<Map<String, String>> observeZoneNames() {
        // Bảng mã khu -> tên khu hiển thị.
        Map<String, String> names = new LinkedHashMap<>();
        names.put("trung-tam", "Khu trung tâm");
        names.put("cho-lon", "Chợ Lớn");
        names.put("binh-thanh", "Bình Thạnh");
        names.put("thu-duc", "Thủ Đức");
        return new MutableLiveData<>(names);
    }

    /**
     * Một transaction: chèn con dấu (OR IGNORE, UNIQUE userId + placeId), xét huy hiệu bằng BadgePolicy (Domain),
     * chèn huy hiệu. Lỗi ở bất kỳ bước nào thì Room hoàn tác tất cả.
     */
    // Quy trình trong MỘT transaction: tạo con dấu -> chèn (trùng thì trả "đã có") -> thống kê -> xét
    // huy hiệu mới -> chèn huy hiệu -> trả kết quả. Lỗi ở bất kỳ bước nào thì Room hoàn tác tất cả nên
    // không bao giờ có dấu mà thiếu huy hiệu.
    @Override
    public StampResult saveStamp(String placeId, double latitude, double longitude, float accuracy) {
        // Chốt userId một lần: cả transaction đóng dấu và xét huy hiệu thuộc về cùng một tài khoản.
        // Phải có người đăng nhập mới có hộ chiếu để ghi.
        if (!session.isLoggedIn()) {
            throw new IllegalStateException("Chưa đăng nhập, không thể đóng dấu");
        }
        // Chụp mã tài khoản một lần để nhất quán trong cả transaction.
        final int userId = session.getUserId();
        // Mở transaction; giá trị trả về của lambda là kết quả của hàm.
        return db.runInTransaction(() -> {
            // Cùng một mốc thời gian cho dấu và các huy hiệu mới.
            long now = System.currentTimeMillis();
            // Dựng bản ghi con dấu mới.
            StampEntity stamp = new StampEntity();
            // Mã ngẫu nhiên duy nhất.
            stamp.id = UUID.randomUUID().toString();
            stamp.userId = userId;
            stamp.placeId = placeId;
            stamp.stampedAt = now;
            stamp.latitude = latitude;
            stamp.longitude = longitude;
            stamp.accuracy = accuracy;
            // Mới đóng nên chưa xem animation; màn Hộ chiếu sẽ phát rồi mới đánh dấu đã xem.
            stamp.isRevealed = false;

            // Chèn với OR IGNORE: trả -1 nếu (userId, placeId) đã tồn tại.
            long rowId = stampDao.insertStamp(stamp);
            // Đã đóng dấu điểm này rồi: không thêm gì, không xét huy hiệu.
            if (rowId == -1L) {
                return StampResult.alreadyStamped();
            }

            // Thống kê số dấu theo khu và theo nhóm của tài khoản (đã gồm dấu vừa chèn).
            // Thống kê số dấu theo khu, theo nhóm và danh sách địa điểm đã đóng của tài khoản (đã gồm dấu vừa chèn).
            StampStats stats = PassportMapper.toStats(
                    stampDao.statsForBadges(userId),
                    stampDao.queryTotalStampable(),
                    new java.util.HashSet<>(stampDao.stampedPlaceIds(userId)));
            // Huy hiệu mới đủ điều kiện, loại những huy hiệu đã mở.
            List<String> newKeys = badgePolicy.evaluate(stats, badgeDao.unlockedKeys(userId));
            // Chỉ ghi khi có huy hiệu mới.
            if (!newKeys.isEmpty()) {
                List<BadgeEntity> badges = new ArrayList<>(newKeys.size());
                for (String key : newKeys) {
                    BadgeEntity b = new BadgeEntity();
                    b.userId = userId;
                    b.badgeKey = key;
                    // Gắn huy hiệu với con dấu đã mở ra nó (khóa ngoại CASCADE: xóa dấu thì mất huy
                    // hiệu).
                    b.stampId = stamp.id;
                    b.unlockedAt = now;
                    badges.add(b);
                }
                // Chèn cả lô.
                badgeDao.insertBadges(badges);
            }
            // Báo thành công kèm các huy hiệu mới.
            return StampResult.stamped(stamp.id, newKeys);
        });
    }

    // Ghi isRevealed = 1 cho các dấu đã được phát animation; chỉ tác động tới dấu của tài khoản hiện
    // tại.
    @Override
    public void markRevealed(List<String> stampIds) {
        if (stampIds == null || stampIds.isEmpty()) return;
        stampDao.updateIsRevealed(session.getUserId(), stampIds, 1);
    }
}
