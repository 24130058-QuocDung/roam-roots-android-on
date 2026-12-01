package com.roamroots.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.Nullable;

import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.NavigationUI;

import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.roamroots.app.account.data.SessionManager;
import com.roamroots.app.account.data.User;
import com.roamroots.app.account.ui.LoginActivity;
import com.roamroots.app.core.AppExecutors;
import com.roamroots.app.core.BaseActivity;
import com.roamroots.app.databinding.ActivityMainBinding;
import com.roamroots.app.db.AppDatabase;
import com.roamroots.app.feature.passport.service.TrackingController;
import com.roamroots.app.mascot.presentation.MascotEntryEvent;
import com.roamroots.app.mascot.presentation.MascotFragment;
import com.roamroots.app.mascot.presentation.MascotOverlay;

import javax.inject.Inject;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Activity chính chứa thanh điều hướng dưới và NavHostFragment (các tab Bản đồ, AI Planner, Hộ chiếu,
 * Hồ sơ...).
 * Cũng là nơi đảm bảo chỉ người đã đăng nhập mới ở lại và bật lại dịch vụ theo dõi vị trí khi cần.
 */
@AndroidEntryPoint
public class MainActivity extends BaseActivity<ActivityMainBinding> {

    /** Chức năng 3: bật lại Service theo dõi nếu người dùng đã bật mà hệ thống đã tắt nó. */
    // Điều khiển Service theo dõi vị trí. Hilt tự điền vào field sau khi Activity được tạo.
    @Inject TrackingController trackingController;
    /** Chức năng 6: chưa đăng nhập thì quay về màn đăng nhập. */
    // Cho biết ai đang đăng nhập.
    @Inject SessionManager sessionManager;
    // Bé Méo: dùng để lấy tên người dùng cho lời chào sau đăng nhập.
    @Inject AppDatabase database;
    @Inject AppExecutors executors;

    // Bé Méo nổi trên màn hình chính.
    private MascotOverlay mascotOverlay;
    private NavController navController;

    @Nullable
    public MascotOverlay getMascotOverlay() {
        return mascotOverlay;
    }

