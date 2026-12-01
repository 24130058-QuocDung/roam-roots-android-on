package com.roamroots.app.account.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.SwitchCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.roamroots.app.R;
import com.roamroots.app.account.viewmodel.SettingsViewModel;
import com.roamroots.app.core.ui.PageHeader;

import dagger.hilt.android.AndroidEntryPoint;

/** Cài đặt: thông báo đóng dấu, dọn dữ liệu tạm và đăng xuất. */
@AndroidEntryPoint
public class SettingsFragment extends Fragment {

    // Truyền layout fragment_settings cho lớp cha.
    public SettingsFragment() {
        super(R.layout.fragment_settings);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        // Gắn nút quay lại của thanh tiêu đề.
        PageHeader.setupBack(view);

        // ViewModel giữ trạng thái cài đặt và xử lý đăng xuất.
        SettingsViewModel viewModel = new ViewModelProvider(this).get(SettingsViewModel.class);
        // Công tắc bật/tắt thông báo khi đóng dấu thành công.
        SwitchCompat swStampAlerts = view.findViewById(R.id.swStampAlerts);

        // Đồng bộ công tắc với giá trị đang lưu. Chỉ gọi setChecked khi khác trạng thái hiện tại để
        // tránh kích hoạt listener vòng lặp.
        viewModel.getStampAlerts().observe(getViewLifecycleOwner(), enabled -> {
            if (enabled != null && swStampAlerts.isChecked() != enabled) {
                swStampAlerts.setChecked(enabled);
            }
        });
        // Người dùng gạt công tắc: lưu ngay giá trị mới vào cài đặt.
        swStampAlerts.setOnCheckedChangeListener((btn, isChecked) -> viewModel.setStampAlerts(isChecked));

        // Nút dọn dữ liệu tạm: xóa tệp trong cache ở luồng nền (không đụng tới hộ chiếu, lịch trình,
        // ảnh đại diện).
        view.findViewById(R.id.btnClearCache).setOnClickListener(v ->
                viewModel.clearCache(() -> {
                    // Callback có thể đến muộn sau khi Fragment đã bị gỡ; kiểm tra isAdded để không
                    // crash khi gọi requireContext().
                    if (isAdded()) {
                        Toast.makeText(requireContext(), "Đã dọn dẹp dữ liệu tạm!", Toast.LENGTH_SHORT).show();
                    }
                }));

        // Nút Đăng xuất: hiện hộp thoại xác nhận trước (tránh bấm nhầm).
        view.findViewById(R.id.btnLogout).setOnClickListener(v ->
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle("Đăng xuất")
                        .setMessage("Bạn có chắc chắn muốn đăng xuất khỏi tài khoản?")
                        .setPositiveButton("Đồng ý", (dialog, which) -> {
                            // Đồng ý: dừng theo dõi vị trí, xóa bộ đếm check-in và xóa phiên đăng nhập.
                            viewModel.logout();
                            Intent intent = new Intent(requireContext(), LoginActivity.class);
                            // Xóa toàn bộ các màn đã mở trong task rồi mở LoginActivity như một task
                            // mới, để nút Back không quay lại được màn của tài khoản cũ.
                            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                            startActivity(intent);
                            // Đóng MainActivity đang chứa Fragment này.
                            requireActivity().finish();
                        })
                        .setNegativeButton("Hủy", null)
                        .show());
    }
}
