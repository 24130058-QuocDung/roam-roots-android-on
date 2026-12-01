package com.roamroots.app.core.text;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Chuẩn hóa chữ tiếng Việt để tìm kiếm không dấu (dùng cho cột nameNoAccent và ô tìm kiếm).
 *
 * <p>Lưu ý: Normalizer NFD KHÔNG tách được "đ"/"Đ", nên phải thay thủ công.</p>
 */
public final class VietnameseText {
    private VietnameseText() { }

    /** "Phở Bò Đặc Biệt" -> "pho bo dac biet". */
    public static String stripAccents(String input) {
        if (input == null) {
            return "";
        }
        String s = input.replace('đ', 'd').replace('Đ', 'D');
        s = Normalizer.normalize(s, Normalizer.Form.NFD);
        s = s.replaceAll("\\p{M}+", "");
        return s.toLowerCase(Locale.ROOT).trim();
    }
}