    // Mỗi lần chạm màn hình thì báo cho Bé Méo biết người dùng đang hoạt động (để không tự ngủ).
    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (ev.getActionMasked() == MotionEvent.ACTION_DOWN && mascotOverlay != null) {
            mascotOverlay.onUserScreenActivity();
        }
        return super.dispatchTouchEvent(ev);
    }

    public void setMascotOverlayVisible(boolean visible) {
        if (mascotOverlay == null) return;
        if (navController != null && navController.getCurrentDestination() != null
                && navController.getCurrentDestination().getId() == R.id.mascotFragment) {
            mascotOverlay.setVisible(false);
            return;
        }
        mascotOverlay.setVisible(visible);
    }

    // Tạo ViewBinding từ activity_main.xml (lớp cha BaseActivity gọi hàm này).
    @Override
    protected ActivityMainBinding inflateBinding(LayoutInflater inflater) {
        return ActivityMainBinding.inflate(inflater);
    }

    // Cấu hình giao diện sau khi binding sẵn sàng.
    @Override
    protected void setupUI() {
        // Tìm NavHostFragment (khung chứa các màn hình) trong layout.
        NavHostFragment navHostFragment = (NavHostFragment) getSupportFragmentManager()
                .findFragmentById(R.id.nav_host_fragment);
        // Không tìm thấy (layout lỗi): thoát sớm thay vì crash.
        if (navHostFragment == null) return;

        // Bộ điều khiển điều hướng giữa các màn.
        navController = navHostFragment.getNavController();
        // Nối thanh tab dưới với nav graph: bấm tab thì đổi màn, đổi màn thì sáng tab tương ứng.
        NavigationUI.setupWithNavController(binding.bottomNav, navController);

        // Màn kết quả không phải một tab, nên giữ tab AI Planner sáng (như mẫu thiết kế).
        // Mỗi khi đổi màn hình thì kiểm tra xem có phải màn kết quả không.
        navController.addOnDestinationChangedListener((controller, destination, arguments) -> {
            // Màn kết quả không có tab riêng nên giữ tab AI Planner ở trạng thái đang chọn.
            if (destination.getId() == R.id.resultFragment) {
                binding.bottomNav.getMenu().findItem(R.id.plannerFragment).setChecked(true);
            }
        });

        // Bắt đầu theo dõi con dấu mới chưa xem để hiện chấm báo.
        observeUnrevealedStamps();

        // Bé Méo (mascot): thêm vào cuối, không thay đổi luồng điều hướng ở trên.
        setupMascot();
    }

    /** Gắn Bé Méo nổi, nút mở màn Bé Méo và lời chào theo từng màn hình. */
    private void setupMascot() {
        mascotOverlay = MascotOverlay.attach(this, 84, null);
        navController.addOnDestinationChangedListener((controller, destination, arguments) -> {
            boolean mascotScreen = destination.getId() == R.id.mascotFragment;
            mascotOverlay.setVisible(!mascotScreen);
            mascotOverlay.setScreenEvent(MascotEntryEvent.forDestination(destination.getId()));
            if (!mascotScreen) {
                mascotOverlay.onUserScreenActivity();
            }
        });

        // Mèo quay lưng: CHỈ kích hoạt khi người dùng vừa đăng ký hoặc đăng nhập thành công.
        if (MascotOverlay.justAuthenticated) {
            MascotOverlay.justAuthenticated = false;
            final int userId = sessionManager.getUserId();
            executors.io().execute(() -> {
                User user = database.userDao().findById(userId);
                final String name = user == null ? null : user.getName();
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    mascotOverlay.playPostAuthTurnBackSequence(name);
                });
            });
        }

        // Đang ở màn Bé Méo mà bấm tab dưới thì thoát màn Bé Méo và về đúng tab đó.
        binding.bottomNav.setOnItemSelectedListener(item -> {
            if (navController.getCurrentDestination() != null
                    && navController.getCurrentDestination().getId() == R.id.mascotFragment) {
                navController.popBackStack(R.id.mascotFragment, true);
            }
            return NavigationUI.onNavDestinationSelected(item, navController);
        });
        binding.bottomNav.setOnItemReselectedListener(item -> {
            if (navController.getCurrentDestination() != null
                    && navController.getCurrentDestination().getId() == R.id.mascotFragment) {
                navController.popBackStack(R.id.mascotFragment, true);
            } else {
                navController.popBackStack(item.getItemId(), false);
            }
        });

        binding.getRoot().findViewById(R.id.btn_open_mascot).setOnClickListener(v -> {
            if (navController.getCurrentDestination() != null
                    && navController.getCurrentDestination().getId() != R.id.mascotFragment) {
                int currentId = navController.getCurrentDestination().getId();
                String entryEvent = MascotEntryEvent.forDestination(currentId);
                Bundle args = MascotFragment.createArguments(entryEvent);
                navController.navigate(R.id.mascotFragment, args);
            }
        });

        navController.addOnDestinationChangedListener((controller, destination, arguments) -> {
            FloatingActionButton mascotButton = binding.getRoot().findViewById(R.id.btn_open_mascot);
            boolean mascotScreen = destination.getId() == R.id.mascotFragment;
            // Ẩn nút Bé Méo nổi ở màn Kết quả để không che nút "Chọn lịch trình này".
            boolean hideFab = mascotScreen || destination.getId() == R.id.resultFragment;
            mascotButton.setVisibility(hideFab ? View.GONE : View.VISIBLE);
            if (!mascotScreen) {
                int iconRes = (destination.getId() == R.id.passportFragment)
                        ? R.drawable.meo_hop57_passport
                        : R.drawable.bong_bong;
                mascotButton.setImageResource(iconRes);
            }
        });
    }

    /** Chấm báo trên tab Hộ chiếu khi có con dấu mới mà người dùng chưa xem. */
    // Theo dõi trạng thái màn Hộ chiếu để bật/tắt chấm đỏ trên tab.
    private void observeUnrevealedStamps() {
        // Dùng HomeViewModel của Hộ chiếu (gắn với Activity nên các tab dùng chung một thể hiện).
        com.roamroots.app.feature.passport.home.HomeViewModel vm = new ViewModelProvider(this)
                .get(com.roamroots.app.feature.passport.home.HomeViewModel.class);
        // Mỗi khi trạng thái đổi: còn con dấu chưa xem thì hiện chấm, hết thì ẩn.
        vm.getHomeUiState().observe(this, state -> {
            if (state != null && state.hasUnrevealed()) {
                // Tạo (hoặc lấy) chấm báo trên tab Hộ chiếu.
                binding.bottomNav.getOrCreateBadge(R.id.passportFragment);
            } else {
                // Gỡ chấm báo khi không còn gì mới.
                binding.bottomNav.removeBadge(R.id.passportFragment);
            }
        });
    }

    // Chạy mỗi lần màn hình hiện ra: kiểm tra đăng nhập rồi bật dịch vụ theo dõi.
    @Override
    protected void onStart() {
        super.onStart();
        // Không có phiên đăng nhập (ví dụ vừa đăng xuất hoặc phiên bị xóa): quay về màn đăng nhập.
        if (!sessionManager.isLoggedIn()) {
            Intent intent = new Intent(this, LoginActivity.class);
            // Xóa toàn bộ màn cũ và mở LoginActivity như task mới để Back không quay lại màn chính.
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
            return;
        }
        // Đã đăng nhập: nếu người dùng đã bật theo dõi mà hệ thống tắt Service thì bật lại.
        trackingController.ensureRunning(this);
    }
}
