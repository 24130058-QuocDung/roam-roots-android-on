package com.roamroots.app.planner.presentation;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;
import androidx.lifecycle.ViewModel;

import com.roamroots.app.catalog.domain.Interest;
import com.roamroots.app.catalog.domain.InterestRepository;
import com.roamroots.app.core.AppExecutors;
import com.roamroots.app.core.Event;
import com.roamroots.app.planner.domain.model.FormInput;
import com.roamroots.app.planner.domain.model.Itinerary;
import com.roamroots.app.planner.domain.model.ItinerarySummary;
import com.roamroots.app.planner.domain.model.PlanError;
import com.roamroots.app.planner.domain.model.PlanOutcome;
import com.roamroots.app.planner.domain.model.TripRequest;
import com.roamroots.app.planner.domain.usecase.PlanTripUseCase;
import com.roamroots.app.planner.domain.validation.SoftWarning;
import com.roamroots.app.planner.domain.validation.TripRequestValidator;
import com.roamroots.app.planner.domain.validation.ValidationResult;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.Future;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * Điều phối màn hình nhập: kiểm tra form, chạy PlanTripUseCase ở luồng nền, phát trạng thái. Kết quả là
 * các phương án NHÁP đưa vào {@link DraftItineraryStore}; màn hình hiển thị chúng để người dùng xem và
 * chọn, KHÔNG lưu và KHÔNG tự chuyển màn. Không giữ Context hay View.
 *
 * <p>Chống ba lỗi thường gặp: (1) bấm đôi nút Tạo, (2) kết quả của lượt đã hủy quay về sau và ghi đè
 * trạng thái, (3) sự kiện một lần bị phát lại khi quay về màn hình. Lỗi (2) xử lý bằng "token": mỗi
 * lượt có số hiệu, kết quả mang số hiệu cũ bị bỏ, kể cả khi Future.cancel không kịp chặn.</p>
 */
@HiltViewModel
public class PlannerViewModel extends ViewModel {
    // Kiểm tra form.
    private final TripRequestValidator validator;
    // Use case tạo lịch trình (chạy ở luồng nền).
    private final PlanTripUseCase planTrip;
    // Luồng nền và luồng chính.
    private final AppExecutors executors;
    // Nguồn danh sách sở thích.
    private final InterestRepository interestRepository;
    // Nơi giữ các phương án nháp (dùng chung với màn Kết quả).
    private final DraftItineraryStore draftStore;

    // Trạng thái màn hình, khởi đầu là IDLE.
    private final MutableLiveData<PlannerUiState> uiState = new MutableLiveData<>(PlannerUiState.idle());
    // Sự kiện một lần: vừa tạo xong các phương án (kèm số phương án) để màn hình cuộn tới danh sách.
    private final MutableLiveData<Event<Integer>> optionsReadyEvent = new MutableLiveData<>();
    // Các thẻ phương án nháp cho danh sách "Các lựa chọn lịch trình".
    private final LiveData<List<ItinerarySummary>> draftCards;

    // Tác vụ đang chạy, giữ lại để hủy được.
    private Future<?> currentTask;
    // Số hiệu của lượt chạy hiện tại; mỗi lượt mới hoặc mỗi lần hủy thì tăng lên. Kết quả mang số hiệu
    // cũ bị bỏ.
    private int token = 0;

    // Hilt truyền phụ thuộc.
    @Inject
    public PlannerViewModel(TripRequestValidator validator, PlanTripUseCase planTrip,
                            AppExecutors executors, InterestRepository interestRepository,
                            DraftItineraryStore draftStore) {
        this.validator = validator;
        this.planTrip = planTrip;
        this.executors = executors;
        this.interestRepository = interestRepository;
        this.draftStore = draftStore;
        this.draftCards = Transformations.map(draftStore.observe(), list -> {
            List<ItinerarySummary> cards = new ArrayList<>();
            for (Itinerary it : list) {
                cards.add(ItinerarySummary.of(it));
            }
            return cards;
        });
    }

    public LiveData<PlannerUiState> getUiState() { return uiState; }

    /** Các phương án nháp để hiển thị thành thẻ; rỗng nếu chưa tạo hoặc đã chọn xong. */
    public LiveData<List<ItinerarySummary>> getDraftCards() { return draftCards; }

    /** Sự kiện một lần: đã tạo xong các phương án (số phương án), Fragment dùng để cuộn tới danh sách. */
    public LiveData<Event<Integer>> getOptionsReadyEvent() { return optionsReadyEvent; }

    /** Danh sách sở thích từ DB, để Fragment dựng chip (thêm sở thích mới không phải sửa code). */
    public LiveData<List<Interest>> getInterests() { return interestRepository.observeAll(); }

