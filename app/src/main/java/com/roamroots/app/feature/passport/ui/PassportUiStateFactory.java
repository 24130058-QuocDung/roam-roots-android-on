package com.roamroots.app.feature.passport.ui;

import com.roamroots.app.core.model.PassportPlace;
import com.roamroots.app.feature.passport.domain.model.Badge;
import com.roamroots.app.feature.passport.domain.model.BadgeDef;
import com.roamroots.app.feature.passport.domain.model.PassportEntry;
import com.roamroots.app.feature.passport.domain.model.Stamp;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Đổi dữ liệu Domain thành PassportUiState: định dạng, nhóm theo khu vực, chia trang. Java thuần, test được. */
// Đầu vào: danh sách mục (điểm + con dấu nếu có), tên khu vực, huy hiệu đã mở, danh mục huy hiệu.
// Đầu ra: PassportUiState gồm các trang sổ hộ chiếu (mỗi trang tối đa 6 ô, nhóm theo khu), trang cần mở
// đầu tiên và cờ "có dấu chưa xem".
public final class PassportUiStateFactory {
    // Số ô tối đa trên một trang sổ.
    public static final int STAMPS_PER_PAGE = 6;

    private PassportUiStateFactory() {}

    /**
     * @param entries mọi điểm đóng dấu được, kèm con dấu nếu đã đóng
     * @param zoneNames bảng mã khu -> tên khu
     * @param badges các huy hiệu đã mở
     * @param catalog danh mục mọi huy hiệu (để lấy tên)
     * @return trạng thái giao diện hoàn chỉnh
     */
    public static PassportUiState create(List<PassportEntry> entries,
                                         Map<String, String> zoneNames,
                                         List<Badge> badges,
                                         List<BadgeDef> catalog) {
        // Bước 1: bảng tra định nghĩa huy hiệu theo khóa để lấy tên nhanh.
        Map<String, BadgeDef> defByKey = new HashMap<>();
        for (BadgeDef def : catalog) defByKey.put(def.getKey(), def);

        // Huy hiệu mở khóa theo từng con dấu (một dấu có thể mở nhiều huy hiệu).
        // Bước 2: gom huy hiệu theo con dấu đã mở ra chúng.
        Map<String, List<Badge>> badgesByStamp = new HashMap<>();
        for (Badge b : badges) {
            List<Badge> list = badgesByStamp.get(b.getStampId());
            if (list == null) {
                list = new ArrayList<>();
                badgesByStamp.put(b.getStampId(), list);
            }
            list.add(b);
        }

        // Định dạng ngày giờ kiểu Việt Nam, ví dụ 25/11/2026 14:30.
        SimpleDateFormat format = new SimpleDateFormat("dd/MM/yyyy HH:mm", new Locale("vi", "VN"));

        // Bước 3: nhóm ô theo khu vực. LinkedHashMap giữ đúng thứ tự khu xuất hiện.
        Map<String, List<StampUiModel>> byZone = new LinkedHashMap<>();
        for (PassportEntry entry : entries) {
            // Với mỗi mục: lấy điểm và con dấu (null nếu chưa đóng).
            PassportPlace place = entry.getPlace();
            Stamp stamp = entry.getStamp();
            // Tên khu; thiếu thì dùng luôn mã khu thay vì để trống.
            String zoneName = zoneNames.get(place.getZoneId());
            if (zoneName == null) zoneName = place.getZoneId();

            // Đã đóng dấu chưa.
            boolean stamped = stamp != null;
            // Đã chạy animation đóng dấu chưa. Dấu mới đóng (stamped nhưng chưa revealed) sẽ được phát
            // animation.
            boolean revealed = stamped && stamp.isRevealed();

            // Huy hiệu mới mở nhờ dấu này (để hiện sau animation).
            String badgeKey = null;
            // Tên các huy hiệu mới, nối bằng dấu phẩy.
            String badgeName = null;
            // Chỉ tìm huy hiệu cho dấu mới chưa xem; dấu cũ không cần.
            if (stamped && !revealed) {
                List<Badge> unlocked = badgesByStamp.get(stamp.getId());
                if (unlocked != null && !unlocked.isEmpty()) {
                    badgeKey = unlocked.get(0).getKey();
                    // Nối tên mọi huy hiệu mở được cùng lúc ("A, B"); không có định nghĩa thì dùng
                    // khóa.
                    StringBuilder names = new StringBuilder();
                    for (Badge b : unlocked) {
                        BadgeDef def = defByKey.get(b.getKey());
                        if (names.length() > 0) names.append(", ");
                        names.append(def != null ? def.getName() : b.getKey());
                    }
                    badgeName = names.toString();
                }
            }

            // Dựng model hiển thị cho một ô. Chưa đóng dấu thì stampId = null và ngày để trống.
            StampUiModel model = new StampUiModel(
                    stamped ? stamp.getId() : null,
                    place.getId(),
                    place.getName(),
                    zoneName,
                    place.getImageRef(),
                    stamped ? format.format(new Date(stamp.getStampedAt())) : "",
                    badgeKey,
                    badgeName,
                    stamped,
                    revealed);

            // Thêm ô vào danh sách của khu tương ứng (tạo danh sách mới nếu là ô đầu của khu).
            List<StampUiModel> zoneList = byZone.get(place.getZoneId());
            if (zoneList == null) {
                zoneList = new ArrayList<>();
                byZone.put(place.getZoneId(), zoneList);
            }
            zoneList.add(model);
        }

        // Bước 4: chia mỗi khu thành các trang 6 ô; khu mới luôn bắt đầu trang mới.
        List<List<StampUiModel>> pages = new ArrayList<>();
        for (List<StampUiModel> zoneList : byZone.values()) {
            // Cắt danh sách khu thành từng khúc 6 phần tử (khúc cuối có thể ngắn hơn).
            for (int from = 0; from < zoneList.size(); from += STAMPS_PER_PAGE) {
                int to = Math.min(from + STAMPS_PER_PAGE, zoneList.size());
                pages.add(new ArrayList<>(zoneList.subList(from, to)));
            }
        }

        // Bước 5: trang mà ViewPager nên mở sẵn.
        int startPage = 0;
        // Có dấu nào chưa xem không.
        boolean hasUnrevealed = false;
        for (int i = 0; i < pages.size(); i++) {
            for (StampUiModel m : pages.get(i)) {
                // Gặp dấu chưa xem: ghi nhớ trang ĐẦU TIÊN chứa dấu như vậy để mở thẳng tới đó.
                if (m.isUnrevealedStamp()) {
                    if (!hasUnrevealed) startPage = i;
                    hasUnrevealed = true;
                }
            }
        }
        // Trả kết quả cho PassportViewModel.
        return new PassportUiState(pages, startPage, hasUnrevealed);
    }
}
