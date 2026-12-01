package com.roamroots.app.account.viewmodel;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.roamroots.app.account.data.SessionManager;
import com.roamroots.app.account.data.User;
import com.roamroots.app.account.domain.AuthService;
import com.roamroots.app.core.AppExecutors;
import com.roamroots.app.core.Event;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * ViewModel của màn Đăng nhập (LoginActivity).
 * Có ba việc: (1) kiểm tra phiên đăng nhập cũ còn dùng được không khi mở app, (2) xử lý đăng nhập bằng
 * email + mật khẩu qua Firebase Authentication, và (3) gửi email đặt lại mật khẩu khi người dùng quên.
 * Giúp Activity không phải tự truy cập cơ sở dữ liệu hay gọi trực tiếp Firebase.
 */
@HiltViewModel
public class LoginViewModel extends ViewModel {
    // Nghiệp vụ tài khoản: xác thực qua Firebase Authentication, đồng bộ hồ sơ Room, gửi email khôi phục.
    private final AuthService authService;
    // Nơi lưu "ai đang đăng nhập" (mã userId, mã hóa bằng EncryptedSharedPreferences).
    private final SessionManager session;
    // Bộ luồng nền dùng chung để chạy việc gọi mạng/truy vấn DB.
    private final AppExecutors executors;
    // Kết quả của lần bấm Đăng nhập (đang chạy / thành công / lỗi). Bọc Event để chỉ xử lý một lần.
    private final MutableLiveData<Event<AuthResult>> loginState = new MutableLiveData<>();
    // Kết quả kiểm tra phiên cũ khi mở app: true = còn hợp lệ (vào thẳng màn chính), false = phải hiện
    // form đăng nhập.
    private final MutableLiveData<Boolean> existingSession = new MutableLiveData<>();
    // Kết quả của thao tác gửi email đặt lại mật khẩu (đang chạy / thành công / lỗi). Bọc Event để
    // chỉ hiện Toast một lần duy nhất.
    private final MutableLiveData<Event<AuthResult>> resetPasswordState = new MutableLiveData<>();

    @Inject
    public LoginViewModel(AuthService authService, SessionManager session, AppExecutors executors) {
        this.authService = authService;
        this.session = session;
        this.executors = executors;
    }

    public LiveData<Event<AuthResult>> getLoginState() {
        return loginState;
    }

    // Bản chỉ đọc cho LoginActivity quan sát.
    public LiveData<Boolean> getExistingSession() {
        return existingSession;
    }

    // Bản chỉ đọc của trạng thái đặt lại mật khẩu cho LoginActivity quan sát.
    public LiveData<Event<AuthResult>> getResetPasswordState() {
        return resetPasswordState;
    }

    /**
     * Kiểm tra phiên đăng nhập đã lưu từ lần trước.
     * Trường hợp đặc biệt: phiên có thể trỏ tới tài khoản không còn trong DB hoặc phiên Firebase trên
     * máy đã hết hạn/bị đăng xuất. Khi đó phải xóa phiên cục bộ và bắt đăng nhập lại, nếu không app
     * sẽ vào màn chính với một tài khoản không hợp lệ.
     */
    public void checkExistingSession() {
        // Chưa từng đăng nhập (hoặc đã đăng xuất): không có gì để kiểm tra, hiện form đăng nhập.
        if (!session.isLoggedIn()) {
            existingSession.setValue(false);
            return;
        }
        // Chốt mã tài khoản trước khi chuyển sang luồng nền (lambda cần biến final).
        final int userId = session.getUserId();
        executors.io().execute(() -> {
            // Truy vấn Room & Firebase (việc chậm nên ở luồng nền): tài khoản còn trong bảng users và
            // FirebaseAuth còn người dùng đăng nhập không?
            boolean exists = authService.userExists(userId);
            if (!exists) {
                // Tài khoản hoặc phiên Firebase đã mất: xóa phiên hỏng để lần sau không lặp lại.
                session.clear();
            }
            // Báo kết quả cho Activity (postValue vì đang ở luồng nền).
            existingSession.postValue(exists);
        });
    }

