package com.roamroots.app.feature.passport.ui;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.ViewPager2;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.button.MaterialButton;
import com.roamroots.app.R;
import com.roamroots.app.core.permission.PermissionCallback;
import com.roamroots.app.core.permission.PermissionCoordinator;
import com.roamroots.app.core.permission.PermissionResult;
import com.roamroots.app.feature.passport.service.TrackingController;
import com.roamroots.app.feature.passport.service.TrackingService;

import java.util.ArrayList;
import java.util.Locale;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.inject.Inject;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Màn Hộ chiếu: vẽ sổ, chạy animation đóng mực và chứa công tắc “Tự động đóng dấu”.
 * Không tính khoảng cách, không truy cập Room.
 */
// Bốn khối chính của màn: (1) thẻ tóm tắt hạng/tiến độ/huy hiệu, (2) thẻ "Địa điểm gần bạn", (3) sổ con
// dấu nhiều trang (ViewPager2) kèm animation đóng dấu, (4) công tắc bật/tắt tự động đóng dấu (xin
// quyền, bật/tắt Service).
// Fragment chỉ lo hiển thị và gọi ViewModel/Controller; các tính toán nằm ở tầng Domain.
@AndroidEntryPoint
public class PassportFragment extends Fragment implements PermissionCallback, StampRevealController.Host {
    // Thời gian chờ (ms) để ViewPager lật xong sang trang chứa con dấu mới rồi mới chạy animation đóng
    // dấu, nếu không animation chạy trên trang chưa hiện.
    private static final long PAGE_SCROLL_DELAY_MS = 400L;

    // Điều khiển Service theo dõi vị trí (bật/tắt/hỏi trạng thái).
    @Inject TrackingController trackingController;

    // ViewModel cung cấp sổ, tóm tắt và địa điểm gần bạn.
    private PassportViewModel viewModel;
    // Gom việc xin các quyền cần cho theo dõi (vị trí, thông báo) và kiểm tra GPS đang bật.
    private PermissionCoordinator permissionCoordinator;

    // Sổ hộ chiếu nhiều trang, vuốt ngang để lật.
    private ViewPager2 viewPager;
    // Công tắc "Tự động đóng dấu".
    private SwitchCompat switchAutoStamp;
    // Dòng chữ trạng thái: đang chạy / đã bật / tắt.
    private TextView tvTrackingStatus;
    // Tiêu đề trang hiện tại (tên khu + số trang).
    private TextView tvPageTitle;
    // Dòng "chưa có địa điểm nào" khi sổ rỗng.
    private TextView tvEmpty;

    // Phần đầu màn: thẻ hộ chiếu, địa điểm gần bạn, thành tựu
    // Hạng hiện tại (Newbie, Explorer, Local).
    private TextView tvRank;
    // Dòng tiến độ "đã đóng X / Y".
    private TextView tvStampProgress;
    // Số huy hiệu đã mở.
    private TextView tvBadgeCount;
    // Thanh tiến độ phần trăm số dấu.
    private ProgressBar progressStamps;
    // Dải huy hiệu nổi bật (đã mở xếp trước).
    private RecyclerView rvFeaturedBadges;
    // Adapter của dải huy hiệu nổi bật (dùng lại BadgeAdapter của thư viện huy hiệu).
    private BadgeAdapter featuredAdapter;
    // Khối hiển thị địa điểm gần bạn khi tìm thấy.
    private View layoutNearbyFound;
    // Ảnh địa điểm gần nhất.
    private ImageView ivNearbyPhoto;
    // Tên địa điểm gần nhất.
    private TextView tvNearbyName;
    // Khoảng cách tới địa điểm đó.
    private TextView tvNearbyDistance;
    // Trạng thái: đủ gần để đóng dấu hay còn xa.
    private TextView tvNearbyStatus;
    // Lời nhắc khi chưa có vị trí, chưa bật quyền hoặc đã đóng hết dấu.
    private TextView tvNearbyHint;
    // Nút hành động của thẻ gần bạn: bật theo dõi, nhắc đứng yên hoặc dẫn đường.
    private MaterialButton btnNearbyAction;
    // Dữ liệu thẻ gần bạn mới nhất, để nút biết cần làm gì khi bấm.
    private NearbyUiModel currentNearby;

