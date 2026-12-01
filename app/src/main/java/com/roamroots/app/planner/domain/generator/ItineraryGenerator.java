package com.roamroots.app.planner.domain.generator;

import com.roamroots.app.catalog.domain.Place;
import com.roamroots.app.planner.domain.model.DraftPlan;
import com.roamroots.app.planner.domain.model.GenerationException;
import com.roamroots.app.planner.domain.model.TripRequest;

import java.util.List;

/**
 * Điểm mở rộng chính: chọn địa điểm và chia ngày từ danh sách ứng viên CÓ THẬT trong DB.
 *
 * <p>Thêm một cách sinh lịch mới (OpenAI, mô hình chạy trên máy, luật theo mùa...) chỉ cần viết
 * một lớp hiện thực interface này rồi đổi trong PlannerModule; PlanTripUseCase không phải sửa.
 * Mọi bản hiện thực phải CHỈ trả địa điểm nằm trong {@code candidates}.</p>
 */
public interface ItineraryGenerator {
    /**
     * @param candidates ứng viên hợp lệ (không rỗng)
     * @return bản nháp mỗi ngày có ít nhất một địa điểm
     * @throws GenerationException không tạo được bản nháp hợp lệ
     */
    DraftPlan generate(TripRequest request, List<Place> candidates) throws GenerationException;
}
