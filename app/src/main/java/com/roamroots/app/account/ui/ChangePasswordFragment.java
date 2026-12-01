package com.roamroots.app.account.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;

import com.roamroots.app.R;
import com.roamroots.app.account.viewmodel.AuthResult;
import com.roamroots.app.account.viewmodel.ChangePasswordViewModel;
import com.roamroots.app.core.ui.PageHeader;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Màn Đổi mật khẩu: 3 ô nhập (hiện tại, mới, xác nhận) và nút gửi.
 * Fragment chỉ lo giao diện: đọc chữ trong ô, gọi ViewModel, rồi phản ứng với kết quả (khóa nút, hiện
 * Toast, quay lại).
 */
@AndroidEntryPoint
public class ChangePasswordFragment extends Fragment {

    // Truyền layout vào lớp cha để không cần viết onCreateView.
    public ChangePasswordFragment() {
        super(R.layout.fragment_change_password);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        // Gắn nút "quay lại" của thanh tiêu đề chung.
        PageHeader.setupBack(view);

        // Ô nhập mật khẩu hiện tại.
        EditText etCurrent = view.findViewById(R.id.etCurrentPassword);
        // Ô nhập mật khẩu mới.
        EditText etNew = view.findViewById(R.id.etNewPassword);
        // Ô nhập lại mật khẩu mới.
        EditText etConfirm = view.findViewById(R.id.etConfirmPassword);
        // Nút gửi; sẽ bị khóa trong lúc đang xử lý.
        View btnSubmit = view.findViewById(R.id.btnSubmitChangePassword);

        // ViewModel gắn với Fragment này, tự giữ nguyên khi xoay màn hình.
        ChangePasswordViewModel viewModel = new ViewModelProvider(this).get(ChangePasswordViewModel.class);
        // Quan sát kết quả bằng vòng đời của View (getViewLifecycleOwner) để không rò rỉ khi View bị
        // hủy.
        viewModel.getResult().observe(getViewLifecycleOwner(), event -> {
            // Lấy kết quả đúng một lần; nếu đã xử lý rồi thì null và bỏ qua (tránh hiện lại Toast sau
            // khi xoay màn hình).
            AuthResult result = event == null ? null : event.getContentIfNotHandled();
            if (result == null) return;
            switch (result.status) {
                // Đang xử lý: khóa nút để người dùng không bấm nhiều lần.
                case LOADING:
                    btnSubmit.setEnabled(false);
                    break;
                // Đổi thành công: mở lại nút, báo Toast rồi quay về màn trước (Hồ sơ).
                case SUCCESS:
                    btnSubmit.setEnabled(true);
                    Toast.makeText(requireContext(), result.message, Toast.LENGTH_SHORT).show();
                    Navigation.findNavController(view).popBackStack();
                    break;
                // Có lỗi (sai mật khẩu cũ, xác nhận không khớp...): mở lại nút và hiện câu lỗi để người
                // dùng sửa.
                case ERROR:
                    btnSubmit.setEnabled(true);
                    Toast.makeText(requireContext(), result.message, Toast.LENGTH_SHORT).show();
                    break;
            }
        });

        // Khi bấm nút: lấy chữ trong 3 ô (trim bỏ khoảng trắng thừa) rồi giao hết cho ViewModel kiểm
        // tra và xử lý.
        btnSubmit.setOnClickListener(v -> viewModel.changePassword(
                etCurrent.getText().toString().trim(),
                etNew.getText().toString().trim(),
                etConfirm.getText().toString().trim()));
    }
}
