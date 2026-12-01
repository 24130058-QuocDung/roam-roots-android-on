package com.roamroots.app.planner.presentation;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import androidx.lifecycle.Observer;

import com.roamroots.app.core.AppExecutors;
import com.roamroots.app.core.Event;

import com.roamroots.app.planner.domain.model.BudgetBreakdown;
import com.roamroots.app.planner.domain.model.BudgetWarning;
import com.roamroots.app.planner.domain.model.Itinerary;
import com.roamroots.app.planner.domain.repository.ItineraryRepository;
import com.roamroots.app.planner.domain.usecase.BudgetReconciler;
import com.roamroots.app.planner.domain.usecase.PredictBudgetUseCase;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * Màn hình kết quả. Có hai chế độ:
 * <ul>
 *   <li>Xem phương án NHÁP (mã có trong {@link DraftItineraryStore}): hiển thị từ bộ nhớ, chưa lưu.
 *       {@link #onChooseClicked()} mới ghi phương án này vào Room và bỏ các nháp còn lại.</li>
 *   <li>Xem lịch trình đã lưu: quan sát từ Room.</li>
 * </ul>
 * Ngân sách được TÍNH LẠI mỗi lần dữ liệu đổi (rất rẻ), nên đổi chính sách ngân sách không làm lịch
 * trình cũ lỗi thời.
 */
@HiltViewModel
public class ResultViewModel extends ViewModel {
    // Nơi lấy lịch trình (chỉ của tài khoản đang đăng nhập).
    private final ItineraryRepository repository;
    // Nơi giữ các phương án nháp chưa lưu.
    private final DraftItineraryStore draftStore;
    // Luồng nền để ghi DB.
    private final AppExecutors executors;
    // Tính phân bổ ngân sách từ tổng ngân sách, số ngày, số người, lưu trú, phong cách.
    private final PredictBudgetUseCase predictBudget;
    // So sánh lịch trình thực tế với ngân sách để ra cảnh báo (di chuyển, ăn uống, tham quan vượt
    // mức...).
    private final BudgetReconciler reconciler;
    // Trạng thái gửi ra màn hình; Mediator cho phép đổi nguồn dữ liệu khi load() chuyển sang lịch trình
    // khác.
    private final MediatorLiveData<ResultUiState> uiState = new MediatorLiveData<>();
    // Sự kiện một lần sau khi bấm "Chọn lịch trình này": true = đã lưu, false = lưu lỗi.
    private final MutableLiveData<Event<Boolean>> saveEvent = new MutableLiveData<>();
    // Đang ghi DB; chống bấm đôi nút chọn.
    private boolean saving;

    // Nguồn dữ liệu hiện tại từ Room.
    private LiveData<Itinerary> source;
    // Mã lịch trình đã nạp, để bỏ qua việc nạp lại cùng một mã.
    private String loadedId;

    // Hilt truyền các phụ thuộc.
    @Inject
    public ResultViewModel(ItineraryRepository repository, PredictBudgetUseCase predictBudget,
                           BudgetReconciler reconciler, DraftItineraryStore draftStore,
                           AppExecutors executors) {
        this.repository = repository;
        this.predictBudget = predictBudget;
        this.reconciler = reconciler;
        this.draftStore = draftStore;
        this.executors = executors;
    }

    // Bản chỉ đọc cho Fragment.
    public LiveData<ResultUiState> getUiState() { return uiState; }

    /** Sự kiện một lần sau khi chọn phương án: true = đã lưu vào Lịch sử, false = lưu thất bại. */
    public LiveData<Event<Boolean>> getSaveEvent() { return saveEvent; }

    /** Nạp một lịch trình; gọi lại với cùng id thì không làm gì (xoay màn hình). */
    // Các bước: bỏ qua nếu cùng mã -> gỡ nguồn cũ -> nếu là nháp thì hiện từ bộ nhớ -> ngược lại đặt
    // LOADING và quan sát lịch trình từ Room.
    public void load(String itineraryId) {
        // Cùng mã (ví dụ xoay màn hình): không làm lại.
        if (itineraryId.equals(loadedId)) {
            return;
        }
        if (source != null) {
            // Ngừng nghe nguồn cũ để không nhận cập nhật của lịch trình khác.
            uiState.removeSource(source);
            source = null;
        }
        // Ghi nhớ mã đang nạp.
        loadedId = itineraryId;

        // Phương án nháp: hiện thẳng từ bộ nhớ, KHÔNG đụng tới Room.
        Itinerary draft = draftStore.find(itineraryId);
        if (draft != null) {
            uiState.setValue(buildSuccess(draft, true));
            return;
        }

        // Báo đang tải.
        uiState.setValue(ResultUiState.loading());
        // Room phát lại mỗi khi dữ liệu lịch trình này đổi.
        source = repository.observe(itineraryId);
        // Mỗi lần có dữ liệu mới thì gọi onItineraryChanged.
        uiState.addSource(source, new Observer<Itinerary>() {
            @Override
            public void onChanged(Itinerary itinerary) {
                onItineraryChanged(itinerary);
            }
        });
    }

    /**
     * Dữ liệu từ Room đổi: null nghĩa là đã bị xóa; ngược lại tính lại ngân sách và cảnh báo rồi phát
     * trạng thái SUCCESS.
     */
    private void onItineraryChanged(Itinerary itinerary) {
        // Không còn lịch trình (người dùng đã xóa hoặc không phải của tài khoản này).
        if (itinerary == null) {
            uiState.setValue(ResultUiState.notFound()); // đã bị xóa
            return;
        }
        // Phát kết quả cho màn hình (lịch trình đã lưu nên không phải nháp).
        uiState.setValue(buildSuccess(itinerary, false));
    }

    // Tính ngân sách và cảnh báo rồi dựng trạng thái SUCCESS.
    private ResultUiState buildSuccess(Itinerary itinerary, boolean isDraft) {
        // Tính ngân sách từ các thông số lịch trình (không lưu DB nên luôn theo chính sách hiện hành).
        BudgetBreakdown budget = predictBudget.execute(itinerary.getTotalBudget(),
                itinerary.getTotalDays(), itinerary.getTravelers(), itinerary.hasLodging(),
                itinerary.getStyle());
        // Đối chiếu ngân sách với chi phí thật của lịch trình để ra cảnh báo.
        BudgetWarning warning = reconciler.reconcile(budget, itinerary);
        return ResultUiState.success(itinerary, budget, warning, isDraft);
    }

    /**
     * Người dùng bấm "Chọn lịch trình này": chỉ phương án nháp đang xem mới được ghi vào Room (luồng
     * nền); xong thì bỏ hết nháp (các phương án còn lại bị loại) và phát sự kiện. Lưu lỗi thì giữ
     * nguyên nháp để bấm lại được. Bấm đôi hoặc bấm khi không phải nháp thì bỏ qua.
     */
    public void onChooseClicked() {
        ResultUiState current = uiState.getValue();
        if (saving || current == null || !current.isDraft || current.itinerary == null) {
            return;
        }
        saving = true;
        final Itinerary chosen = current.itinerary;
        executors.io().execute(() -> {
            boolean ok;
            try {
                repository.save(chosen);
                ok = true;
            } catch (RuntimeException e) {
                ok = false;
            }
            final boolean saved = ok;
            executors.postToMain(() -> {
                saving = false;
                if (saved) {
                    draftStore.clear();
                }
                saveEvent.setValue(new Event<>(saved));
            });
        });
    }
}
