package com.roamroots.app.account.viewmodel;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.roamroots.app.account.data.SessionManager;
import com.roamroots.app.account.domain.AuthService;
import com.roamroots.app.core.AppExecutors;
import com.roamroots.app.core.Event;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * ViewModel của màn Đổi mật khẩu. Kiểm tra 3 ô nhập ngay trên luồng chính (rỗng, độ dài, khớp xác
 * nhận),
 * sau đó mới gọi AuthService.changePassword ở luồng nền. Kết quả trả về qua
 * LiveData<Event<AuthResult>>.
 */
@HiltViewModel
public class ChangePasswordViewModel extends ViewModel {
    // Nghiệp vụ: so mật khẩu hiện tại bằng BCrypt rồi ghi bản băm mới.
    private final AuthService authService;
    // Để biết đổi mật khẩu cho tài khoản nào (userId đang đăng nhập).
    private final SessionManager session;
    // Luồng nền cho việc băm BCrypt và ghi DB.
    private final AppExecutors executors;
    // Kết quả thao tác gửi cho Fragment; Event đảm bảo chỉ xử lý một lần.
    private final MutableLiveData<Event<AuthResult>> result = new MutableLiveData<>();

    @Inject
    public ChangePasswordViewModel(AuthService authService, SessionManager session, AppExecutors executors) {
        this.authService = authService;
        this.session = session;
        this.executors = executors;
    }

    // Bản chỉ đọc cho Fragment quan sát.
    public LiveData<Event<AuthResult>> getResult() {
        return result;
    }

    /**
     * @param current mật khẩu hiện tại
     * @param newPass mật khẩu mới
     * @param confirm nhập lại mật khẩu mới để chắc không gõ nhầm
     */
    public void changePassword(String current, String newPass, String confirm) {
        // Luật 1: không ô nào được để trống.
        if (current.isEmpty() || newPass.isEmpty() || confirm.isEmpty()) {
            result.setValue(new Event<>(AuthResult.error("Vui lòng nhập đầy đủ thông tin mật khẩu")));
            return;
        }
        // Luật 2: mật khẩu mới phải đủ độ dài tối thiểu (hằng số dùng chung với lúc đăng ký để hai nơi
        // luôn giống nhau).
        if (newPass.length() < AuthService.MIN_PASSWORD_LENGTH) {
            result.setValue(new Event<>(AuthResult.error("Mật khẩu mới phải từ "
                    + AuthService.MIN_PASSWORD_LENGTH + " ký tự trở lên")));
            return;
        }
        // Luật 3: ô xác nhận phải trùng mật khẩu mới.
        if (!newPass.equals(confirm)) {
            result.setValue(new Event<>(AuthResult.error("Mật khẩu xác nhận không trùng khớp")));
            return;
        }
        // Qua hết kiểm tra: báo "đang xử lý" để khóa nút.
        result.setValue(new Event<>(AuthResult.loading()));
        // Chốt mã tài khoản trước khi sang luồng nền.
        final int userId = session.getUserId();
        executors.io().execute(() -> {
            try {
                // Nếu mật khẩu hiện tại sai, AuthService ném IllegalArgumentException("Mật khẩu hiện
                // tại không chính xác!").
                authService.changePassword(userId, current, newPass);
                result.postValue(new Event<>(AuthResult.success("Đổi mật khẩu thành công!")));
            // Lỗi nghiệp vụ: hiện nguyên câu thông báo.
            } catch (IllegalArgumentException e) {
                result.postValue(new Event<>(AuthResult.error(e.getMessage())));
            // Lỗi bất ngờ: báo chung, không để app crash.
            } catch (Exception e) {
                result.postValue(new Event<>(AuthResult.error("Lỗi hệ thống: " + e.getMessage())));
            }
        });
    }
}
