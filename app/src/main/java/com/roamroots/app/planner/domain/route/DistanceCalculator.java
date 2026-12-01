package com.roamroots.app.planner.domain.route;

import com.roamroots.app.catalog.domain.Place;

/**
 * Đo khoảng cách ĐƯỜNG ĐI ước lượng giữa hai địa điểm (mét).
 *
 * <p>Điểm mở rộng: bản mặc định là Haversine nhân hệ số đường vòng. Muốn chính xác hơn thì viết
 * thêm một bản dùng Routes API/OSRM và đổi trong PlannerModule, RouteOptimizer không phải sửa.</p>
 */
public interface DistanceCalculator {
    double meters(Place a, Place b);
}
