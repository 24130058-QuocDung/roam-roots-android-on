package com.roamroots.app.feature.passport.domain.model;

/** Kết quả xử lý một mẫu vị trí cho một điểm chờ (hoặc cho cả mẫu khi bị bỏ qua). */
// Dùng mẫu "static factory": hàm dựng private, tạo kết quả qua các hàm đặt tên rõ nghĩa (ignored,
// noMatch...) nên không thể tạo tổ hợp field vô lý.
// Năm loại kết quả: IGNORED (mẫu bị loại), NO_MATCH (chưa đủ gần), PENDING_CONFIRM (đang chờ xác nhận
// đứng yên), STAMPED (vừa đóng dấu), ALREADY_STAMPED (đã có dấu).
public final class CheckArrivalResult {
    // Loại kết quả.
    private final ResultType type;
    // Điểm liên quan; null khi mẫu bị loại.
    private final String placeId;
    // Lý do bị loại (chỉ có khi IGNORED).
    private final IgnoreReason ignoreReason;
    // Chi tiết con dấu (chỉ có khi STAMPED).
    private final StampResult stampResult;

    // Private: bắt buộc dùng các hàm static bên dưới.
    private CheckArrivalResult(ResultType type, String placeId, IgnoreReason ignoreReason, StampResult stampResult) {
        this.type = type;
        this.placeId = placeId;
        this.ignoreReason = ignoreReason;
        this.stampResult = stampResult;
    }

    /** Mẫu không hợp lệ: không gắn với điểm nào. */
    public static CheckArrivalResult ignored(IgnoreReason reason) {
        return new CheckArrivalResult(ResultType.IGNORED, null, reason, null);
    }

    /** Điểm gần nhất chưa nằm trong bán kính đóng dấu. */
    public static CheckArrivalResult noMatch(String placeId) {
        return new CheckArrivalResult(ResultType.NO_MATCH, placeId, null, null);
    }

    /** Đã vào bán kính nhưng chưa đủ số lần xác nhận liên tiếp (chống nhiễu GPS). */
    public static CheckArrivalResult pendingConfirm(String placeId) {
        return new CheckArrivalResult(ResultType.PENDING_CONFIRM, placeId, null, null);
    }

    /** Đã đóng dấu thành công; kèm kết quả ghi (mã dấu, huy hiệu mới). */
    public static CheckArrivalResult stamped(String placeId, StampResult stampResult) {
        return new CheckArrivalResult(ResultType.STAMPED, placeId, null, stampResult);
    }

    /** Điểm này đã có dấu từ trước, không đóng lại. */
    public static CheckArrivalResult alreadyStamped(String placeId) {
        return new CheckArrivalResult(ResultType.ALREADY_STAMPED, placeId, null, null);
    }

    // Các getter chỉ đọc.
    public ResultType getType() { return type; }
    public String getPlaceId() { return placeId; }
    public IgnoreReason getIgnoreReason() { return ignoreReason; }
    public StampResult getStampResult() { return stampResult; }
}
