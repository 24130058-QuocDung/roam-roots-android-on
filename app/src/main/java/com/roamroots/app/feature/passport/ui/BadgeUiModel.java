package com.roamroots.app.feature.passport.ui;

/** Một huy hiệu đã định dạng để hiển thị. */
// Model chỉ để hiển thị: chuỗi đã định dạng sẵn, giao diện không phải tính toán gì thêm.
public final class BadgeUiModel {
    // Khóa duy nhất của huy hiệu.
    private final String key;
    // Tên hiển thị.
    private final String name;
    // Mô tả cách mở khóa.
    private final String description;
    // Khóa chữ để tìm ảnh trong drawable.
    private final String iconKey;
    // Đã mở chưa.
    private final boolean unlocked;
    // Ngày giờ mở đã định dạng; rỗng nếu chưa mở.
    private final String unlockedAtText;

    public BadgeUiModel(String key, String name, String description, String iconKey,
                        boolean unlocked, String unlockedAtText) {
        this.key = key;
        this.name = name;
        this.description = description;
        this.iconKey = iconKey;
        this.unlocked = unlocked;
        this.unlockedAtText = unlockedAtText;
    }

    public String getKey() { return key; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public String getIconKey() { return iconKey; }
    public boolean isUnlocked() { return unlocked; }
    public String getUnlockedAtText() { return unlockedAtText; }
}
