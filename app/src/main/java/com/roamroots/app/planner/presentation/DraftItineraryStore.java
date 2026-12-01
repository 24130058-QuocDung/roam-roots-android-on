package com.roamroots.app.planner.presentation;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.roamroots.app.planner.domain.model.Itinerary;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * Giữ các phương án lịch trình NHÁP vừa tạo, trong bộ nhớ, dùng chung giữa màn Planner (danh sách
 * lựa chọn) và màn Kết quả (xem trước). Nháp KHÔNG nằm trong Room nên không hiện ở tab Lịch trình;
 * chỉ khi người dùng bấm "Chọn lịch trình này" thì phương án đó mới được lưu và nháp bị xóa.
 *
 * <p>Chỉ gọi từ luồng chính (dùng setValue). Nháp mất khi app bị hệ điều hành thu hồi, và đó là chủ ý:
 * chưa chọn thì chưa có gì để giữ.</p>
 */
@Singleton
public class DraftItineraryStore {
    private final MutableLiveData<List<Itinerary>> drafts =
            new MutableLiveData<List<Itinerary>>(Collections.<Itinerary>emptyList());

    @Inject
    public DraftItineraryStore() { }

    /** Danh sách nháp hiện tại; rỗng nếu chưa tạo hoặc đã chọn xong. */
    public LiveData<List<Itinerary>> observe() { return drafts; }

    /** Thay toàn bộ nháp cũ bằng bộ mới (mỗi lượt tạo mới bỏ bộ nháp trước). */
    public void replace(List<Itinerary> options) {
        drafts.setValue(Collections.unmodifiableList(new ArrayList<>(options)));
    }

    /** Tìm một nháp theo mã; null nếu không phải nháp (ví dụ đã lưu hoặc đã bị xóa). */
    public Itinerary find(String id) {
        List<Itinerary> current = drafts.getValue();
        if (current == null) {
            return null;
        }
        for (Itinerary it : current) {
            if (it.getId().equals(id)) {
                return it;
            }
        }
        return null;
    }

    /** Bỏ hết nháp. */
    public void clear() {
        drafts.setValue(Collections.<Itinerary>emptyList());
    }
}
