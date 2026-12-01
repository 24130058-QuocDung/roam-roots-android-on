package com.roamroots.app.catalog.data;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;

import com.roamroots.app.catalog.domain.Interest;
import com.roamroots.app.catalog.domain.InterestRepository;

import java.util.ArrayList;
import java.util.List;

/** Bản cài đặt {@link InterestRepository} bằng Room: form dựng chip từ bảng interests. */
// Lớp "dịch" giữa Room (InterestEntity) và Domain (Interest) để tầng trên không phụ thuộc Room.
public class RoomInterestRepository implements InterestRepository {
    // DAO đọc bảng interests.
    private final InterestDao dao;

    // Nhận DAO từ DI (PlannerModule).
    public RoomInterestRepository(InterestDao dao) {
        this.dao = dao;
    }

    // Dòng dữ liệu tự cập nhật khi bảng đổi; Transformations.map đổi từng danh sách Entity sang Domain.
    @Override
    public LiveData<List<Interest>> observeAll() {
        return Transformations.map(dao.observeAll(), rows -> toDomain(rows));
    }

    // Đọc một lần, đồng bộ (gọi ở luồng nền).
    @Override
    public List<Interest> getAll() {
        return toDomain(dao.getAll());
    }

    // Đổi cả danh sách; biết trước kích thước nên cấp sẵn dung lượng.
    private static List<Interest> toDomain(List<InterestEntity> rows) {
        List<Interest> out = new ArrayList<>(rows.size());
        for (InterestEntity e : rows) {
            out.add(PlaceMapper.toDomain(e));
        }
        return out;
    }
}
