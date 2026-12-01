package com.roamroots.app.account.ui;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Patterns;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;


import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.roamroots.app.MainActivity;
import com.roamroots.app.R;
import com.roamroots.app.account.data.User;
import com.roamroots.app.account.viewmodel.AuthResult;
import com.roamroots.app.account.viewmodel.LoginViewModel;
import com.roamroots.app.mascot.presentation.MascotOverlay;
import android.os.SystemClock;
import com.roamroots.app.account.data.SessionManager;
import com.roamroots.app.core.AppExecutors;
import com.roamroots.app.db.AppDatabase;

import javax.inject.Inject;

import dagger.hilt.android.AndroidEntryPoint;

/** Màn mở app: nếu đã đăng nhập thì vào thẳng MainActivity, chưa thì hiện form đăng nhập. */
// Luồng chạy: onCreate nhờ ViewModel kiểm tra phiên cũ -> còn hợp lệ thì mở MainActivity, không thì
// hiện form.
// Activity này KHÔNG truy cập DB trực tiếp, mọi việc đi qua LoginViewModel.
@AndroidEntryPoint
public class LoginActivity extends AppCompatActivity {
    // ViewModel giữ trạng thái đăng nhập, sống sót khi xoay màn hình.
    private LoginViewModel viewModel;

    // Ô nhập email.
    private EditText edtEmail;
    // Ô nhập mật khẩu.
    private EditText edtPassword;
    // Nút Đăng nhập (bị khóa khi đang xử lý).
    private Button btnLogin;
    // Vòng quay hiện khi đang đăng nhập.
    private ProgressBar progressBar;
    // Bé Méo: bong bóng thoại + phản ứng theo từng bước đăng nhập.
    private MascotOverlay meo;
    private final Handler uiHandler = new Handler(Looper.getMainLooper());

    // Thời gian tối thiểu hiển thị trạng thái đăng nhập đang xử lý.
    private static final long MIN_DRINK_TEA_MS = 3400L;

    // Ghi nhận thời điểm bắt đầu đăng nhập.
    private long loadingShownAtMs = 0L;
    @Inject
    SessionManager session;

    @Inject
    AppDatabase database;