    // Khung hỏi "bạn đang ở đây, muốn đóng dấu không?" (chỉ hiện khi đứng trong bán kính).
    private View layoutArrivalPrompt;
    private TextView tvArrivalMessage;
    private MaterialButton btnArrivalStamp;
    private MaterialButton btnArrivalLater;
    // Điểm người dùng đã bấm "Để sau": không hỏi lại cho tới khi họ rời khỏi bán kính.
    private String dismissedPlaceId;

    // Bé Méo ở màn Hộ chiếu (hộp mèo + đố vui nhận dấu).
    private PassportMascotHelper mascotHelper;

    // Adapter các trang sổ.
    private StampPageAdapter pageAdapter;
    // Bộ điều phối hàng đợi animation đóng dấu và ánh sáng huy hiệu.
    private StampRevealController revealController;
    // Trạng thái sổ đang hiển thị (để cập nhật tiêu đề trang).
    private PassportUiState currentState;
    // Trạng thái mới đến trong lúc đang chạy animation; giữ lại và áp dụng sau để không làm đứt
    // animation.
    private PassportUiState deferredState;
    // Việc đã hẹn giờ (chờ lật trang xong); phải hủy khi View bị hủy.
    private Runnable pendingShowRunnable;

    // true khi đang chạy chuỗi animation.
    private boolean isAnimating;
    // true ở lần vẽ đầu: chỉ lúc đó mới tự nhảy tới trang đầu tiên có dấu chưa xem, các lần sau không
    // giật trang người dùng đang xem.
    private boolean firstRender = true;
    // true khi code tự đổi công tắc: listener bỏ qua để không tưởng người dùng vừa gạt.
    private boolean silentToggle;
    // Các điểm đã đưa vào hàng đợi animation trong lần xem này, tránh phát lại cùng một dấu hai lần.
    private final Set<String> animatedIds = new HashSet<>();

    // Phải tạo PermissionCoordinator ở đây vì nó đăng ký ActivityResultLauncher, mà việc đăng ký phải
    // xong trước khi Fragment ở trạng thái STARTED.
    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Phải tạo trước khi Fragment STARTED vì đăng ký ActivityResultLauncher.
        // Tham số thứ hai là nơi nhận kết quả xin quyền (chính Fragment này, qua PermissionCallback).
        permissionCoordinator = new PermissionCoordinator(this, this);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             // Nạp layout.
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_passport, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        // Lấy ViewModel.
        viewModel = new ViewModelProvider(this).get(PassportViewModel.class);

        // Tìm các View một lần rồi giữ vào field.
        viewPager = view.findViewById(R.id.viewPager);
        switchAutoStamp = view.findViewById(R.id.switchAutoStamp);
        tvTrackingStatus = view.findViewById(R.id.tvTrackingStatus);
        tvPageTitle = view.findViewById(R.id.tvPageTitle);
        tvEmpty = view.findViewById(R.id.tvEmpty);
        tvRank = view.findViewById(R.id.tvRank);
        tvStampProgress = view.findViewById(R.id.tvStampProgress);
        tvBadgeCount = view.findViewById(R.id.tvBadgeCount);
        progressStamps = view.findViewById(R.id.progressStamps);
        rvFeaturedBadges = view.findViewById(R.id.rvFeaturedBadges);
        layoutNearbyFound = view.findViewById(R.id.layoutNearbyFound);
        ivNearbyPhoto = view.findViewById(R.id.ivNearbyPhoto);
        tvNearbyName = view.findViewById(R.id.tvNearbyName);
        tvNearbyDistance = view.findViewById(R.id.tvNearbyDistance);
        tvNearbyStatus = view.findViewById(R.id.tvNearbyStatus);
        tvNearbyHint = view.findViewById(R.id.tvNearbyHint);
        btnNearbyAction = view.findViewById(R.id.btnNearbyAction);
        layoutArrivalPrompt = view.findViewById(R.id.layoutArrivalPrompt);
        tvArrivalMessage = view.findViewById(R.id.tvArrivalMessage);
        btnArrivalStamp = view.findViewById(R.id.btnArrivalStamp);
        btnArrivalLater = view.findViewById(R.id.btnArrivalLater);

