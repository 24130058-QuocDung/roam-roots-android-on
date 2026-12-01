package com.roamroots.app.core.ui;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/**
 * Định dạng số liệu theo quy chuẩn trong tài liệu thiết kế: dấu chấm phân cách nghìn, dấu phẩy thập phân
 * (1.500.000đ, 18,4 km). Java thuần để test được.
 */
public final class UiFormat {
    private UiFormat() {}

    private static DecimalFormat grouped() {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(new Locale("vi", "VN"));
        symbols.setGroupingSeparator('.');
        symbols.setDecimalSeparator(',');
        return new DecimalFormat("#,##0", symbols);
    }

    /** 1500000 thành "1.500.000đ". */
    public static String money(long vnd) {
        return grouped().format(vnd) + "đ";
    }

    /** Dạng gọn cho chip: từ 1 triệu hiện "2.0Mđ" (theo mẫu), dưới đó hiện "500Kđ". */
    public static String moneyCompact(long vnd) {
        if (vnd >= 1_000_000L) return String.format(Locale.US, "%.1fMđ", vnd / 1_000_000.0);
        if (vnd >= 1_000L) return String.format(Locale.US, "%dKđ", Math.round(vnd / 1_000.0));
        return vnd + "đ";
    }

    /** Dưới 1 km hiện mét, từ 1 km hiện km với dấu phẩy thập phân: "850 m", "18,4 km". */
    public static String distance(double meters) {
        if (meters < 1000) return Math.round(meters / 10.0) * 10 + " m";
        return String.format(new Locale("vi", "VN"), "%.1f km", meters / 1000.0);
    }

    /** Phút kể từ 00:00 thành "08:30". */
    public static String clock(int minuteOfDay) {
        int h = (minuteOfDay / 60) % 24;
        int m = minuteOfDay % 60;
        return String.format(Locale.US, "%02d:%02d", h, m);
    }

    /** "3 ngày 2 đêm" từ số ngày. Một ngày thì chỉ "1 ngày". */
    public static String daysNights(int days) {
        if (days <= 1) return "1 ngày";
        return days + " ngày " + (days - 1) + " đêm";
    }

    /** Phần trăm của một phần trong tổng, làm tròn; 0 khi tổng bằng 0. */
    public static int percent(long part, long total) {
        if (total <= 0) return 0;
        return (int) Math.round(part * 100.0 / total);
    }
}
