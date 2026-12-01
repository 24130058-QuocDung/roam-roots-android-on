package com.roamroots.app.map;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.roamroots.app.catalog.data.PlaceEntity;
import com.roamroots.app.core.text.VietnameseText;
import com.roamroots.app.db.AppDatabase;

import java.util.ArrayList;
import java.util.List;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/** Danh sách địa điểm trên bản đồ: lấy từ Room, lọc theo khu vực đã chọn và từ khóa (không phân biệt dấu). */
// Luồng dữ liệu: tất cả địa điểm đang hoạt động (từ Room) + khu vực đã chọn + từ khóa tìm kiếm -> danh
// sách hiển thị (visiblePlaces).
// Bất kỳ thành phần nào trong ba nguồn đổi thì danh sách hiển thị được tính lại tự động.
@HiltViewModel
public class MapViewModel extends ViewModel {
    // Mọi địa điểm đang hoạt động; Room tự phát lại khi bảng places đổi.
    private final LiveData<List<PlaceEntity>> allPlaces;
    // Khu vực đang chọn; null nghĩa là "tất cả khu vực".
    private final MutableLiveData<String> zoneId = new MutableLiveData<>(null);
    // Từ khóa tìm kiếm người dùng gõ; rỗng nghĩa là không lọc.
    private final MutableLiveData<String> query = new MutableLiveData<>("");
    // LiveData tổng hợp từ ba nguồn ở trên; kết quả cuối cùng mà bản đồ và danh sách hiển thị.
    private final MediatorLiveData<List<PlaceEntity>> visiblePlaces = new MediatorLiveData<>();

    // Lấy DAO từ cơ sở dữ liệu.
    @Inject
    public MapViewModel(AppDatabase db) {
        // Bắt đầu quan sát bảng places (chỉ các địa điểm isActive).
        allPlaces = db.placeDao().observeActive();
        // Đăng ký ba nguồn: mỗi nguồn đổi đều gọi recompute() để lọc lại.
        visiblePlaces.addSource(allPlaces, v -> recompute());
        visiblePlaces.addSource(zoneId, v -> recompute());
        visiblePlaces.addSource(query, v -> recompute());
    }

    // Danh sách đầy đủ, dùng cho phần cần mọi điểm (ví dụ vẽ marker).
    public LiveData<List<PlaceEntity>> getAllPlaces() {
        return allPlaces;
    }

    // Danh sách đã lọc, dùng cho BottomSheet danh sách.
    public LiveData<List<PlaceEntity>> getVisiblePlaces() {
        return visiblePlaces;
    }

    // Khu vực đang chọn, để giao diện tô sáng chip tương ứng.
    public LiveData<String> getZoneId() {
        return zoneId;
    }

    /** Chọn khu vực. @param id mã khu vực, null để chọn tất cả */
    public void selectZone(String id) {
        zoneId.setValue(id);
    }

    /** Cập nhật từ khóa. @param text chữ người dùng gõ, null được coi là rỗng */
    public void setQuery(String text) {
        query.setValue(text == null ? "" : text);
    }

    /** Lọc lại danh sách theo khu vực và từ khóa hiện tại, rồi phát kết quả. */
    private void recompute() {
        // Chưa tải xong dữ liệu từ Room thì chưa có gì để lọc.
        List<PlaceEntity> all = allPlaces.getValue();
        if (all == null) return;
        // Khu vực đang chọn.
        String zone = zoneId.getValue();
        // Bỏ dấu và đổi chữ thường từ khóa để tìm không phân biệt dấu ("ben thanh" khớp "Bến Thành").
        String q = VietnameseText.stripAccents(query.getValue());
        // Kết quả sau khi lọc.
        List<PlaceEntity> out = new ArrayList<>();
        for (PlaceEntity p : all) {
            // Có chọn khu vực mà địa điểm không thuộc khu đó: loại.
            if (zone != null && !zone.equals(p.zoneId)) continue;
            // Chỉ lọc theo từ khóa khi có gõ chữ.
            if (!q.isEmpty()) {
                // Tên không dấu: ưu tiên cột đã tính sẵn nameNoAccent; thiếu thì tự bỏ dấu từ tên.
                String key = p.nameNoAccent != null && !p.nameNoAccent.isEmpty()
                        ? p.nameNoAccent : VietnameseText.stripAccents(p.name);
                // Tên không chứa từ khóa: loại.
                if (!key.contains(q)) continue;
            }
            // Địa điểm qua cả hai bộ lọc: giữ lại.
            out.add(p);
        }
        // Phát kết quả; các Fragment đang quan sát tự cập nhật.
        visiblePlaces.setValue(out);
    }
}
