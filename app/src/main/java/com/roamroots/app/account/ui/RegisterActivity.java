package com.roamroots.app.account.ui;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.roamroots.app.R;
import com.roamroots.app.account.viewmodel.AuthResult;
import com.roamroots.app.account.viewmodel.RegisterViewModel;
import com.roamroots.app.mascot.presentation.MascotOverlay;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Màn Đăng ký tài khoản mới. Có 3 ô (họ tên, email, mật khẩu) và nút Đăng ký.
 * Thành công thì chuyển về màn Đăng nhập để người dùng đăng nhập bằng tài khoản vừa tạo.
 */
@AndroidEntryPoint
public class RegisterActivity extends AppCompatActivity {
    // Nút Đăng ký, giữ làm field để lambda quan sát kết quả bật/tắt được.
    private Button btnRegister;
    // Vòng quay hiện trong lúc đang xử lý.
    private ProgressBar progressBar;
    // Bé Méo: bong bóng thoại + phản ứng theo từng bước đăng ký.
    private MascotOverlay meo;
    private String submittedName = "";
    private final Handler uiHandler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Nạp giao diện từ activity_register.xml.
        setContentView(R.layout.activity_register);

        // Ô họ tên.
        EditText edtName = findViewById(R.id.edtName);
        // Ô email.
        EditText edtEmail = findViewById(R.id.edtEmail);
        // Ô mật khẩu.
        EditText edtPassword = findViewById(R.id.edtPassword);
        btnRegister = findViewById(R.id.btnRegister);
        progressBar = findViewById(R.id.progressBar);
        // Dòng chữ "Đã có tài khoản? Đăng nhập".
        TextView tvGoToLogin = findViewById(R.id.tvGoToLogin);

        meo = MascotOverlay.attach(this, 12, (TextView) findViewById(R.id.tvMeoBubble));
        meo.show("register");

        // ViewModel xử lý nghiệp vụ đăng ký, sống qua việc xoay màn hình.
        RegisterViewModel viewModel = new ViewModelProvider(this).get(RegisterViewModel.class);
        // Quan sát kết quả đăng ký và cập nhật giao diện tương ứng.
        viewModel.getRegisterState().observe(this, event -> {
            // Chỉ xử lý mỗi kết quả một lần (Event).
            AuthResult result = event == null ? null : event.getContentIfNotHandled();
            if (result == null) return;
            switch (result.status) {
                // Đang xử lý: hiện vòng quay, khóa nút.
                case LOADING:
                    progressBar.setVisibility(View.VISIBLE);
                    btnRegister.setEnabled(false);
                    meo.show("login_loading", "Đợi Méo làm ngụm trà sữa rồi tạo tài khoản cho bạn nha…", 2600L);
                    break;
                // Đăng ký xong: ẩn vòng quay, báo Toast rồi mở màn Đăng nhập.
                case SUCCESS:
                    progressBar.setVisibility(View.GONE);
                    btnRegister.setEnabled(true);
                    Toast.makeText(this, result.message, Toast.LENGTH_SHORT).show();
                    String who = submittedName.isEmpty() ? "bạn" : submittedName;
                    meo.show("register_success", "Xong rồi! Chào " + who + ", mình đi chơi thôi!", 2000L);
                    uiHandler.postDelayed(() -> {
                        if (isFinishing() || isDestroyed()) return;
                        openLogin();
                    }, 2600L);
                    break;
                // Lỗi (email trùng, mật khẩu ngắn, thiếu thông tin): ẩn vòng quay, mở lại nút, hiện
                // Toast dài để kịp đọc.
                case ERROR:
                    progressBar.setVisibility(View.GONE);
                    btnRegister.setEnabled(true);
                    Toast.makeText(this, result.message, Toast.LENGTH_LONG).show();
                    meo.show("error", result.message == null || result.message.isEmpty()
                            ? "Có chút trục trặc, bạn thử lại nhé." : result.message);
                    break;
            }
        });

        // Bấm Đăng ký: đưa nguyên chữ trong 3 ô cho ViewModel; việc kiểm tra nằm ở
        // ViewModel/AuthService.
        btnRegister.setOnClickListener(v -> {
            String name = edtName.getText().toString().trim();
            if (name.isEmpty()) {
                meo.show("register_error");
                return;
            }
            submittedName = name;
            viewModel.submitRegistration(
                    edtName.getText().toString(),
                    edtEmail.getText().toString(),
                    edtPassword.getText().toString());
        });

        // Người dùng đã có tài khoản: sang thẳng màn Đăng nhập.
        tvGoToLogin.setOnClickListener(v -> openLogin());
    }

    // Mở màn Đăng nhập rồi đóng màn này để nút Back không quay lại form đăng ký.
    @Override
    protected void onDestroy() {
        uiHandler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private void openLogin() {
        startActivity(new Intent(this, LoginActivity.class));
        finish();
    }
}
