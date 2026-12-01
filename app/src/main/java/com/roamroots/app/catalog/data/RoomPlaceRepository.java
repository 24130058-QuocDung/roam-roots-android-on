package com.roamroots.app.catalog.data;

import com.roamroots.app.catalog.domain.CandidatePolicy;
import com.roamroots.app.catalog.domain.Interest;
import com.roamroots.app.catalog.domain.Place;
import com.roamroots.app.catalog.domain.PlaceRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Bản cài đặt {@link PlaceRepository} bằng Room. SQL chỉ lọc theo khu vực và trạng thái hoạt động;
 * luật chọn ứng viên nằm ở {@link CandidatePolicy} (Java thuần) nên đổi luật không đụng tới truy vấn.
 */
public class RoomPlaceRepository implements PlaceRepository {
    // DAO bảng places.
    private final PlaceDao dao;
    // Luật chọn ứng viên theo sở thích (Java thuần, không phụ thuộc Room).
    private final CandidatePolicy policy;

    // Nhận DAO và luật.
    public RoomPlaceRepository(PlaceDao dao, CandidatePolicy policy) {
        this.dao = dao;
        this.policy = policy;
    }

    // Lọc thô ở SQL (khu vực + đang hoạt động), rồi lọc tinh theo sở thích bằng CandidatePolicy. @param
    // zoneIds các khu; rỗng nghĩa là toàn thành phố
    // @param interests sở thích đã chọn
    @Override
    public List<Place> getCandidates(List<String> zoneIds, Set<Interest> interests) {
        // Rỗng thì lấy mọi địa điểm đang hoạt động, ngược lại chỉ các khu đã chọn.
        List<PlaceEntity> rows = zoneIds.isEmpty() ? dao.findAllActive() : dao.findActiveInZones(zoneIds);
        // Danh sách Domain (cấp sẵn dung lượng).
        List<Place> places = new ArrayList<>(rows.size());
        for (PlaceEntity e : rows) {
            // Đổi từng Entity sang Domain.
            places.add(PlaceMapper.toDomain(e));
        }
        // Áp luật sở thích và trả danh sách ứng viên.
        return policy.select(places, interests);
    }
}
