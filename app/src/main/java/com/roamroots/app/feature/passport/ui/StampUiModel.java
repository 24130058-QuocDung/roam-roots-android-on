package com.roamroots.app.feature.passport.ui;

import java.util.Objects;

/** Một ô trong sổ hộ chiếu, đã định dạng để hiển thị. Không chứa luật nghiệp vụ. */
// Bất biến. equals/hashCode so sánh mọi trường để StampPageAdapter.submit nhận biết dữ liệu có đổi thật
// không (không đổi thì khỏi vẽ lại).
public final class StampUiModel {
    // Mã con dấu; null nếu chưa đóng.
    private final String stampId;          // null nếu chưa đến
    // Mã địa điểm.
    private final String placeId;
    // Tên địa điểm.
    private final String placeName;
    // Tên khu vực.
    private final String zoneName;
    // Khóa ảnh con dấu.
    private final String iconKey;          // tên tài nguyên drawable của con dấu (có thể null)
    // Ngày giờ đóng đã định dạng; rỗng nếu chưa đóng.
    private final String stampedAtText;    // rỗng nếu chưa đến
    // Khóa huy hiệu mới mở cùng dấu này (chưa xem); null nếu không có.
    private final String newBadgeKey;      // huy hiệu mở khóa cùng con dấu chưa xem, null nếu không có
    // Tên các huy hiệu mới, dùng cho thông báo.
    private final String newBadgeName;
    // Đã đóng dấu chưa.
    private final boolean stamped;
    // Đã chạy animation đóng dấu chưa.
    private final boolean revealed;

    public StampUiModel(String stampId, String placeId, String placeName, String zoneName, String iconKey,
                        String stampedAtText, String newBadgeKey, String newBadgeName,
                        boolean stamped, boolean revealed) {
        this.stampId = stampId;
        this.placeId = placeId;
        this.placeName = placeName;
        this.zoneName = zoneName;
        this.iconKey = iconKey;
        this.stampedAtText = stampedAtText;
        this.newBadgeKey = newBadgeKey;
        this.newBadgeName = newBadgeName;
        this.stamped = stamped;
        this.revealed = revealed;
    }

    public String getStampId() { return stampId; }
    public String getPlaceId() { return placeId; }
    public String getPlaceName() { return placeName; }
    public String getZoneName() { return zoneName; }
    public String getIconKey() { return iconKey; }
    public String getStampedAtText() { return stampedAtText; }
    public String getNewBadgeKey() { return newBadgeKey; }
    public String getNewBadgeName() { return newBadgeName; }
    public boolean isStamped() { return stamped; }
    public boolean isRevealed() { return revealed; }

    /** Đã đóng dấu nhưng chưa chạy animation. */
    // Dấu mới: đã đóng nhưng chưa phát animation.
    public boolean isUnrevealedStamp() { return stamped && !revealed; }

    // Bằng nhau khi mọi trường đều giống nhau.
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof StampUiModel)) return false;
        StampUiModel m = (StampUiModel) o;
        return stamped == m.stamped && revealed == m.revealed
                && Objects.equals(stampId, m.stampId) && Objects.equals(placeId, m.placeId)
                && Objects.equals(placeName, m.placeName) && Objects.equals(zoneName, m.zoneName)
                && Objects.equals(iconKey, m.iconKey) && Objects.equals(stampedAtText, m.stampedAtText)
                && Objects.equals(newBadgeKey, m.newBadgeKey) && Objects.equals(newBadgeName, m.newBadgeName);
    }

    // Phải nhất quán với equals: băm cùng danh sách trường.
    @Override
    public int hashCode() {
        return Objects.hash(stampId, placeId, placeName, zoneName, iconKey, stampedAtText,
                newBadgeKey, newBadgeName, stamped, revealed);
    }
}
