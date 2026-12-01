package com.roamroots.app.feature.passport.ui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Toàn bộ dữ liệu để vẽ sổ hộ chiếu. */
// Bất biến: danh sách trang là bản không sửa được.
public final class PassportUiState {
    // Các trang sổ; mỗi trang là danh sách ô (tối đa 6).
    private final List<List<StampUiModel>> pages;
    // Trang nên mở sẵn lần đầu.
    private final int startPageIndex;
    // Có con dấu nào chưa xem animation không (dùng để hiện chấm đỏ trên tab).
    private final boolean hasUnrevealed;

    public PassportUiState(List<List<StampUiModel>> pages, int startPageIndex, boolean hasUnrevealed) {
        this.pages = Collections.unmodifiableList(pages);
        this.startPageIndex = startPageIndex;
        this.hasUnrevealed = hasUnrevealed;
    }

    public List<List<StampUiModel>> getPages() { return pages; }
    /** Trang đầu tiên có con dấu chưa xem (hoặc 0). */
    public int getStartPageIndex() { return startPageIndex; }
    // Chỉ đọc.
    public boolean hasUnrevealed() { return hasUnrevealed; }

    /** Các con dấu chưa xem theo thứ tự trang. */
    // Duyệt theo thứ tự trang để animation chạy đúng thứ tự người dùng nhìn thấy.
    public List<StampUiModel> unrevealedStamps() {
        List<StampUiModel> list = new ArrayList<>();
        for (List<StampUiModel> page : pages) {
            for (StampUiModel m : page) {
                if (m.isUnrevealedStamp()) list.add(m);
            }
        }
        return list;
    }
}