        mascotHelper = new PassportMascotHelper(this, viewModel);
        mascotHelper.attach(view);

        // Bấm huy hiệu nào cũng mở thư viện huy hiệu.
        featuredAdapter = new BadgeAdapter(badge -> onBadgeGalleryClicked());
        rvFeaturedBadges.setAdapter(featuredAdapter);
        // Gắn hành động cho nút ở thẻ gần bạn.
        btnNearbyAction.setOnClickListener(v -> onNearbyActionClicked());
        btnArrivalStamp.setOnClickListener(v -> onArrivalStampClicked());
        btnArrivalLater.setOnClickListener(v -> {
            if (currentNearby != null) dismissedPlaceId = currentNearby.getPlaceId();
            layoutArrivalPrompt.setVisibility(View.GONE);
        });

        // Controller gọi ngược lại Fragment (Host) để chạy animation và báo khi xong.
        revealController = new StampRevealController(this);
        // Adapter trang dùng chung controller với các ô.
        pageAdapter = new StampPageAdapter(revealController);
        viewPager.setAdapter(pageAdapter);
        // Mỗi lần lật sang trang mới thì cập nhật tiêu đề trang.
        viewPager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                updatePageTitle(position);
            }
        });

        // Đồng bộ công tắc với trạng thái đã lưu mà không kích hoạt listener.
        setSwitchSilently(trackingController.isEnabled());
        // Người dùng gạt công tắc: chỉ xử lý khi không phải do code đổi.
        switchAutoStamp.setOnCheckedChangeListener((button, checked) -> {
            if (!silentToggle) onAutoStampToggled(checked);
        });
        // Nút mở thư viện huy hiệu.
        view.findViewById(R.id.btnBadges).setOnClickListener(v -> onBadgeGalleryClicked());

        // Hiển thị trạng thái theo dõi hiện tại.
        updateTrackingStatus();
        // Quan sát sổ con dấu.
        observeState();
        // Quan sát thẻ tóm tắt.
        observeSummary();
        // Quan sát thẻ địa điểm gần bạn.
        observeNearby();
    }

    // Quay lại màn (ví dụ từ màn Cài đặt hệ thống sau khi bật quyền): đồng bộ lại công tắc, trạng thái
    // và thẻ gần bạn.
    @Override
    public void onResume() {
        super.onResume();
        if (switchAutoStamp != null) {
            setSwitchSilently(trackingController.isEnabled());
            updateTrackingStatus();
            maybeStartNearby();
        }
    }

    // ---------------------------------------------------------------- Công tắc và quyền

    /** Bật thì kiểm tra điều kiện trước; tắt thì dừng Service ngay. */
    // Bật: phải xin đủ quyền và GPS trước (kết quả về onPermissionResult). Tắt: dừng Service ngay.
    void onAutoStampToggled(boolean enabled) {
        if (enabled) {
            permissionCoordinator.ensurePermissions();
        } else {
            trackingController.stop(requireContext());
            updateTrackingStatus();
        }
    }

    // Nhận kết quả kiểm tra quyền: đủ thì bắt đầu theo dõi, thiếu thì hướng dẫn người dùng.
    @Override
    public void onPermissionResult(PermissionResult result) {
        if (result == PermissionResult.GRANTED) {
            startTracking();
        } else {
            showGuidance(result);
        }
    }

    /**
     * Bật Service, cập nhật công tắc và trạng thái; nếu thiếu quyền thông báo thì nhắc nhẹ bằng
     * Snackbar (vẫn theo dõi được nhưng không hiện thông báo).
     */
    private void startTracking() {
        trackingController.start(requireContext());
        setSwitchSilently(true);
        updateTrackingStatus();
        maybeStartNearby();
        if (permissionCoordinator.isNotificationPermissionMissing() && getView() != null) {
            Snackbar.make(getView(), R.string.passport_notification_hint, Snackbar.LENGTH_LONG).show();
        }
    }

    /**
     * Quyền hoặc GPS chưa đủ: tắt công tắc và hiện hộp thoại chỉ dẫn kèm nút mở Cài đặt phù hợp.
     */
    private void showGuidance(final PermissionResult result) {
        setSwitchSilently(false);
        updateTrackingStatus();
        // Chọn lời hướng dẫn theo nguyên nhân: thiếu quyền vị trí hay chưa bật GPS.
        int message = result == PermissionResult.DENIED_LOCATION
                ? R.string.passport_guidance_location : R.string.passport_guidance_gps;
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.passport_guidance_title)
                .setMessage(message)
                .setPositiveButton(R.string.passport_open_settings, (dialog, which) -> openSettings(result))
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /**
     * Mở màn Cài đặt: thông tin ứng dụng (để cấp quyền) hoặc cài đặt vị trí (để bật GPS).
     */
    private void openSettings(PermissionResult result) {
        // Intent sẽ mở màn cài đặt tương ứng.
        Intent intent;
        if (result == PermissionResult.DENIED_LOCATION) {
            intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    // Trỏ tới trang cài đặt của đúng app này.
                    Uri.fromParts("package", requireContext().getPackageName(), null));
        } else {
            intent = new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS);
        }
        try {
            startActivity(intent);
            // Máy không có màn cài đặt đó (hiếm): bỏ qua, không crash.
        } catch (ActivityNotFoundException ignored) {
            // Máy không có màn cài đặt tương ứng.
        }
    }

    /** Đổi công tắc từ code mà không gọi logic bật/tắt (cờ silentToggle). */
    private void setSwitchSilently(boolean checked) {
        silentToggle = true;
        switchAutoStamp.setChecked(checked);
        silentToggle = false;
    }

    /** Ghi trạng thái: đang chạy (Service sống), đã bật nhưng chưa chạy, hoặc tắt. */
    private void updateTrackingStatus() {
        // Người dùng đã bật theo dõi chưa (cài đặt lưu lại).
        boolean on = trackingController.isEnabled();
        tvTrackingStatus.setText(on
                ? (TrackingService.isRunning() ? R.string.passport_status_running : R.string.passport_status_enabled)
                : R.string.passport_status_off);
    }


    // ---------------------------------------------------------------- Tổng hợp và "Địa điểm gần bạn"

    /** Quan sát thẻ tóm tắt. */
    private void observeSummary() {
        viewModel.getSummary().observe(getViewLifecycleOwner(), this::renderSummary);
    }

    /**
     * Đổ dữ liệu tóm tắt: hạng, tiến độ, phần trăm, số huy hiệu, dải huy hiệu nổi bật.
     */
    private void renderSummary(PassportSummary summary) {
        // Chưa có dữ liệu hoặc View đã hủy.
        if (summary == null || tvRank == null) return;
        tvRank.setText(summary.getRank());
        tvStampProgress.setText(getString(R.string.passport_stamp_progress,
                summary.getStampedCount(), summary.getTotalCount()));
        // Thanh tiến độ theo phần trăm đã tính sẵn.
        progressStamps.setProgress(summary.getProgressPercent());
        tvBadgeCount.setText(getString(R.string.passport_badge_count, summary.getUnlockedBadgeCount()));
        featuredAdapter.submit(summary.getFeaturedBadges());
    }

    /** Quan sát thẻ gần bạn và thử bật nguồn vị trí. */
    private void observeNearby() {
        viewModel.getNearby().observe(getViewLifecycleOwner(), this::renderNearby);
        maybeStartNearby();
    }

    /** Có quyền vị trí chính xác chưa. */
    private boolean hasLocationPermission() {
        return ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    /** Chỉ bật theo dõi vị trí cho thẻ "gần bạn" khi đã có quyền; chưa có thì thẻ hiện lời mời bật. */
    // Chỉ bật theo dõi vị trí cho thẻ này khi đã có quyền.
    private void maybeStartNearby() {
        if (viewModel != null && hasLocationPermission()) viewModel.startNearby();
    }

    // Ba trạng thái: FOUND (có địa điểm gần nhất chưa đóng dấu), NONE_LEFT (đã đóng hết), NO_LOCATION
    // (chưa có vị trí hoặc chưa cấp quyền).
    private void renderNearby(NearbyUiModel nearby) {
        if (nearby == null || tvNearbyHint == null) return;
        // Ghi nhớ để nút bấm biết đang ở trạng thái nào.
        currentNearby = nearby;
        switch (nearby.getState()) {
            // Hiện khối địa điểm: tên, khoảng cách, ảnh, trạng thái; nút là "đóng dấu" nếu đủ gần, "dẫn
            // đường" nếu còn xa.
            case FOUND:
                layoutNearbyFound.setVisibility(View.VISIBLE);
                tvNearbyHint.setVisibility(View.GONE);
                btnNearbyAction.setVisibility(View.VISIBLE);
                tvNearbyName.setText(nearby.getName());
                tvNearbyDistance.setText(formatDistance(nearby.getDistanceMeters()));
                ivNearbyPhoto.setImageResource(ResourceKeys.drawable(requireContext(),
                        nearby.getImageRef(), R.drawable.ic_stamp_placeholder));
                tvNearbyStatus.setText(nearby.canStamp()
                        ? R.string.passport_nearby_can_stamp : R.string.passport_nearby_far);
                btnNearbyAction.setText(nearby.canStamp()
                        ? R.string.passport_nearby_button_stamp : R.string.passport_nearby_button_navigate);
                break;
            // Đã đóng hết dấu: ẩn khối, hiện lời chúc, ẩn nút.
            case NONE_LEFT:
                layoutNearbyFound.setVisibility(View.GONE);
                tvNearbyHint.setVisibility(View.VISIBLE);
                tvNearbyHint.setText(R.string.passport_nearby_hint_done);
                btnNearbyAction.setVisibility(View.GONE);
                break;
            // Chưa có vị trí: nếu đã có quyền thì đang chờ định vị (ẩn nút), nếu chưa thì hiện lời mời
            // bật và nút bật.
            case NO_LOCATION:
            default:
                layoutNearbyFound.setVisibility(View.GONE);
                tvNearbyHint.setVisibility(View.VISIBLE);
                boolean waiting = hasLocationPermission();
                tvNearbyHint.setText(waiting
                        ? R.string.passport_nearby_hint_locating : R.string.passport_nearby_hint_enable);
                btnNearbyAction.setVisibility(waiting ? View.GONE : View.VISIBLE);
                btnNearbyAction.setText(R.string.passport_nearby_button_enable);
                break;
        }
        updateArrivalPrompt(nearby);
    }

    /**
     * Hiện khung xác nhận khi người dùng đang đứng trong bán kính của một địa điểm chưa có dấu.
     * Bấm "Để sau" thì ẩn cho tới khi họ rời bán kính (khi đó cờ dismissedPlaceId được xóa).
     */
    private void updateArrivalPrompt(NearbyUiModel nearby) {
        if (layoutArrivalPrompt == null) return;
        boolean inRange = nearby.getState() == NearbyUiModel.State.FOUND && nearby.canStamp();
        if (!inRange) {
            dismissedPlaceId = null;
            layoutArrivalPrompt.setVisibility(View.GONE);
            return;
        }
        if (nearby.getPlaceId().equals(dismissedPlaceId)) {
            layoutArrivalPrompt.setVisibility(View.GONE);
            return;
        }
        tvArrivalMessage.setText(getString(R.string.passport_arrival_message, nearby.getName()));
        layoutArrivalPrompt.setVisibility(View.VISIBLE);
    }

    /** Người dùng xác nhận: ViewModel kiểm tra lại vị trí rồi ghi dấu; sổ tự chạy animation đóng dấu. */
    private void onArrivalStampClicked() {
        NearbyUiModel nearby = currentNearby;
        if (nearby == null || nearby.getPlaceId() == null) return;
        final String name = nearby.getName();
        btnArrivalStamp.setEnabled(false);
        viewModel.confirmStamp(nearby.getPlaceId(), outcome -> {
            if (!isAdded() || getView() == null) return;
            btnArrivalStamp.setEnabled(true);
            int message;
            switch (outcome) {
                case STAMPED:
                    Snackbar.make(getView(), getString(R.string.passport_arrival_done, name),
                            Snackbar.LENGTH_LONG).show();
                    return;
                case ALREADY_STAMPED:
                    message = R.string.passport_arrival_already;
                    break;
                case NOT_IN_RANGE:
                    message = R.string.passport_arrival_out_of_range;
                    break;
                case BAD_LOCATION:
                default:
                    message = R.string.passport_arrival_bad_location;
                    break;
            }
            Snackbar.make(getView(), message, Snackbar.LENGTH_LONG).show();
        });
    }

    /**
     * Nút ở thẻ "gần bạn". Việc đóng dấu vẫn do Service tự làm khi đủ số lần xác nhận (không đóng tay),
     * nên khi đã ở trong bán kính nút chỉ bảo đảm theo dõi đang bật và nhắc người dùng đứng yên.
     */
    // Quan trọng: app KHÔNG đóng dấu bằng tay. Việc đóng dấu do Service tự làm sau vài lần xác nhận vị
    // trí liên tiếp (chống GPS nhiễu và gian lận). Vì vậy nút chỉ bảo đảm theo dõi đang bật, nhắc người
    // dùng đứng yên, hoặc dẫn đường nếu còn xa.
    private void onNearbyActionClicked() {
        // Lấy bản chụp để dùng nhất quán trong hàm.
        NearbyUiModel nearby = currentNearby;
        if (nearby == null) return;
        // Chưa có vị trí: bấm nút nghĩa là muốn bật theo dõi.
        if (nearby.getState() == NearbyUiModel.State.NO_LOCATION) {
            onAutoStampToggled(true);
            return;
        }
        // Không còn gì để làm.
        if (nearby.getState() != NearbyUiModel.State.FOUND) return;
        // Đã trong bán kính: bật theo dõi nếu đang tắt, hoặc nhắc đứng yên chờ xác nhận.
        if (nearby.canStamp()) {
            // Đã trong bán kính: dùng cùng luồng xác nhận với khung "Bạn đang ở đây".
            onArrivalStampClicked();
        } else {
            // Còn xa: dẫn đường tới đó.
            openNavigation(nearby);
        }
    }

    /** Dẫn đường bằng Google Maps (không tự vẽ tuyến); không có thì mở bằng trình duyệt. */
    // Mở Google Maps dẫn đường; không có app thì mở trang web; không được nữa thì báo.
    private void openNavigation(NearbyUiModel nearby) {
        // Chuỗi "vĩ độ,kinh độ" dùng cho cả hai kiểu liên kết.
        String latLng = nearby.getLatitude() + "," + nearby.getLongitude();
        // Liên kết kiểu google.navigation: mở thẳng chế độ dẫn đường.
        Intent maps = new Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=" + latLng));
        // Chỉ định app Google Maps để khỏi hiện hộp chọn.
        maps.setPackage("com.google.android.apps.maps");
        try {
            startActivity(maps);
            // Không cài Google Maps: thử mở trang web.
        } catch (ActivityNotFoundException e) {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://www.google.com/maps/dir/?api=1&destination=" + latLng)));
                // Cả trình duyệt cũng không có: báo người dùng.
            } catch (ActivityNotFoundException ignored) {
                if (getView() != null) {
                    Snackbar.make(getView(), R.string.passport_nearby_no_maps, Snackbar.LENGTH_LONG).show();
                }
            }
        }
    }

    /** Theo quy chuẩn Việt Nam: dưới 1 km hiện mét, từ 1 km hiện km với dấu phẩy thập phân. */
    // Dưới 1000 m: ghi mét; từ 1000 m: ghi km với một chữ số thập phân.
    private String formatDistance(int meters) {
        if (meters < 1000) return getString(R.string.passport_nearby_distance_m, meters);
        return getString(R.string.passport_nearby_distance_km,
                String.format(new Locale("vi", "VN"), "%.1f", meters / 1000.0));
    }

    // ---------------------------------------------------------------- Dữ liệu và vẽ

    /** Quan sát trạng thái sổ con dấu. */
    private void observeState() {
        viewModel.getUiState().observe(getViewLifecycleOwner(), this::renderEntries);
    }

    /** Đang chạy animation thì giữ trạng thái mới lại, áp dụng sau khi xong để không làm đứt animation. */
    // Nếu đang chạy animation thì giữ trạng thái mới lại; khi animation xong mới áp dụng (xem
    // onAnimationsFinished).
    private void renderEntries(PassportUiState state) {
        if (isAnimating) {
            deferredState = state;
            return;
        }
        applyState(state);
    }

    // Các bước: (1) lưu trạng thái, (2) ẩn/hiện dòng rỗng, (3) lập hàng đợi animation cho dấu chưa xem,
    // (4) nạp các trang, (5) lần đầu thì nhảy tới trang cần xem, (6) bắt đầu animation.
    private void applyState(PassportUiState state) {
        // Lưu để cập nhật tiêu đề trang.
        currentState = state;
        tvEmpty.setVisibility(state.getPages().isEmpty() ? View.VISIBLE : View.GONE);

        // Chuẩn bị hàng đợi TRƯỚC khi nạp trang để các ô chưa đến lượt được vẽ ẩn.
        // Danh sách dấu cần phát animation: dấu chưa xem và chưa từng được đưa vào hàng đợi.
        List<StampUiModel> toReveal = new ArrayList<>();
        for (StampUiModel m : state.unrevealedStamps()) {
            if (!animatedIds.contains(m.getPlaceId())) toReveal.add(m);
        }
        // Phải chuẩn bị hàng đợi TRƯỚC khi nạp trang, để các ô chưa đến lượt được vẽ ở dạng ẩn (nếu
        // không chúng hiện sẵn rồi mới "đóng").
        revealController.prepare(toReveal);
        // Nạp các trang vào sổ.
        pageAdapter.submit(state.getPages());

        // Lần vẽ đầu có dữ liệu: nhảy (không hoạt ảnh) tới trang đầu tiên chứa dấu chưa xem.
        if (firstRender && !state.getPages().isEmpty()) {
            firstRender = false;
            viewPager.setCurrentItem(state.getStartPageIndex(), false);
        }
        // Cập nhật tiêu đề cho trang đang hiện.
        updatePageTitle(viewPager.getCurrentItem());

        // Có dấu cần animation: đánh dấu đã đưa vào hàng đợi, bật cờ đang chạy.
        if (!toReveal.isEmpty()) {
            for (StampUiModel m : toReveal) animatedIds.add(m.getPlaceId());
            isAnimating = true;
            // Bắt đầu animation sau khi ViewPager vẽ xong các trang (post vào hàng đợi giao diện).
            viewPager.post(() -> revealController.begin());
        }
    }

    /** Ghi "Tên khu - Trang i/n" cho trang đang hiện; trang không hợp lệ thì để trống. */
    private void updatePageTitle(int position) {
        if (currentState == null || tvPageTitle == null) return;
        List<List<StampUiModel>> pages = currentState.getPages();
        if (position < 0 || position >= pages.size() || pages.get(position).isEmpty()) {
            tvPageTitle.setText("");
            return;
        }
        tvPageTitle.setText(getString(R.string.passport_page_title,
                pages.get(position).get(0).getZoneName(), position + 1, pages.size()));
    }

    // ---------------------------------------------------------------- StampRevealController.Host

    // Controller yêu cầu: chạy animation đóng dấu cho một ô. Nếu ô nằm ở trang khác thì lật sang trang
    // đó trước, đợi lật xong rồi mới cho ô hiện (markReady + rebind).
    @Override
    public void playStampAnimation(final StampUiModel stamp) {
        if (viewPager == null) return;
        // Tìm trang chứa địa điểm này.
        int page = pageAdapter.pageIndexOf(stamp.getPlaceId());
        // Không có trang chứa (dữ liệu đổi giữa chừng): báo controller giai đoạn này bị hủy để nó sang
        // dấu kế.
        if (page < 0) {
            revealController.onPhaseEnd(stamp.getPlaceId(), false);
            return;
        }
        // Độ trễ trước khi chạy animation: 0 nếu đã ở đúng trang.
        long delay = 0L;
        // Đang ở trang khác: lật có hoạt ảnh và chờ PAGE_SCROLL_DELAY_MS.
        if (viewPager.getCurrentItem() != page) {
            viewPager.setCurrentItem(page, true);
            delay = PAGE_SCROLL_DELAY_MS;
        }
        // Việc chạy sau khi lật xong: đánh dấu sẵn sàng rồi vẽ lại ô để ô hỏi controller và chạy
        // animation.
        pendingShowRunnable = () -> {
            revealController.markReady();
            pageAdapter.rebind(stamp.getPlaceId());
        };
        // Hẹn giờ chạy.
        viewPager.postDelayed(pendingShowRunnable, delay);
    }

    // Giai đoạn hai: huy hiệu mới mở. Hiện Snackbar tên huy hiệu rồi vẽ lại ô để chạy ánh sáng.
    @Override
    public void playBadgeShine(StampUiModel stamp) {
        if (viewPager == null) return;
        if (getView() != null) {
            Snackbar.make(getView(), getString(R.string.passport_badge_unlocked, stamp.getNewBadgeName()),
                    Snackbar.LENGTH_LONG).show();
        }
        revealController.markReady();
        pageAdapter.rebind(stamp.getPlaceId());
    }

    /** Chỉ gọi khi mọi animation đã kết thúc: lúc này mới đánh dấu đã xem. */
    // Chỉ gọi khi mọi animation đã chạy hết: lúc này mới báo ViewModel đánh dấu các dấu đã xem (nếu
    // thoát giữa chừng thì lần sau animation chạy lại).
    @Override
    public void onAnimationsFinished(List<String> stampIds) {
        // Hết animation, cho phép áp dụng trạng thái mới.
        isAnimating = false;
        // Ghi vào DB rằng các dấu này đã được xem (isRevealed = 1).
        viewModel.onRevealFinished(stampIds);
        // Có trạng thái đến trong lúc animation: áp dụng ngay bây giờ.
        if (deferredState != null) {
            PassportUiState next = deferredState;
            deferredState = null;
            applyState(next);
        }
    }

    /** Mở màn thư viện huy hiệu qua nav_graph. */
    void onBadgeGalleryClicked() {
        NavHostFragment.findNavController(this).navigate(R.id.action_passportFragment_to_badgeGalleryFragment);
    }

    // Dọn sạch mọi tham chiếu tới View để không rò rỉ bộ nhớ: hủy animation, hủy việc hẹn giờ, gỡ
    // adapter, xóa trạng thái, đặt lại các cờ để lần mở sau chạy như lần đầu.
    @Override
    public void onDestroyView() {
        if (mascotHelper != null) {
            mascotHelper.release();
            mascotHelper = null;
        }
        // Thoát giữa chừng: không đánh dấu đã xem; lần sau mở lại animation chạy lại.
        if (revealController != null) revealController.cancelAll();
        if (viewPager != null) {
            if (pendingShowRunnable != null) viewPager.removeCallbacks(pendingShowRunnable);
            viewPager.setAdapter(null);
        }
        pendingShowRunnable = null;
        deferredState = null;
        currentState = null;
        isAnimating = false;
        firstRender = true;
        animatedIds.clear();
        viewPager = null;
        pageAdapter = null;
        if (rvFeaturedBadges != null) rvFeaturedBadges.setAdapter(null);
        rvFeaturedBadges = null;
        featuredAdapter = null;
        tvRank = null;
        tvNearbyHint = null;
        currentNearby = null;
        dismissedPlaceId = null;
        layoutArrivalPrompt = null;
        tvArrivalMessage = null;
        btnArrivalStamp = null;
        btnArrivalLater = null;
        super.onDestroyView();
    }
}