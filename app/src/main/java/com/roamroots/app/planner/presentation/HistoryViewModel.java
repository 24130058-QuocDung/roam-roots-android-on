package com.roamroots.app.planner.presentation;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;
import androidx.lifecycle.ViewModel;

import com.roamroots.app.core.AppExecutors;
import com.roamroots.app.planner.domain.repository.ItineraryRepository;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * Lịch sử chuyến đi. Xóa chạy ở luồng nền; Room tự phát lại danh sách (không cập nhật tay), nên giao
 * diện chỉ cần quan sát một nguồn.
 */
@HiltViewModel
public class HistoryViewModel extends ViewModel {
    // Nguồn danh sách và thao tác xóa lịch trình.
    private final ItineraryRepository repository;
    // Luồng nền để xóa.
    private final AppExecutors executors;
    // Trạng thái danh sách (rỗng hoặc có phần tử) cho giao diện.
    private final LiveData<HistoryUiState> items;

    // Hilt truyền phụ thuộc.
    @Inject
    public HistoryViewModel(ItineraryRepository repository, AppExecutors executors) {
        this.repository = repository;
        this.executors = executors;
        // Mỗi khi Room phát danh sách mới thì đổi thành HistoryUiState (có cờ rỗng/không rỗng).
        this.items = Transformations.map(repository.observeAll(), list -> HistoryUiState.of(list));
    }

    // Bản chỉ đọc cho Fragment.
    public LiveData<HistoryUiState> getItems() { return items; }

    // Xóa ở luồng nền; không cần cập nhật tay vì Room tự phát lại danh sách. @param itineraryId mã lịch
    // trình cần xóa
    public void onDelete(final String itineraryId) {
        executors.io().execute(new Runnable() {
            @Override
            public void run() {
                repository.delete(itineraryId);
            }
        });
    }
}
