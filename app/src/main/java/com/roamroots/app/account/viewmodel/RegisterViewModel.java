package com.roamroots.app.account.viewmodel;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.roamroots.app.account.domain.AuthService;
import com.roamroots.app.core.AppExecutors;
import com.roamroots.app.core.Event;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * ViewModel của màn Đăng ký. Kiểm tra nhanh dữ liệu nhập, gọi AuthService.register ở luồng nền,
 * rồi báo kết quả (đang chạy / thành công / lỗi kèm câu thông báo tiếng Việt) cho RegisterActivity qua
 * LiveData.
 */
@HiltViewModel
public class RegisterViewModel extends ViewModel {
    // Nơi chứa nghiệp vụ đăng ký (kiểm tra email, băm mật khẩu BCrypt, ghi vào Room).
    private final AuthService authService;
    // Bộ luồng dùng chung: io() chạy việc nặng (Room/BCrypt) ngoài luồng giao diện để không làm đơ màn
    // hình.
    private final AppExecutors executors;
    // Trạng thái đăng ký gửi ra giao diện. Bọc trong Event để mỗi kết quả chỉ được xử lý MỘT lần
    // (tránh hiện lại Toast hoặc chuyển màn khi xoay màn hình).
    private final MutableLiveData<Event<AuthResult>> registerState = new MutableLiveData<>();

    @Inject
    public RegisterViewModel(AuthService authService, AppExecutors executors) {
        this.authService = authService;
        this.executors = executors;
    }

    // Bản chỉ đọc của registerState để Activity quan sát.
    public LiveData<Event<AuthResult>> getRegisterState() {
        return registerState;
    }

    /**
     * Được gọi khi người dùng bấm nút Đăng ký.
     * @param name họ tên nhập vào
     * @param email email nhập vào (AuthService sẽ chuẩn hóa chữ thường)
     * @param password mật khẩu gốc, chỉ dùng để băm, không bao giờ được lưu hoặc ghi log
     */
    public void submitRegistration(String name, String email, String password) {
        // Bước 1 (chạy ở luồng chính, rất nhanh): có ô nào bỏ trống không? Nếu có thì báo lỗi ngay và
        // dừng, không cần đụng tới DB.
        if (name == null || name.trim().isEmpty() || email == null || email.trim().isEmpty()
                || password == null || password.isEmpty()) {
            registerState.setValue(new Event<>(AuthResult.error("Vui lòng điền đầy đủ thông tin.")));
            return;
        }
        // Bước 2: báo "đang xử lý" để giao diện hiện vòng quay và khóa nút (tránh bấm đúp). setValue vì
        // đang ở luồng chính.
        registerState.setValue(new Event<>(AuthResult.loading()));
        // Bước 3: chuyển việc sang luồng nền, vì truy cập Room và băm BCrypt là việc chậm.
        executors.io().execute(() -> {
            try {
                // Gọi nghiệp vụ. Nếu dữ liệu sai (email trùng, mật khẩu ngắn...) nó ném
                // IllegalArgumentException kèm câu tiếng Việt.
                authService.register(name, email, password);
                // Thành công: dùng postValue vì đang ở luồng nền (setValue chỉ được gọi ở luồng chính).
                registerState.postValue(new Event<>(AuthResult.success("Đăng ký tài khoản thành công!")));
            // Lỗi nghiệp vụ đoán trước được: hiển thị đúng câu thông báo của AuthService cho người
            // dùng.
            } catch (IllegalArgumentException e) {
                registerState.postValue(new Event<>(AuthResult.error(e.getMessage())));
            // Lỗi bất ngờ (ví dụ lỗi ghi DB): báo chung chung kèm nội dung lỗi, tránh để app bị crash.
            } catch (Exception e) {
                registerState.postValue(new Event<>(AuthResult.error("Lỗi hệ thống: " + e.getMessage())));
            }
        });
    }
}
