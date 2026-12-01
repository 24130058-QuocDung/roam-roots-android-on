package com.roamroots.app.account.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;

import com.roamroots.app.R;
import com.roamroots.app.account.data.User;
import com.roamroots.app.account.domain.UserStatistics;
import com.roamroots.app.account.viewmodel.ProfileViewModel;


import dagger.hilt.android.AndroidEntryPoint;

/** Tab "Hồ sơ" (chức năng 7): thông tin, thống kê hộ chiếu/lịch trình, lối vào sửa hồ sơ, đổi mật khẩu, cài đặt. */
@AndroidEntryPoint
public class ProfileFragment extends Fragment {
    // Ảnh đại diện.
    private ImageView ivAvatar;
    // Họ tên.
    private TextView tvFullName;
    // Danh hiệu du lịch (ví dụ "Nhà thám hiểm Sài Gòn").
    private TextView tvTravelTitle;
    // Số con dấu đã đóng.
    private TextView tvStamps;
    // Số huy hiệu đã mở.
    private TextView tvBadges;
    // Số lịch trình đã tạo.
    private TextView tvItineraries;

    // Truyền layout fragment_profile cho lớp cha.
    public ProfileFragment() {
        super(R.layout.fragment_profile);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        // Tìm các View trong layout một lần ở đây rồi giữ vào field để dùng lại khi dữ liệu đổi.
        ivAvatar = view.findViewById(R.id.ivProfileAvatar);
        tvFullName = view.findViewById(R.id.tvFullName);
        tvTravelTitle = view.findViewById(R.id.tvTravelTitle);
        tvStamps = view.findViewById(R.id.tvStampCount);
        tvBadges = view.findViewById(R.id.tvUnlockedBadges);
        tvItineraries = view.findViewById(R.id.tvCreatedItineraries);

        // ViewModel cung cấp thông tin người dùng và thống kê.
        ProfileViewModel viewModel = new ViewModelProvider(this).get(ProfileViewModel.class);
        // Mỗi khi hồ sơ đổi (ví dụ vừa sửa xong) thì showUser chạy lại và màn hình tự cập nhật.
        viewModel.getUser().observe(getViewLifecycleOwner(), this::showUser);
        // Mỗi khi có con dấu/huy hiệu/lịch trình mới thì showStatistics chạy lại.
        viewModel.getStatistics().observe(getViewLifecycleOwner(), this::showStatistics);

        // Nút "Sửa hồ sơ": mở EditProfileActivity (là Activity riêng nên dùng Intent).
        view.findViewById(R.id.btnOpenEditProfile).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), EditProfileActivity.class)));
        // Nút "Đổi mật khẩu": điều hướng trong nav_graph sang ChangePasswordFragment.
        view.findViewById(R.id.btnOpenChangePassword).setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.action_profile_to_changePassword));
        // Nút "Cài đặt": điều hướng sang SettingsFragment.
        view.findViewById(R.id.btnOpenSettings).setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.action_profile_to_settings));
    }

    /**
     * Đổ thông tin người dùng lên màn hình. Null nghĩa là Room chưa trả dữ liệu hoặc tài khoản không
     * còn: bỏ qua.
     */
    private void showUser(@Nullable User user) {
        if (user == null) return;
        tvFullName.setText(user.getName());
        // Danh hiệu có thể rỗng với tài khoản cũ: khi đó dùng chuỗi mặc định trong strings.xml.
        String title = user.getTravelTitle();
        tvTravelTitle.setText(title != null && !title.isEmpty() ? title : getString(R.string.profile_default_title));
        // Tải ảnh đại diện từ tệp trong bộ nhớ trong (rỗng thì hiện ảnh mặc định).
        AvatarLoader.load(this, ivAvatar, user.getAvatarUrl());
    }

    /**
     * Đổ 3 con số thống kê lên màn hình (String.valueOf vì setText cần chuỗi, nếu truyền int nó sẽ hiểu
     * là mã tài nguyên).
     */
    private void showStatistics(@Nullable UserStatistics stats) {
        if (stats == null) return;
        tvStamps.setText(String.valueOf(stats.stamps));
        tvBadges.setText(String.valueOf(stats.badges));
        tvItineraries.setText(String.valueOf(stats.itineraries));
    }
}