    // Các bước: (1) đang chạy thì bỏ qua; (2) kiểm tra form, sai thì báo lỗi theo ô và dừng; (3) báo
    // LOADING; (4) chạy use case ở luồng nền (chỉ TẠO phương án, không lưu); (5) kết quả đưa về luồng
    // chính kèm số hiệu để loại kết quả cũ.
    public void onGenerateClicked(FormInput form) {
        // Trạng thái hiện tại.
        PlannerUiState current = uiState.getValue();
        if (current != null && current.status == PlannerUiState.Status.LOADING) {
            return; // chống bấm đôi
        }
        // Kiểm tra dữ liệu form.
        ValidationResult validation = validator.validate(form);
        if (!validation.isValid()) {
            uiState.setValue(PlannerUiState.invalid(validation.getFieldErrors(),
                    validation.getSoftWarnings()));
            return;
        }
        // Cảnh báo mềm (không chặn), giữ để hiển thị cùng kết quả.
        final List<SoftWarning> warnings = validation.getSoftWarnings();
        // Yêu cầu đã chuẩn hóa dùng cho use case.
        final TripRequest request = validation.getRequest();
        uiState.setValue(PlannerUiState.loading(warnings));

        // Cấp số hiệu mới cho lượt này.
        final int myToken = ++token;
        // Chạy ở luồng nền và giữ Future để có thể hủy.
        currentTask = executors.io().submit(new Runnable() {
            @Override
            public void run() {
                // Kết quả của use case.
                PlanOutcome outcome;
                try {
                    // Việc nặng: lấy ứng viên, gọi AI hoặc thuật toán, sắp tuyến. Không ghi DB.
                    outcome = planTrip.execute(request);
                // Người dùng bấm Hủy: không báo gì.
                } catch (CancellationException e) {
                    return; // người dùng đã hủy: không báo gì
                // Lỗi không đoán trước: đổi thành mã UNKNOWN thay vì làm app sập.
                } catch (RuntimeException e) {
                    outcome = PlanOutcome.error(PlanError.UNKNOWN);
                }
                // Bản final để dùng trong lớp ẩn danh.
                final PlanOutcome result = outcome;
                // Đưa kết quả về luồng chính (chỉ luồng chính mới được cập nhật LiveData bằng
                // setValue).
                executors.postToMain(new Runnable() {
                    @Override
                    public void run() {
                        onOutcome(myToken, result, warnings);
                    }
                });
            }
        });
    }

    /** Người dùng bấm Hủy khi đang tải. */
    // Hủy việc đang chạy; nếu đang LOADING thì về IDLE.
    public void cancel() {
        // Tăng số hiệu và hủy tác vụ.
        abandonCurrentTask();
        PlannerUiState current = uiState.getValue();
        if (current != null && current.status == PlannerUiState.Status.LOADING) {
            uiState.setValue(PlannerUiState.idle());
        }
    }

    // Loại kết quả của lượt cũ (số hiệu khác); thành công thì đưa các phương án vào kho nháp, về IDLE
    // và báo "đã có phương án"; thất bại thì báo lỗi.
    private void onOutcome(int outcomeToken, PlanOutcome outcome, List<SoftWarning> warnings) {
        // Lượt này đã bị hủy hoặc đã có lượt mới hơn: bỏ kết quả.
        if (outcomeToken != token) {
            return; // lượt này đã bị hủy hoặc đã có lượt mới hơn
        }
        // Tác vụ đã xong.
        currentTask = null;
        if (outcome.isSuccess()) {
            // Nháp mới thay nháp cũ; chưa lưu gì vào DB cho tới khi người dùng chọn một phương án.
            draftStore.replace(outcome.getOptions());
            uiState.setValue(PlannerUiState.idle());
            optionsReadyEvent.setValue(new Event<>(outcome.getOptions().size()));
        } else {
            uiState.setValue(PlannerUiState.error(outcome.getError(), warnings));
        }
    }

    // token++ làm mọi kết quả đang bay vô hiệu; cancel(true) ngắt luồng nền (use case kiểm tra cờ ngắt
    // để dừng sớm).
    private void abandonCurrentTask() {
        token++;
        if (currentTask != null) {
            currentTask.cancel(true);
            currentTask = null;
        }
    }

    // ViewModel bị hủy khi rời màn hình hẳn: dừng việc đang chạy để không rò rỉ.
    @Override
    protected void onCleared() {
        abandonCurrentTask(); // rời màn hình: dừng việc đang chạy, không để rò rỉ
    }
}
