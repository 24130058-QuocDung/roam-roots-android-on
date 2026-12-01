package com.roamroots.app.account.viewmodel;

import android.content.Context;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.roamroots.app.account.data.SessionManager;
import com.roamroots.app.account.domain.AuthService;
import com.roamroots.app.core.AppExecutors;
import com.roamroots.app.core.settings.AppSettings;
import com.roamroots.app.feature.passport.domain.CheckArrivalUseCase;
import com.roamroots.app.feature.passport.service.TrackingController;

import java.io.File;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;
import dagger.hilt.android.qualifiers.ApplicationContext;

/**
 * ViewModel của màn Cài đặt: công tắc thông báo đóng dấu, dọn bộ nhớ tạm và đăng xuất.
 */
@HiltViewModel
public class SettingsViewModel extends ViewModel {
    // Application Context (không giữ Activity nên không rò rỉ).
    private final Context context;
    // Nơi xóa phiên cục bộ khi đăng xuất.
    private final SessionManager session;
    // Nghiệp vụ xác thực để đăng xuất khỏi phiên Firebase Authentication.
    private final AuthService authService;
    // Để dừng theo dõi vị trí khi đăng xuất.
    private final TrackingController trackingController;
    // Luồng nền để xóa tệp.
    private final AppExecutors executors;
    // Giữ bộ đếm xác nhận check-in; phải xóa khi đăng xuất.
    private final CheckArrivalUseCase checkArrivalUseCase;
    // Trạng thái công tắc thông báo đóng dấu.
    private final MutableLiveData<Boolean> stampAlerts = new MutableLiveData<>();

    // Hilt truyền các phụ thuộc; giá trị công tắc đọc từ cài đặt đã lưu.
    @Inject
    public SettingsViewModel(@ApplicationContext Context context, SessionManager session,
                             AuthService authService, TrackingController trackingController,
                             AppExecutors executors, CheckArrivalUseCase checkArrivalUseCase) {
        this.context = context;
        this.session = session;
        this.authService = authService;
        this.trackingController = trackingController;
        this.executors = executors;
        this.checkArrivalUseCase = checkArrivalUseCase;
        stampAlerts.setValue(AppSettings.isStampAlertsEnabled(context));
    }

    // Bản chỉ đọc.
    public LiveData<Boolean> getStampAlerts() {
        return stampAlerts;
    }

    /**
     * Lưu lựa chọn vào cài đặt và cập nhật giao diện. @param enabled true = bật thông báo
     */
    public void setStampAlerts(boolean enabled) {
        AppSettings.setStampAlertsEnabled(context, enabled);
        stampAlerts.setValue(enabled);
    }

    /** Xóa tệp tạm trong cache (ảnh chụp dở...). Không đụng tới dữ liệu hộ chiếu, lịch trình, ảnh đại diện. */
    // Chạy ở luồng nền: xóa mọi thứ trong thư mục cache, xong thì báo về luồng chính.
    public void clearCache(Runnable onDone) {
        executors.io().execute(() -> {
            // Liệt kê tệp trong cache (null nếu thư mục không đọc được).
            File[] files = context.getCacheDir().listFiles();
            if (files != null) {
                for (File f : files) {
                    // Xóa từng mục (tệp hoặc cả thư mục con).
                    deleteRecursively(f);
                }
            }
            // Báo giao diện đã xong.
            executors.postToMain(onDone);
        });
    }

    /**
     * Xóa đệ quy: xóa hết nội dung bên trong trước rồi mới xóa chính nó (không thể xóa thư mục còn
     * tệp).
     */
    private static void deleteRecursively(File f) {
        File[] children = f.listFiles();
        if (children != null) {
            for (File c : children) {
                deleteRecursively(c);
            }
        }
        // Không cần kết quả của delete(): tệp không xóa được cũng không sao vì chỉ là cache.
        //noinspection ResultOfMethodCallIgnored
        f.delete();
    }

    /**
     * Đăng xuất: dừng theo dõi vị trí, xóa bộ đếm xác nhận check-in (singleton, không được để sang tài khoản kế tiếp),
     * đăng xuất khỏi Firebase Authentication rồi xóa phiên đăng nhập cục bộ.
     */
    public void logout() {
        trackingController.stop(context);
        checkArrivalUseCase.reset();
        authService.signOut();
        session.clear();
    }
}