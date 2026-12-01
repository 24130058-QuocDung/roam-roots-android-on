package com.roamroots.app.planner.presentation;

import com.roamroots.app.planner.domain.model.BudgetBreakdown;
import com.roamroots.app.planner.domain.model.BudgetWarning;
import com.roamroots.app.planner.domain.model.Itinerary;

/** Trạng thái màn hình kết quả. */
// Bất biến. Ba trạng thái: LOADING (đang tải), SUCCESS (có lịch trình, ngân sách, cảnh báo), NOT_FOUND
// (không có mã đó).
public final class ResultUiState {
    // Ba trạng thái có thể có.
    public enum Status { LOADING, SUCCESS, NOT_FOUND }

    // Trạng thái hiện tại.
    public final Status status;
    // Lịch trình; chỉ có ở SUCCESS.
    public final Itinerary itinerary;
    // Phân bổ chi phí; chỉ có ở SUCCESS.
    public final BudgetBreakdown budget;
    // Cảnh báo ngân sách; NONE nếu ổn.
    public final BudgetWarning warning;
    // true: đây là phương án NHÁP đang xem trước (chưa lưu); màn hình hiện nút "Chọn lịch trình này".
    public final boolean isDraft;

    // Private: tạo qua ba hàm static bên dưới để không có tổ hợp vô lý.
    private ResultUiState(Status status, Itinerary itinerary, BudgetBreakdown budget,
                          BudgetWarning warning, boolean isDraft) {
        this.status = status;
        this.itinerary = itinerary;
        this.budget = budget;
        this.warning = warning;
        this.isDraft = isDraft;
    }

    /** Đang tải. */
    public static ResultUiState loading() {
        return new ResultUiState(Status.LOADING, null, null, BudgetWarning.NONE, false);
    }

    /** Không tìm thấy lịch trình. */
    public static ResultUiState notFound() {
        return new ResultUiState(Status.NOT_FOUND, null, null, BudgetWarning.NONE, false);
    }

    /** Có kết quả đầy đủ của một lịch trình đã lưu. */
    public static ResultUiState success(Itinerary it, BudgetBreakdown budget, BudgetWarning warning) {
        return new ResultUiState(Status.SUCCESS, it, budget, warning, false);
    }

    /** Có kết quả đầy đủ; isDraft = true nếu là phương án nháp đang xem trước, chưa lưu. */
    public static ResultUiState success(Itinerary it, BudgetBreakdown budget, BudgetWarning warning,
                                        boolean isDraft) {
        return new ResultUiState(Status.SUCCESS, it, budget, warning, isDraft);
    }
}