    @Inject
    AppExecutors executors;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Lấy ViewModel; Hilt tự tiêm các phụ thuộc của nó.
        viewModel = new ViewModelProvider(this).get(LoginViewModel.class);
        // Chờ kết quả kiểm tra phiên: true = vào thẳng app, false/null = hiện form đăng nhập.
        viewModel.getExistingSession().observe(this, hasValidSession -> {
            if (Boolean.TRUE.equals(hasValidSession)) {
                openMain();
            } else {
                showLoginForm();
            }
        });
        // Bắt đầu kiểm tra (chạy nền). Trong lúc chờ, màn hình còn trống nên người dùng không thấy form
        // nháy lên rồi biến mất.
        viewModel.checkExistingSession();
    }

    /** Dựng form đăng nhập và nối các sự kiện. Chỉ gọi khi chưa có phiên hợp lệ. */
    private void showLoginForm() {
        // Nạp layout form đăng nhập.
        setContentView(R.layout.activity_login);

        // Tìm các View một lần rồi giữ vào field.
        edtEmail = findViewById(R.id.edtEmail);
        edtPassword = findViewById(R.id.edtPassword);
        btnLogin = findViewById(R.id.btnLogin);
        progressBar = findViewById(R.id.progressBar);
        // Dòng "Quên mật khẩu?" ngay dưới ô nhập mật khẩu.
        TextView tvForgotPassword = findViewById(R.id.tvForgotPassword);
        // Dòng "Chưa có tài khoản? Đăng ký".
        TextView tvGoToRegister = findViewById(R.id.tvGoToRegister);

        // Bé Méo nói chuyện qua bong bóng tvMeoBubble ở đầu form.
        meo = MascotOverlay.attach(this, 12, (TextView) findViewById(R.id.tvMeoBubble));
        meo.show("login");

        LoginViewModel viewModel = new ViewModelProvider(this).get(LoginViewModel.class);
        viewModel.getLoginState().observe(this, event -> {
            AuthResult result = event == null ? null : event.getContentIfNotHandled();
            if (result == null) return;
            switch (result.status) {
                case LOADING:
                    loadingShownAtMs = SystemClock.elapsedRealtime();
                    progressBar.setVisibility(View.VISIBLE);
                    btnLogin.setEnabled(false);
                    meo.show("login_loading", "Đợi Méo uống ngụm trà sữa rồi kiểm tra cho bạn nha…", 2600L);
                    break;
                case SUCCESS: {
                    long remain = Math.max(0L, MIN_DRINK_TEA_MS - (SystemClock.elapsedRealtime() - loadingShownAtMs));
                    uiHandler.postDelayed(() -> {
                        if (isFinishing() || isDestroyed()) return;
                        progressBar.setVisibility(View.GONE);
                        btnLogin.setEnabled(true);
                        greetThenOpenMain();
                    }, remain);
                    break;
                }
                case ERROR: {
                    long remain = Math.max(0L, MIN_DRINK_TEA_MS - (SystemClock.elapsedRealtime() - loadingShownAtMs));
                    uiHandler.postDelayed(() -> {
                        if (isFinishing() || isDestroyed()) return;
                        progressBar.setVisibility(View.GONE);
                        btnLogin.setEnabled(true);
                        if (result.message != null && result.message.startsWith("Lỗi hệ thống")) {
                            meo.show("error", result.message);
                        } else {
                            meo.show("login_error");
                        }
                    }, remain);
                    break;
                }
            }
        });

        // Bấm Đăng nhập: chuyển chữ trong hai ô cho ViewModel (kiểm tra rỗng và xác thực nằm ở
        // ViewModel).
        // Kiểm tra nhanh ở màn hình để Bé Méo nhắc đúng lỗi; hợp lệ thì giao cho ViewModel như cũ.
        btnLogin.setOnClickListener(v -> {
            String email = edtEmail.getText().toString().trim();
            String password = edtPassword.getText().toString();
            if (email.isEmpty()) {
                meo.show("login_empty_email");
            } else if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                meo.show("login_invalid_email");
            } else if (password.length() < 6) {
                meo.show("login_short_password");
            } else {
                viewModel.submitLogin(edtEmail.getText().toString(), edtPassword.getText().toString());
            }
        });

        // Bấm "Quên mật khẩu?": mở màn hình ForgotPasswordActivity và truyền kèm email đang nhập (nếu có).
        tvForgotPassword.setOnClickListener(v -> {
            Intent intent = new Intent(LoginActivity.this, ForgotPasswordActivity.class);
            intent.putExtra(ForgotPasswordActivity.EXTRA_EMAIL, edtEmail.getText().toString().trim());
            startActivity(intent);
        });

        // Chuyển sang màn Đăng ký và đóng màn này (Back không quay lại form cũ).
        tvGoToRegister.setOnClickListener(v -> {
            startActivity(new Intent(LoginActivity.this, RegisterActivity.class));
            finish();
        });
    }
    private void greetThenOpenMain() {
        final int userId = session.getUserId();
        executors.io().execute(() -> {
            User user = database.userDao().findById(userId);
            String name = user == null ? null : user.getName();
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                String who = (name == null || name.trim().isEmpty()) ? "bạn" : name.trim();
                MascotOverlay.justAuthenticated = true;
                meo.show("login_success", "Đăng nhập được rồi, chào " + who + "!", 2000L);
                uiHandler.postDelayed(this::openMain, 3200L);
            });
        });
    }


    @Override
    protected void onDestroy() {
        uiHandler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    // Mở màn chính rồi đóng LoginActivity để nút Back không quay về form đăng nhập.
    private void openMain() {
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }
}