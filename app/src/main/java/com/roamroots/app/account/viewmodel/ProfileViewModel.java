package com.roamroots.app.account.viewmodel;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.ViewModel;

import com.roamroots.app.account.data.SessionManager;
import com.roamroots.app.account.data.User;
import com.roamroots.app.account.domain.ProfileRepository;
import com.roamroots.app.account.domain.UserStatistics;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * ViewModel của tab "Hồ sơ" (ProfileFragment).
 * Nhiệm vụ: lấy thông tin tài khoản đang đăng nhập và các số thống kê (số con dấu, huy hiệu, lịch
 * trình) từ ProfileRepository,
 * rồi đưa cho giao diện dưới dạng LiveData. Giao diện chỉ việc quan sát, không tự truy vấn dữ liệu.
 * Kết quả: khi dữ liệu trong Room đổi (đóng dấu mới, tạo lịch trình mới, sửa hồ sơ) thì màn hình tự cập
 * nhật.
 */
@HiltViewModel
public class ProfileViewModel extends ViewModel {
    // Dòng dữ liệu "thông tin người dùng đang đăng nhập" (tên, ảnh, danh hiệu). Room phát lại mỗi khi
    // hàng users đó thay đổi.
    private final LiveData<User> user;
    // Dòng dữ liệu thống kê gồm 3 số: con dấu, huy hiệu, lịch trình của tài khoản hiện tại.
    private final LiveData<UserStatistics> statistics;

    // Hilt tự truyền repository (nơi đọc dữ liệu) và session (nơi biết ai đang đăng nhập) vào đây.
    @Inject
    public ProfileViewModel(ProfileRepository repository, SessionManager session) {
        // Lấy mã tài khoản từ phiên đăng nhập rồi quan sát đúng hàng users của người đó.
        this.user = repository.observeUser(session.getUserId());
        // Thống kê cũng tính riêng theo tài khoản hiện tại (xem ProfileRepository.observeStatistics).
        this.statistics = repository.observeStatistics();
    }

    // Chỉ trả LiveData (chỉ đọc) để Fragment không thể tự ý ghi đè dữ liệu.
    public LiveData<User> getUser() {
        return user;
    }

    public LiveData<UserStatistics> getStatistics() {
        return statistics;
    }
}
