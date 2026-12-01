package com.roamroots.app.catalog.domain;

import java.util.List;
import java.util.Set;

/**
 * Nguồn địa điểm dùng chung (chức năng 1 và 4). Domain chỉ biết interface này; bản cài đặt
 * (Room, hoặc sau này là nguồn từ xa) nằm ở tầng Data.
 */
public interface PlaceRepository {

    /**
     * Địa điểm ứng viên cho AI Planner. GỌI Ở LUỒNG NỀN.
     *
     * @param zoneIds   khu vực đã chọn; rỗng nghĩa là toàn thành phố
     * @param interests sở thích đã chọn; rỗng nghĩa là chấp nhận mọi loại
     * @return địa điểm đang hoạt động, đã loại trùng; luôn kèm địa điểm ẩm thực của khu đó
     */
    List<Place> getCandidates(List<String> zoneIds, Set<Interest> interests);
}
