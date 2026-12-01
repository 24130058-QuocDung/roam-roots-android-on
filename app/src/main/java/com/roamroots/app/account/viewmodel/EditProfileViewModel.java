package com.roamroots.app.account.viewmodel;

import android.util.Patterns;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.roamroots.app.account.data.SessionManager;
import com.roamroots.app.account.data.User;
import com.roamroots.app.account.domain.AuthService;
import com.roamroots.app.account.domain.ProfileRepository;
import com.roamroots.app.core.AppExecutors;
import com.roamroots.app.core.Event;

import java.io.InputStream;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * ViewModel của màn Sửa hồ sơ (EditProfileActivity): nạp hồ sơ hiện tại, kiểm tra dữ liệu, lưu hồ sơ và
 * lưu ảnh đại diện.
 * Mọi việc đọc/ghi đều ở luồng nền; kết quả quay về giao diện qua LiveData hoặc callback ở luồng chính.
 */
@HiltViewModel
public class EditProfileViewModel extends ViewModel {
    // Nơi đọc/ghi hồ sơ và chép ảnh đại diện vào bộ nhớ trong của app.
    private final ProfileRepository repository;
    // Cho biết tài khoản đang đăng nhập.
    private final SessionManager session;
    // Luồng nền (io) và hàm đưa kết quả về luồng chính (postToMain).
    private final AppExecutors executors;

    // Kết quả bấm Lưu: đang chạy / thành công / lỗi.
    private final MutableLiveData<Event<AuthResult>> saveResult = new MutableLiveData<>();
    // Đường dẫn tệp ảnh đại diện vừa chép xong, để Activity hiển thị ngay.
    private final MutableLiveData<Event<String>> avatarPath = new MutableLiveData<>();
    // Thông báo lỗi nhẹ (ví dụ không lưu được ảnh) để Activity hiện Toast.
    private final MutableLiveData<Event<String>> message = new MutableLiveData<>();

    @Inject
    public EditProfileViewModel(ProfileRepository repository, SessionManager session, AppExecutors executors) {
        this.repository = repository;
        this.session = session;
        this.executors = executors;
    }

    /** Hồ sơ đang đăng nhập, đọc một lần ở luồng nền rồi trả qua callback ở luồng chính. */
    // Callback đơn giản để trả User về luồng chính sau khi đọc xong ở luồng nền.
    public interface UserCallback {
        void onUser(User user);
    }

    // Đọc hồ sơ đang đăng nhập đúng MỘT lần (không cần LiveData vì màn này chỉ điền form lúc mở).
    public void loadCurrentUser(UserCallback callback) {
        // Chốt mã tài khoản trước khi sang luồng nền.
        final int id = session.getUserId();
        executors.io().execute(() -> {
            // Truy vấn Room ở luồng nền (có thể trả null nếu tài khoản đã mất).
            User u = repository.findUser(id);
            // Đưa kết quả về luồng chính để Activity được phép đụng vào View.
            executors.postToMain(() -> callback.onUser(u));
        });
    }

    public LiveData<Event<AuthResult>> getSaveResult() {
        return saveResult;
    }

    public LiveData<Event<String>> getAvatarPath() {
        return avatarPath;
    }

    public LiveData<Event<String>> getMessage() {
        return message;
    }

    /**
     * Lưu hồ sơ đã chỉnh.
     * @param user đối tượng User đã được Activity điền các trường mới (tên, email, điện thoại, thành
     * phố, danh hiệu...)
     */
    public void saveProfile(User user) {
        // Kiểm tra 1: họ tên không được rỗng.
        if (user.getName() == null || user.getName().trim().isEmpty()) {
            saveResult.setValue(new Event<>(AuthResult.error("Vui lòng nhập họ tên")));
            return;
        }
        // Chuẩn hóa email (bỏ khoảng trắng, chữ thường) trước khi kiểm tra định dạng.
        String email = AuthService.normalizeEmail(user.getEmail());
        // Kiểm tra 2: email phải đúng định dạng.
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            saveResult.setValue(new Event<>(AuthResult.error("Email không đúng định dạng")));
            return;
        }
        // Cắt khoảng trắng thừa ở hai đầu tên rồi mới lưu.
        user.setName(user.getName().trim());
        saveResult.setValue(new Event<>(AuthResult.loading()));
        executors.io().execute(() -> {
            try {
                // Ghi vào Room. Nếu email đã thuộc tài khoản khác sẽ ném IllegalArgumentException.
                repository.updateProfile(user);
                saveResult.postValue(new Event<>(AuthResult.success("Cập nhật hồ sơ thành công!")));
            // Lỗi nghiệp vụ: hiện đúng câu thông báo.
            } catch (IllegalArgumentException e) {
                saveResult.postValue(new Event<>(AuthResult.error(e.getMessage())));
            // Lỗi ghi DB bất ngờ.
            } catch (Exception e) {
                saveResult.postValue(new Event<>(AuthResult.error("Lỗi lưu hồ sơ: " + e.getMessage())));
            }
        });
    }

    /** Chép ảnh từ luồng vào bộ nhớ trong ở luồng nền; luồng được đóng sau khi chép. */
    // @param source luồng đọc ảnh người dùng vừa chọn từ thư viện; repository sẽ đóng luồng này sau khi
    // chép
    public void saveAvatar(InputStream source) {
        // Chốt mã tài khoản (dùng để đặt tên tệp ảnh).
        final int id = session.getUserId();
        executors.io().execute(() -> {
            try {
                // Chép ảnh vào bộ nhớ trong ở luồng nền rồi báo đường dẫn tệp mới cho giao diện.
                avatarPath.postValue(new Event<>(repository.saveAvatar(id, source)));
            } catch (Exception e) {
                // Chép thất bại (hết dung lượng, mất quyền đọc ảnh...): chỉ báo, không crash.
                message.postValue(new Event<>("Không lưu được ảnh đại diện"));
            }
        });
    }
}