    /**
     * Được gọi khi bấm nút Đăng nhập.
     * @param email email người dùng nhập
     * @param password mật khẩu gốc (gửi lên Firebase để xác thực, không lưu cục bộ)
     */
    public void submitLogin(String email, String password) {
        // Kiểm tra nhanh ở luồng chính: bỏ trống thì báo lỗi ngay, không tốn công gọi mạng.
        if (email == null || email.trim().isEmpty() || password == null || password.isEmpty()) {
            loginState.setValue(new Event<>(AuthResult.error("Vui lòng nhập email và mật khẩu.")));
            return;
        }
        // Báo "đang đăng nhập" để Activity hiện vòng quay và khóa nút.
        loginState.setValue(new Event<>(AuthResult.loading()));
        executors.io().execute(() -> {
            try {
                // Xác thực qua Firebase Authentication và ánh xạ sang hồ sơ Room. Sai thì ném
                // IllegalArgumentException kèm thông điệp tiếng Việt.
                User user = authService.login(email, password);
                // Đăng nhập đúng: ghi mã tài khoản vào phiên để các màn khác biết ai đang dùng app (đây
                // là bước làm hộ chiếu, lịch trình hiện đúng của người đó).
                session.saveSession(user.getUserId());
                // Báo thành công; LoginActivity sẽ mở MainActivity.
                loginState.postValue(new Event<>(AuthResult.success("Đăng nhập thành công!")));
                // Sai email/mật khẩu hoặc tài khoản bị khóa: hiện đúng câu thông báo (cố ý dùng chung một
                // câu để không lộ email nào đã đăng ký).
            } catch (IllegalArgumentException e) {
                loginState.postValue(new Event<>(AuthResult.error(e.getMessage())));
                // Lỗi hệ thống bất ngờ: báo kèm nội dung lỗi thay vì crash.
            } catch (Exception e) {
                loginState.postValue(new Event<>(AuthResult.error("Lỗi hệ thống: " + e.getMessage())));
            }
        });
    }

    /**
     * Được gọi khi người dùng nhập email vào hộp thoại "Quên mật khẩu?" và bấm Gửi.
     * Gửi yêu cầu tới Firebase Authentication trên luồng nền để gửi liên kết đặt lại mật khẩu vào
     * hộp thư của người dùng.
     *
     * @param email địa chỉ email cần khôi phục mật khẩu
     */
    public void sendPasswordReset(String email) {
        // Kiểm tra nhanh ở luồng chính: nếu người dùng để trống ô email thì báo lỗi ngay.
        if (email == null || email.trim().isEmpty()) {
            resetPasswordState.setValue(new Event<>(AuthResult.error("Vui lòng nhập email để đặt lại mật khẩu.")));
            return;
        }
        // Báo trạng thái đang xử lý để Activity hiện vòng quay chờ.
        resetPasswordState.setValue(new Event<>(AuthResult.loading()));
        executors.io().execute(() -> {
            try {
                // Gọi Firebase gửi email chứa đường dẫn đặt lại mật khẩu (chạy đồng bộ trên luồng nền).
                authService.sendPasswordResetEmail(email);
                // Thành công: dùng postValue vì đang ở luồng nền.
                resetPasswordState.postValue(new Event<>(
                        AuthResult.success("Đã gửi liên kết đặt lại mật khẩu tới email của bạn!")));
                // Lỗi nghiệp vụ (email sai định dạng, mất mạng, thao tác quá nhiều lần...): hiện câu lỗi tương ứng.
            } catch (IllegalArgumentException e) {
                resetPasswordState.postValue(new Event<>(AuthResult.error(e.getMessage())));
                // Lỗi hệ thống bất ngờ: báo kèm nội dung lỗi thay vì crash app.
            } catch (Exception e) {
                resetPasswordState.postValue(new Event<>(AuthResult.error("Lỗi hệ thống: " + e.getMessage())));
            }
        });
    }
}