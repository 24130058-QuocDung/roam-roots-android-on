package com.roamroots.app.planner.data.local;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.Observer;
import androidx.lifecycle.Transformations;

import com.roamroots.app.planner.domain.model.Itinerary;
import com.roamroots.app.planner.domain.model.ItinerarySummary;
import com.roamroots.app.planner.domain.model.StorageException;
import com.roamroots.app.planner.domain.repository.ItineraryRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntSupplier;

/**
 * Bản cài đặt {@link ItineraryRepository} bằng Room. Mọi truy vấn gắn với tài khoản đang đăng nhập
 * ({@code userIdProvider}, đọc mỗi lần gọi) nên các tài khoản không thấy lịch trình của nhau.
 */
public class ItineraryRepositoryImpl implements ItineraryRepository {
    /** Giá trị userId hợp lệ nhỏ nhất của Room autoGenerate; nhỏ hơn nghĩa là chưa đăng nhập. */
    private static final int FIRST_VALID_USER_ID = 1;

    private final ItineraryDao dao;
    private final ItineraryMapper mapper;
    private final IntSupplier userIdProvider;

    public ItineraryRepositoryImpl(ItineraryDao dao, ItineraryMapper mapper, IntSupplier userIdProvider) {
        this.dao = dao;
        this.mapper = mapper;
        this.userIdProvider = userIdProvider;
    }

    @Override
    public String save(Itinerary itinerary) throws StorageException {
        try {
            int userId = userIdProvider.getAsInt();
            if (userId < FIRST_VALID_USER_ID) {
                throw new IllegalStateException("Chưa đăng nhập, không thể lưu lịch trình");
            }
            ItineraryEntity head = mapper.toEntity(itinerary);
            head.userId = userId;
            dao.insertItineraryWithItems(head, mapper.toItemEntities(itinerary));
            return itinerary.getId();
        } catch (RuntimeException e) {
            throw new StorageException(e);
        }
    }

    /**
     * Ghép hai nguồn của Room (phần đầu và danh sách mục) thành một Itinerary. Chỉ phát khi CẢ HAI đã
     * có giá trị lần đầu; phần đầu null nghĩa là lịch trình không tồn tại thì phát null (UI hiện
     * "không tìm thấy"). Phải theo dõi cờ "đã phát" vì getValue() == null không phân biệt được
     * "chưa tải" với "không có dòng".
     */
    // Cách làm: hai nguồn Room (phần đầu, danh sách mục) được gộp bằng MediatorLiveData; mỗi lần một
    // trong hai đổi thì merge() dựng lại Itinerary.
    @Override
    public LiveData<Itinerary> observe(String id) {
        // Nguồn 1: phần đầu của lịch trình (chỉ khi thuộc tài khoản hiện tại).
        final LiveData<ItineraryEntity> head = dao.observeItinerary(id, userIdProvider.getAsInt());
        // Nguồn 2: các điểm dừng kèm thông tin địa điểm, sắp theo ngày rồi thứ tự.
        final LiveData<List<ScheduleItemWithPlace>> items = dao.observeItems(id);
        // Kết quả gộp phát ra ngoài.
        final MediatorLiveData<Itinerary> result = new MediatorLiveData<>();
        // Cờ [phần đầu đã tải, danh sách mục đã tải]. Dùng mảng để lambda/lớp ẩn danh sửa được.
        final boolean[] loaded = {false, false};

        // Việc gộp hai nguồn.
        final Runnable merge = new Runnable() {
            @Override
            public void run() {
                // Chờ cả hai nguồn đều đã phát ít nhất một lần.
                if (!loaded[0] || !loaded[1]) {
                    return;
                }
                // Giá trị hiện tại của phần đầu.
                ItineraryEntity h = head.getValue();
                List<ScheduleItemWithPlace> rows = items.getValue();
                // Phần đầu null (đã tải xong) nghĩa là không có lịch trình này: phát null để giao diện
                // hiện "không tìm thấy".
                if (h == null) {
                    result.setValue(null);
                } else {
                    result.setValue(mapper.toDomain(h, rows == null
                            ? new ArrayList<ScheduleItemWithPlace>() : rows));
                }
            }
        };
        // Mỗi khi phần đầu đổi: đánh dấu đã tải rồi gộp.
        result.addSource(head, new Observer<ItineraryEntity>() {
            @Override
            public void onChanged(ItineraryEntity e) {
                loaded[0] = true;
                merge.run();
            }
        });
        // Mỗi khi danh sách mục đổi: đánh dấu đã tải rồi gộp.
        result.addSource(items, new Observer<List<ScheduleItemWithPlace>>() {
            @Override
            public void onChanged(List<ScheduleItemWithPlace> rows) {
                loaded[1] = true;
                merge.run();
            }
        });
        return result;
    }

    // Danh sách tóm tắt của tài khoản hiện tại, mới nhất trước; chỉ đổi Entity sang Domain nhẹ (không
    // tải điểm dừng).
    @Override
    public LiveData<List<ItinerarySummary>> observeAll() {
        return Transformations.map(dao.observeAll(userIdProvider.getAsInt()), rows -> {
            List<ItinerarySummary> out = new ArrayList<>(rows.size());
            for (ItineraryEntity e : rows) {
                out.add(mapper.toSummary(e));
            }
            return out;
        });
    }

    // Xóa lịch trình theo mã, chỉ khi thuộc tài khoản hiện tại. Các mục con bị xóa theo nhờ khóa ngoại
    // CASCADE.
    @Override
    public void delete(String id) {
        dao.deleteById(id, userIdProvider.getAsInt());
    }
}
