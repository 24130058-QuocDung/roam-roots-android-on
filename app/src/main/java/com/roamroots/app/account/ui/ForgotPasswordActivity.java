package com.roamroots.app.account.ui;

import android.os.Bundle;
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
import com.roamroots.app.account.viewmodel.LoginViewModel;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Màn hình Quên mật khẩu: nhận email đã đăng ký, gọi Firebase Authentication gửi liên kết
 * đặt lại mật khẩu và tự quay về màn Đăng nhập sau khi gửi thành công.
 */
@AndroidEntryPoint
public class ForgotPasswordActivity extends AppCompatActivity {
    // Khóa Intent nhận sẵn email nếu người dùng đã gõ ở màn Đăng nhập trước đó.
    public static final String EXTRA_EMAIL = "extra_email";

    private Button btnSendReset;
    private ProgressBar progressBar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_forgot_password);

        EditText edtResetEmail = findViewById(R.id.edtResetEmail);
        btnSendReset = findViewById(R.id.btnSendReset);
        progressBar = findViewById(R.id.progressBar);
        TextView tvBackToLogin = findViewById(R.id.tvBackToLogin);

        // Nếu màn Login truyền sẵn email sang thì điền tự động để người dùng không phải gõ lại.
        if (savedInstanceState == null) {
            String prefillEmail = getIntent().getStringExtra(EXTRA_EMAIL);
            if (prefillEmail != null && !prefillEmail.trim().isEmpty()) {
                edtResetEmail.setText(prefillEmail.trim());
            }
        }

        LoginViewModel viewModel = new ViewModelProvider(this).get(LoginViewModel.class);

        // Quan sát kết quả gửi email khôi phục mật khẩu từ ViewModel.
        viewModel.getResetPasswordState().observe(this, event -> {
            AuthResult result = event == null ? null : event.getContentIfNotHandled();
            if (result == null) return;
            switch (result.status) {
                case LOADING:
                    progressBar.setVisibility(View.VISIBLE);
                    btnSendReset.setEnabled(false);
                    break;
                case SUCCESS:
                    progressBar.setVisibility(View.GONE);
                    btnSendReset.setEnabled(true);
                    Toast.makeText(this, result.message, Toast.LENGTH_LONG).show();
                    // Gửi thành công thì đóng màn này để quay lại màn Đăng nhập phía dưới.
                    finish();
                    break;
                case ERROR:
                    progressBar.setVisibility(View.GONE);
                    btnSendReset.setEnabled(true);
                    Toast.makeText(this, result.message, Toast.LENGTH_LONG).show();
                    break;
            }
        });

        btnSendReset.setOnClickListener(v ->
                viewModel.sendPasswordReset(edtResetEmail.getText().toString()));

        tvBackToLogin.setOnClickListener(v -> finish());
    }
}