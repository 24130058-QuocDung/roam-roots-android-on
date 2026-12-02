package com.roamroots.app.feature.passport.ui;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.ViewModel;

import com.roamroots.app.core.AppExecutors;
import com.roamroots.app.core.location.LocationRepository;
import com.roamroots.app.core.model.LocationSample;
import com.roamroots.app.core.model.PassportPlace;
import com.roamroots.app.feature.passport.domain.BadgeCatalog;
import com.roamroots.app.feature.passport.domain.CheckInPolicy;
import com.roamroots.app.feature.passport.domain.PassportRepository;
import com.roamroots.app.feature.passport.domain.model.Badge;
import com.roamroots.app.feature.passport.domain.model.PassportEntry;
import com.roamroots.app.feature.passport.domain.model.StampResult;
import com.roamroots.app.feature.passport.domain.model.StampStatus;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/** Điều phối màn Hộ chiếu. Không giữ Fragment, Activity hay Context. */
// Ba luồng dữ liệu ra màn hình: uiState (các trang sổ), summary (thẻ tóm tắt), nearby (địa điểm gần
// bạn).
// Mỗi luồng là MediatorLiveData gộp nhiều nguồn: chỉ phát khi đã đủ dữ liệu, và phát lại khi bất kỳ
// nguồn nào đổi.
@HiltViewModel
public class PassportViewModel extends ViewModel {
    // Nguồn dữ liệu hộ chiếu (Room), đã gắn theo tài khoản đang đăng nhập.
    private final PassportRepository repository;
    // Luồng nền để ghi DB.
    private final AppExecutors executors;
    // Danh mục toàn bộ huy hiệu.
    private final BadgeCatalog badgeCatalog;
    // Nguồn vị trí thiết bị (chỉ chạy GPS khi có người quan sát).
    private final LocationRepository locationRepository;
    // Luật kiểm tra mẫu vị trí và bán kính; dùng lại khi người dùng tự xác nhận đóng dấu.
    private final CheckInPolicy checkInPolicy;
    // Trạng thái sổ con dấu.
    private final MediatorLiveData<PassportUiState> uiState = new MediatorLiveData<>();
    // Dữ liệu tóm tắt ở đầu màn hình.
    private final MediatorLiveData<PassportSummary> summary = new MediatorLiveData<>();
    // Dữ liệu thẻ "gần bạn".
    private final MediatorLiveData<NearbyUiModel> nearby = new MediatorLiveData<>();

    // Các địa điểm còn chờ đóng dấu (null cho tới khi Room trả về).
    private List<PassportPlace> pendingPlaces;
    // Vị trí mới nhất (null nếu chưa có).
    private LocationSample lastSample;
    // Đã bắt đầu nghe vị trí chưa, để không đăng ký nguồn hai lần.
    private boolean locationAttached;

    // Mọi mục sổ (điểm + dấu nếu có); một trong ba mảnh dữ liệu cần để dựng sổ.
    private List<PassportEntry> entries;
    // Bảng mã khu -> tên khu.
    private Map<String, String> zoneNames;
    // Các huy hiệu đã mở.
    private List<Badge> badges;

    // Hilt truyền các phụ thuộc.
    @Inject
    public PassportViewModel(PassportRepository repository, AppExecutors executors, BadgeCatalog badgeCatalog,
                             LocationRepository locationRepository, CheckInPolicy checkInPolicy) {
        this.repository = repository;
        this.checkInPolicy = checkInPolicy;
        this.locationRepository = locationRepository;
        this.executors = executors;
        this.badgeCatalog = badgeCatalog;

        // Nguồn 1: các mục sổ. Mỗi lần đổi thì lưu lại rồi thử dựng lại trạng thái.
        uiState.addSource(repository.observePassportEntries(), value -> {
            entries = value;
            recompute();
        });
        // Nguồn 2: tên khu vực.
        uiState.addSource(repository.observeZoneNames(), value -> {
            zoneNames = value;
            recompute();
        });
        // Nguồn 3: huy hiệu đã mở.
        uiState.addSource(repository.observeUnlockedBadges(), value -> {
            badges = value;
            recompute();
        });
        // Summary phụ thuộc cùng dữ liệu với uiState nên cần observer riêng để Mediator luôn hoạt động.
        // Tóm tắt dùng cùng dữ liệu với uiState nên đặt một observer riêng để Mediator luôn hoạt động
        // và tính lại cùng lúc.
        summary.addSource(uiState, ignored -> publishSummary());
        // Nguồn cho thẻ gần bạn: danh sách điểm chưa đóng dấu; đổi thì tính lại điểm gần nhất.
        nearby.addSource(repository.observePendingPlaces(), value -> {
            pendingPlaces = value;
            recomputeNearby();
        });
    }

    // Bản chỉ đọc.
    public LiveData<PassportSummary> getSummary() {
        return summary;
    }

    // Bản chỉ đọc.
    public LiveData<NearbyUiModel> getNearby() {
        return nearby;
    }

    /**
     * Gọi khi đã có quyền vị trí. GPS chỉ chạy khi có observer của getNearby() (màn đang mở),
     * và tự tắt khi màn đóng.
     */
    // Gọi khi đã có quyền vị trí. GPS chỉ chạy khi có người quan sát getNearby() (màn đang mở) và tự
    // tắt khi màn đóng.
    public void startNearby() {
        // Đã đăng ký rồi thì thôi.
        if (locationAttached) return;
        locationAttached = true;
        // Mỗi mẫu vị trí mới: lưu rồi tính lại điểm gần nhất.
        nearby.addSource(locationRepository.observeLocation(), sample -> {
            lastSample = sample;
            recomputeNearby();
        });
    }

