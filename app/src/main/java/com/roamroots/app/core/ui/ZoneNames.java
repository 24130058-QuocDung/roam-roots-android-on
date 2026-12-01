package com.roamroots.app.core.ui;

import java.util.LinkedHashMap;
import java.util.Map;

/** Tên hiển thị của khu vực theo zoneId trong places_hcm.json. Khu mới chưa khai báo thì hiện chính zoneId. */
public final class ZoneNames {
    private static final Map<String, String> NAMES = new LinkedHashMap<>();

    static {
        NAMES.put("trung-tam", "Khu trung tâm");
        NAMES.put("cho-lon", "Chợ Lớn");
        NAMES.put("binh-thanh", "Bình Thạnh");
        NAMES.put("thu-duc", "Thủ Đức");
    }

    private ZoneNames() {}

    public static String of(String zoneId) {
        if (zoneId == null) return "";
        String name = NAMES.get(zoneId);
        return name != null ? name : zoneId;
    }
}
