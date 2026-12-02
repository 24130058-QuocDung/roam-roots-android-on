package com.roamroots.app.planner.data.llm;

import com.roamroots.app.planner.domain.model.PlanError;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.Locale;
import java.util.concurrent.TimeoutException;

/**
 * Đổi một lỗi bất kỳ khi gọi AI thành mã {@link PlanError}. Là Java thuần, không phụ thuộc SDK:
 * phân loại theo kiểu ngoại lệ chuẩn và theo tên/thông điệp, nên bền khi SDK đổi tên lớp lỗi.
 */
// Đầu vào: lỗi bất kỳ khi gọi AI. Đầu ra: một trong TIMEOUT, RATE_LIMITED, NO_NETWORK, INVALID_RESPONSE
// để giao diện báo đúng nguyên nhân bằng tiếng Việt.
public final class LlmErrorClassifier {
    // Lớp tiện ích: không cho tạo đối tượng.
    private LlmErrorClassifier() { }

    // Duyệt chuỗi nguyên nhân (cause) từ lỗi ngoài cùng vào trong vì SDK thường bọc lỗi gốc; gặp dấu
    // hiệu nào khớp trước thì trả về luôn, theo thứ tự ưu tiên: hết thời gian > quá tải/hết hạn mức >
    // mất mạng > mặc định phản hồi không hợp lệ.
    public static PlanError classify(Throwable error) {
        // Đi từ lỗi hiện tại tới nguyên nhân gốc; điều kiện t.getCause() == t chặn vòng lặp vô hạn khi
        // lỗi tự trỏ vào chính nó.
        for (Throwable t = error; t != null; t = t.getCause() == t ? null : t.getCause()) {
            // Hết thời gian chờ: theo kiểu ngoại lệ chuẩn hoặc tên lớp chứa "timeout".
            if (t instanceof TimeoutException || t instanceof SocketTimeoutException
                    || name(t).contains("timeout")) {
                return PlanError.TIMEOUT;
            }
            // Gộp tên lớp và thông điệp (chữ thường) để tìm từ khóa, bền khi SDK đổi tên lớp lỗi.
            String text = name(t) + " " + String.valueOf(t.getMessage()).toLowerCase(Locale.ROOT);
            // Mã 429, hết hạn mức, quá tải 503, không hỗ trợ free tier...: máy chủ AI đang giới hạn hoặc yêu cầu nâng cấp.
            if (text.contains("429") || text.contains("quota") || text.contains("rate")
                    || text.contains("resource_exhausted") || text.contains("503")
                    || text.contains("overloaded") || text.contains("unavailable")
                    || text.contains("free tier") || text.contains("billing")) {
                return PlanError.RATE_LIMITED;
            }
            // Lỗi vào/ra hoặc không tìm thấy máy chủ: coi là mất mạng.
            if (t instanceof IOException || text.contains("network") || text.contains("unknownhost")) {
                return PlanError.NO_NETWORK;
            }
        }
        // Không khớp loại nào: coi là phản hồi hỏng.
        return PlanError.INVALID_RESPONSE;
    }

    /** Tên lớp ngoại lệ, chữ thường. */
    private static String name(Throwable t) {
        return t.getClass().getSimpleName().toLowerCase(Locale.ROOT);
    }
}
