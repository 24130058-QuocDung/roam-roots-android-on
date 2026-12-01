package com.roamroots.app.account.domain;

import android.content.Context;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;

import com.roamroots.app.account.data.SessionManager;
import com.roamroots.app.account.data.User;
import com.roamroots.app.account.data.UserDao;
import com.roamroots.app.db.AppDatabase;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

import javax.inject.Inject;
import javax.inject.Singleton;

import dagger.hilt.android.qualifiers.ApplicationContext;

/** Hồ sơ cá nhân (chức năng 7): đọc, sửa hồ sơ, lưu ảnh đại diện và thống kê từ hộ chiếu/lịch trình. */
@Singleton
public class ProfileRepository {
    // Application Context để truy cập thư mục lưu ảnh.
    private final Context context;
    // Cơ sở dữ liệu, dùng để lấy DAO các bảng thống kê.
    private final AppDatabase db;
    // DAO bảng users.
    private final UserDao userDao;
    // Cho biết tài khoản đang đăng nhập (để thống kê đúng người).
    private final SessionManager session;

    // Hilt truyền phụ thuộc.
    @Inject
    public ProfileRepository(@ApplicationContext Context context, AppDatabase db, SessionManager session) {
        this.context = context;
        this.db = db;
        this.userDao = db.userDao();
        this.session = session;
    }

    /** Đọc một lần. GỌI Ở LUỒNG NỀN. */
    // Đọc đồng bộ một lần.
    public User findUser(int userId) {
        return userDao.findById(userId);
    }

    /**
     * Quan sát hồ sơ; Room phát lại mỗi khi hàng users đổi. @param userId mã tài khoản
     */
    public LiveData<User> observeUser(int userId) {
        return userDao.observeById(userId);
    }

    /** Thống kê của tài khoản đang đăng nhập, tự cập nhật khi con dấu, huy hiệu hay lịch trình thay đổi. */
    public LiveData<UserStatistics> observeStatistics() {
        // Mã tài khoản hiện tại, chốt một lần cho cả ba truy vấn thống kê.
        final int userId = session.getUserId();
        // Nguồn 1: số con dấu.
        final LiveData<Integer> stamps = db.stampDao().observeStampCount(userId);
        // Nguồn 2: số huy hiệu.
        final LiveData<Integer> badges = db.badgeDao().observeBadgeCount(userId);
        // Nguồn 3: số lịch trình.
        final LiveData<Integer> itineraries = db.itineraryDao().observeItineraryCount(userId);
        // Kết quả gộp ba nguồn.
        final MediatorLiveData<UserStatistics> result = new MediatorLiveData<>();
        // Gộp ba số thành một đối tượng; nguồn chưa tải (null) coi là 0.
        Runnable merge = () -> result.setValue(new UserStatistics(
                orZero(stamps.getValue()), orZero(badges.getValue()), orZero(itineraries.getValue())));
        // Mỗi khi một trong ba nguồn đổi thì gộp lại.
        result.addSource(stamps, v -> merge.run());
        result.addSource(badges, v -> merge.run());
        result.addSource(itineraries, v -> merge.run());
        return result;
    }

    /** null thành 0 để không lỗi khi dữ liệu chưa tải. */
    private static int orZero(Integer v) {
        return v == null ? 0 : v;
    }

    /** Lưu hồ sơ. GỌI Ở LUỒNG NỀN. Ném IllegalArgumentException nếu dữ liệu không hợp lệ. */
    // Chuẩn hóa email rồi kiểm tra có tài khoản KHÁC đang dùng email này không (cùng mã thì là chính
    // mình, cho phép giữ nguyên); hợp lệ thì ghi.
    public void updateProfile(User updated) {
        // Email chuẩn hóa (chữ thường, bỏ khoảng trắng).
        String email = AuthService.normalizeEmail(updated.getEmail());
        // Tài khoản đang giữ email này (nếu có).
        User sameEmail = userDao.findByEmail(email);
        // Thuộc về người khác: từ chối.
        if (sameEmail != null && sameEmail.getUserId() != updated.getUserId()) {
            throw new IllegalArgumentException("Email này đã được tài khoản khác sử dụng.");
        }
        // Ghi email đã chuẩn hóa vào đối tượng.
        updated.setEmail(email);
        // Cập nhật hàng users.
        userDao.update(updated);
    }

    /**
     * Chép ảnh vào bộ nhớ trong của app (ảnh trong cache có thể bị hệ thống xóa) và đóng luồng đọc.
     * GỌI Ở LUỒNG NỀN.
     *
     * @return đường dẫn tệp ảnh đã lưu
     */
    // Các bước: tạo thư mục avatars trong bộ nhớ trong -> đặt tên tệp -> chép từng khúc 8 KB từ luồng
    // nguồn sang tệp (try-with-resources tự đóng cả hai luồng) -> trả đường dẫn tuyệt đối.
    public String saveAvatar(int userId, InputStream source) throws IOException {
        // Thư mục riêng của app, hệ thống không tự xóa (khác với cache).
        File dir = new File(context.getFilesDir(), "avatars");
        // Chưa có và không tạo được: đóng luồng nguồn rồi báo lỗi.
        if (!dir.exists() && !dir.mkdirs()) {
            source.close();
            throw new IOException("Không tạo được thư mục ảnh đại diện");
        }
        // Tên có mốc thời gian để Glide không dùng nhầm ảnh cũ trong bộ nhớ đệm.
        // Tên gồm mã người dùng và thời điểm hiện tại, nên mỗi lần đổi ảnh là một tệp mới (Glide không
        // dùng nhầm ảnh cũ trong bộ đệm).
        File target = new File(dir, "avatar_" + userId + "_" + System.currentTimeMillis() + ".jpg");
        try (InputStream in = source; OutputStream out = new FileOutputStream(target)) {
            // Bộ đệm 8 KB.
            byte[] buffer = new byte[8192];
            // Số byte đọc được ở mỗi lượt.
            int len;
            // Đọc từng khúc cho tới khi hết dữ liệu rồi ghi ra tệp.
            while ((len = in.read(buffer)) > 0) {
                out.write(buffer, 0, len);
            }
        }
        // Đường dẫn để lưu vào cột avatarUrl của User.
        return target.getAbsolutePath();
    }
}
