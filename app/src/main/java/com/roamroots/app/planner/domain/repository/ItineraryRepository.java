package com.roamroots.app.planner.domain.repository;

import androidx.lifecycle.LiveData;

import com.roamroots.app.planner.domain.model.Itinerary;
import com.roamroots.app.planner.domain.model.ItinerarySummary;
import com.roamroots.app.planner.domain.model.StorageException;

import java.util.List;

/**
 * Lưu và đọc lịch trình. Cố ý dùng LiveData (androidx.lifecycle, không phải Android framework)
 * để Room phát lại dữ liệu khi đổi; đây là lựa chọn thực dụng đã thống nhất của cả đồ án.
 */
public interface ItineraryRepository {

    /**
     * Lưu một lịch trình trong MỘT transaction. GỌI Ở LUỒNG NỀN.
     *
     * @return id lịch trình
     * @throws StorageException lỗi ghi DB; không bao giờ để lại lịch trình dở dang
     */
    String save(Itinerary itinerary) throws StorageException;

    /** Quan sát một lịch trình; phát null nếu không tồn tại (đã bị xóa). */
    LiveData<Itinerary> observe(String id);

    /** Danh sách tóm tắt, mới nhất trước. */
    LiveData<List<ItinerarySummary>> observeAll();

    /** Xóa lịch trình và các mục của nó. GỌI Ở LUỒNG NỀN. */
    void delete(String id);
}