    /** Chỉ phát trạng thái sổ khi đã có đủ ba nguồn. */
    /** Tính lại thẻ gần bạn; chưa có danh sách điểm chờ thì chưa làm gì. */
    private void recomputeNearby() {
        if (pendingPlaces == null) return;
        nearby.setValue(NearbyUiModel.compute(pendingPlaces, lastSample));
    }

    /** Phát tóm tắt khi đã có cả mục sổ lẫn huy hiệu. */
    private void publishSummary() {
        if (entries == null || badges == null) return;
        summary.setValue(PassportSummaryFactory.create(entries, badges, badgeCatalog.all()));
    }

    // Bản chỉ đọc.
    public LiveData<PassportUiState> getUiState() {
        return uiState;
    }

    /** Chỉ phát trạng thái khi đã có đủ ba nguồn. */
    private void recompute() {
        if (entries == null || zoneNames == null || badges == null) return;
        uiState.setValue(PassportUiStateFactory.create(entries, zoneNames, badges, badgeCatalog.all()));
    }

    /**
     * Gọi SAU KHI animation kết thúc. Không cập nhật trạng thái bằng tay vì Room tự phát lại dữ liệu.
     */
    // Không tự cập nhật trạng thái trong bộ nhớ: ghi DB là đủ, vì Room sẽ phát lại dữ liệu mới và mọi
    // luồng tự cập nhật theo.
    public void onRevealFinished(List<String> stampIds) {
        // Không có gì để đánh dấu.
        if (stampIds == null || stampIds.isEmpty()) return;
        // Sao chép danh sách vì lambda chạy ở luồng khác, tránh bị sửa từ bên ngoài.
        final List<String> ids = new ArrayList<>(stampIds);
        // Ghi isRevealed = 1 ở luồng nền.
        executors.io().execute(() -> repository.markRevealed(ids));
    }

    // ---- Xác nhận đóng dấu khi đang đứng trong bán kính ----

    /** Kết quả khi người dùng bấm "Đóng dấu" ở khung xác nhận. */
    public enum ConfirmOutcome { STAMPED, ALREADY_STAMPED, NOT_IN_RANGE, BAD_LOCATION }

    /**
     * Đóng dấu theo xác nhận của người dùng. Vẫn kiểm tra lại mẫu vị trí mới nhất bằng CheckInPolicy
     * (không giả lập, đủ chính xác, còn mới, trong bán kính) rồi ghi bằng vị trí thật, không tin vào
     * trạng thái cũ của giao diện. Ghi ở luồng nền, báo kết quả về luồng chính.
     */
    public void confirmStamp(String placeId, java.util.function.Consumer<ConfirmOutcome> onResult) {
        // Chụp dữ liệu ở luồng chính trước khi sang luồng nền.
        final LocationSample sample = lastSample;
        final PassportPlace place = findPending(placeId);
        if (sample == null || place == null || !checkInPolicy.isSampleValid(sample)) {
            if (place == null && sample != null) {
                // Điểm không còn chờ: coi như đã có dấu (Service vừa đóng).
                onResult.accept(ConfirmOutcome.ALREADY_STAMPED);
            } else {
                onResult.accept(ConfirmOutcome.BAD_LOCATION);
            }
            return;
        }
        if (!checkInPolicy.isWithinRadius(checkInPolicy.distanceMeters(sample, place))) {
            onResult.accept(ConfirmOutcome.NOT_IN_RANGE);
            return;
        }
        executors.io().execute(() -> {
            StampResult result = repository.saveStamp(place.getId(), sample.getLatitude(),
                    sample.getLongitude(), sample.getAccuracy());
            ConfirmOutcome outcome = result.getStatus() == StampStatus.STAMPED
                    ? ConfirmOutcome.STAMPED : ConfirmOutcome.ALREADY_STAMPED;
            executors.postToMain(() -> onResult.accept(outcome));
        });
    }

    /** Tìm điểm còn chờ theo mã; null nếu không còn (đã đóng dấu hoặc chưa có dữ liệu). */
    @androidx.annotation.Nullable
    private PassportPlace findPending(String placeId) {
        if (pendingPlaces == null || placeId == null) return null;
        for (PassportPlace p : pendingPlaces) {
            if (placeId.equals(p.getId())) return p;
        }
        return null;
    }

    // ---- Bé Méo: đố vui nhận dấu ----

    private final java.util.Random random = new java.util.Random();

    /** Chọn ngẫu nhiên một địa điểm chưa có dấu để Bé Méo đố; null nếu đã đủ dấu hoặc chưa có dữ liệu. */
    @androidx.annotation.Nullable
    public PassportPlace pickRandomUnstampedPlace() {
        if (pendingPlaces == null || pendingPlaces.isEmpty()) return null;
        return pendingPlaces.get(random.nextInt(pendingPlaces.size()));
    }

    /** Trả lời đúng đố vui thì đóng dấu địa điểm đó (lưu ở luồng nền, gọi lại onResult sau khi lưu). */
    public void stampByQuiz(PassportPlace place,
                            @androidx.annotation.Nullable java.util.function.Consumer<com.roamroots.app.feature.passport.domain.model.StampResult> onResult) {
        if (place == null) return;
        executors.io().execute(() -> {
            com.roamroots.app.feature.passport.domain.model.StampResult result = repository.saveStamp(
                    place.getId(), place.getLatitude(), place.getLongitude(), 5.0f);
            if (onResult != null) {
                onResult.accept(result);
            }
        });
    }
}