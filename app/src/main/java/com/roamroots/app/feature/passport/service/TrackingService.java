package com.roamroots.app.feature.passport.service;

import android.Manifest;
import android.app.Notification;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.core.content.ContextCompat;
import androidx.lifecycle.LifecycleService;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;

import com.roamroots.app.account.data.SessionManager;
import com.roamroots.app.core.location.LocationRepository;
import com.roamroots.app.core.model.LocationSample;
import com.roamroots.app.core.model.PassportPlace;
import com.roamroots.app.feature.passport.domain.CheckArrivalUseCase;
import com.roamroots.app.feature.passport.domain.PassportRepository;
import com.roamroots.app.feature.passport.domain.model.CheckArrivalResult;
import com.roamroots.app.feature.passport.domain.model.ResultType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

import javax.inject.Inject;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Foreground service theo dõi vị trí để tự đóng dấu. Là điểm vào của hệ điều hành giống Fragment:
 * chỉ làm việc của hệ điều hành (vòng đời, thông báo) và chuyển mẫu vị trí cho CheckArrivalUseCase.
 *
 * Luồng: quan sát điểm chờ (Room) -> khi còn điểm thì quan sát vị trí -> mỗi mẫu xử lý trên executor đơn luồng
 * -> kết quả STAMPED thì gửi thông báo -> Room phát lại danh sách ngắn hơn -> hết điểm thì tự dừng.
 */
// Vì sao phải là foreground service: Android chỉ cho theo dõi vị trí liên tục khi app hiện một thông
// báo thường trực. Service sống độc lập với màn hình nên người dùng có thể tắt màn hình mà vẫn được
// đóng dấu.
// Kế thừa LifecycleService để dùng LiveData (observe(this, ...)) ngay trong Service.
@AndroidEntryPoint
public class TrackingService extends LifecycleService {
    // Nhãn cho nhật ký lỗi (Logcat).
    private static final String TAG = "TrackingService";
    // Mã hành động của nút "Dừng theo dõi" trong thông báo; Service nhận lại qua Intent.
    public static final String ACTION_STOP = "com.roamroots.app.action.STOP_TRACKING";

    // true khi Service đang sống, để giao diện hiển thị trạng thái. volatile vì đọc từ luồng khác.
    private static volatile boolean running;

    // Biết có ai đang đăng nhập không.
    // Cờ bật/tắt theo dõi do người dùng chọn.
    // Dựng thông báo.
    // Logic quyết định một mẫu vị trí có đủ điều kiện đóng dấu không.
    // Nguồn mẫu vị trí.
    // Nguồn danh sách điểm chờ và nơi ghi con dấu.
    @Inject PassportRepository passportRepository;
    @Inject LocationRepository locationRepository;
    @Inject CheckArrivalUseCase checkArrivalUseCase;
    @Inject NotificationHelper notificationHelper;
    @Inject TrackingController trackingController;
    @Inject SessionManager session;

    // Handler luồng chính để hẹn giờ và đưa kết quả từ luồng nền về.
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    // Luồng nền ĐƠN: các mẫu vị trí được xử lý lần lượt, nên bộ đếm xác nhận trong CheckArrivalUseCase
    // không bị chạy chồng chéo.
    private ExecutorService executor;

    /** Bản sao danh sách điểm chờ, chỉ ghi ở luồng chính; mỗi mẫu gửi đi một bản chụp. */
    // Danh sách điểm chờ mới nhất. Chỉ ghi ở luồng chính, đọc từ nhiều luồng nên volatile.
    private volatile List<PassportPlace> pendingPlaces = Collections.emptyList();
    /** Tên địa điểm tích lũy để vẫn có tên khi Room đã phát lại danh sách không còn điểm đó. */
    // Tên địa điểm tích lũy: khi vừa đóng dấu xong Room phát lại danh sách không còn điểm đó, nên cần
    // giữ tên lại để vẫn ghi được vào thông báo.
    private final Map<String, String> placeNames = new HashMap<>();
    // Đã đăng ký quan sát danh sách điểm chờ chưa (tránh đăng ký lặp mỗi lần onStartCommand).
    private boolean pendingObserved;
    // Đã đăng ký quan sát vị trí chưa.
    private boolean isObserving;
    // Nguồn vị trí đang nghe, để gỡ khi cần.
    private LiveData<LocationSample> locationSource;

    /** Thời gian chờ danh mục nạp xong trước khi kết luận không còn điểm nào để theo dõi. */
    // Thời gian chờ danh mục nạp xong trước khi kết luận không còn điểm nào để theo dõi (10 giây).
    private static final long EMPTY_GRACE_MS = 10_000L;

    /** Hết thời gian chờ mà danh sách điểm chờ vẫn rỗng: tắt Service và tắt cờ để lần mở app sau không bật lại. */
    // Việc chạy khi hết thời gian chờ: nếu danh sách vẫn rỗng thì tắt cờ theo dõi và dừng Service.
    private final Runnable stopIfStillEmpty = () -> {
        if (pendingPlaces.isEmpty()) {
            trackingController.setEnabled(false);
            shutDown();
        }
    };

    // Observer gắn với hàm onPendingChanged.
    private final Observer<List<PassportPlace>> pendingObserver = this::onPendingChanged;
    // Observer gắn với hàm onLocationSample.
    private final Observer<LocationSample> locationObserver = this::onLocationSample;

    /** Cho giao diện hỏi Service có đang chạy không. */
    public static boolean isRunning() {
        return running;
    }

    // Service được tạo: bật cờ running, dựng luồng đơn và tạo các kênh thông báo.
    @Override
    public void onCreate() {
        super.onCreate();
        running = true;
        executor = Executors.newSingleThreadExecutor();
        notificationHelper.createChannels();
    }

    // Các nhánh theo thứ tự: (1) nhận lệnh dừng; (2) chưa đăng nhập thì dừng; (3) bị hệ thống khởi động
    // lại mà người dùng đã tắt hoặc mất quyền thì dừng; (4) vào chế độ foreground; (5) bắt đầu quan sát
    // điểm chờ. START_STICKY nghĩa là hệ thống tự bật lại Service nếu nó bị giết.
    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        super.onStartCommand(intent, flags, startId);

        // Người dùng bấm "Dừng theo dõi" ở thông báo: tắt cờ và dừng. START_NOT_STICKY để hệ thống
        // không bật lại.
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            trackingController.setEnabled(false);
            shutDown();
            return START_NOT_STICKY;
        }
        // Dữ liệu hộ chiếu thuộc về từng tài khoản: không có phiên đăng nhập thì không theo dõi, không đóng dấu.
        // Dữ liệu hộ chiếu thuộc về từng tài khoản: không có phiên đăng nhập thì không theo dõi, không
        // đóng dấu.
        if (!session.isLoggedIn()) {
            trackingController.setEnabled(false);
            shutDown();
            return START_NOT_STICKY;
        }
        // Hệ thống khởi động lại Service với intent rỗng: chỉ chạy tiếp nếu người dùng đã bật và còn quyền.
        // intent null nghĩa là hệ thống khởi động lại Service sau khi bị giết: chỉ chạy tiếp nếu người
        // dùng vẫn bật và còn quyền vị trí chính xác.
        if (intent == null && !(trackingController.isEnabled() && hasFineLocationPermission())) {
            shutDown();
            return START_NOT_STICKY;
        }
        // Không vào được chế độ foreground (khởi động từ nền, thiếu quyền...): dừng thay vì để hệ thống
        // phạt.
        if (!enterForeground()) {
            shutDown();
            return START_NOT_STICKY;
        }
        // Chỉ đăng ký một lần: mỗi lần danh sách điểm chờ đổi thì onPendingChanged chạy.
        if (!pendingObserved) {
            pendingObserved = true;
            passportRepository.observePendingPlaces().observe(this, pendingObserver);
        }
        // Mọi điều kiện đạt, Service chạy; yêu cầu hệ thống bật lại nếu bị giết.
        return START_STICKY;
    }

    /** Hiện thông báo thường trực và khai báo kiểu foreground là location. */
    // Hiện thông báo thường trực và khai báo kiểu foreground là "location". @return false nếu hệ thống
    // không cho phép
    private boolean enterForeground() {
        try {
            // Dựng thông báo thường trực (có nút Dừng).
            Notification notification = notificationHelper.foregroundNotification();
            // Từ Android 10 phải khai báo kiểu foreground service; bản cũ hơn không có tham số này.
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(NotificationHelper.FOREGROUND_ID, notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);
            } else {
                startForeground(NotificationHelper.FOREGROUND_ID, notification);
            }
            return true;
        // Hệ thống từ chối (Android 12 trở lên cấm bật từ nền...): ghi log và báo thất bại.
        } catch (RuntimeException e) {
            // Không được phép chạy foreground (khởi động từ nền, thiếu quyền...).
            Log.w(TAG, "Không thể vào foreground", e);
            return false;
        }
    }

    /** Room phát danh sách điểm chờ (lần đầu và sau mỗi con dấu mới). */
    // Room phát danh sách điểm chờ (lần đầu và sau mỗi con dấu mới). Các việc: lưu bản sao + tên; dọn
    // bộ đếm của các điểm không còn chờ; rồi tùy danh sách có rỗng không mà nghe hay ngừng nghe vị trí.
    private void onPendingChanged(List<PassportPlace> list) {
        // Lưu bản sao để các mẫu vị trí dùng bản chụp ổn định.
        pendingPlaces = new ArrayList<>(list);
        // Tập mã các điểm còn chờ.
        final Set<String> ids = new HashSet<>();
        for (PassportPlace place : list) {
            ids.add(place.getId());
            // Ghi nhớ tên điểm (kể cả khi sau đó điểm biến mất khỏi danh sách).
            placeNames.put(place.getId(), place.getName());
        }
        // Trên luồng xử lý: giữ lại bộ đếm xác nhận chỉ cho các điểm còn chờ, xóa phần của điểm đã đóng
        // dấu.
        submit(() -> checkArrivalUseCase.retainHits(ids));

        // Hủy lần hẹn giờ dừng trước đó vì danh sách vừa đổi.
        mainHandler.removeCallbacks(stopIfStillEmpty);
        // Danh sách rỗng có thể chỉ do danh mục chưa nạp xong khi app vừa mở: ngừng nghe vị trí nhưng
        // chờ một lúc; vẫn rỗng thì coi như đã đóng hết dấu và tắt hẳn.
        if (list.isEmpty()) {
            // Danh sách rỗng có thể chỉ vì danh mục địa điểm chưa nạp xong khi app vừa mở. Ngừng nghe vị trí
            // ngay nhưng chờ một lúc: nếu vẫn rỗng thì coi như đã đóng hết dấu và tắt hẳn (kể cả cờ trackingEnabled).
            removeLocationObserver();
            mainHandler.postDelayed(stopIfStillEmpty, EMPTY_GRACE_MS);
        } else {
            // Còn điểm chờ: bắt đầu (hoặc tiếp tục) nghe vị trí.
            startObservingLocation();
        }
    }

    /**
     * Đăng ký nghe vị trí một lần. GPS chỉ bật khi có observer nên không đăng ký thì không tốn pin.
     */
    private void startObservingLocation() {
        if (isObserving) return;
        isObserving = true;
        locationSource = locationRepository.observeLocation();
        locationSource.observe(this, locationObserver);
    }

    // Mỗi mẫu vị trí: chụp danh sách điểm chờ hiện tại rồi giao cho luồng xử lý đơn. Kết quả đóng dấu
    // đưa về luồng chính để hiện thông báo.
    private void onLocationSample(LocationSample sample) {
        // Bản chụp danh sách để luồng nền dùng.
        final List<PassportPlace> snapshot = pendingPlaces;
        // Không còn điểm chờ: bỏ qua mẫu.
        if (snapshot.isEmpty()) return;
        submit(() -> {
            try {
                // Kiểm tra mẫu với các điểm chờ (khoảng cách, độ chính xác, giả lập vị trí, số lần xác
                // nhận) và có thể ghi con dấu.
                List<CheckArrivalResult> results = checkArrivalUseCase.execute(sample, snapshot);
                // Chuyển kết quả về luồng chính.
                mainHandler.post(() -> onResults(results));
            } catch (RuntimeException e) {
                // Lỗi ở một mẫu không được làm sập Service: ghi log rồi chờ mẫu sau.
                Log.e(TAG, "Xử lý mẫu vị trí thất bại", e);
            }
        });
    }

    // Với mỗi kết quả STAMPED thì hiện thông báo "Bạn đã đến ...". Service đã dừng thì bỏ qua.
    private void onResults(List<CheckArrivalResult> results) {
        // Service đã tắt trong lúc chờ kết quả.
        if (!running) return;
        for (CheckArrivalResult result : results) {
            if (result.getType() == ResultType.STAMPED) {
                String placeId = result.getPlaceId();
                // Tên đã lưu; thiếu thì dùng mã.
                String name = placeNames.get(placeId);
                notificationHelper.showStampNotification(placeId, name != null ? name : placeId);
            }
        }
    }

    /** Dừng sạch: ngừng nghe vị trí, bỏ thông báo thường trực, tự dừng Service. */
    private void shutDown() {
        removeLocationObserver();
        // Từ API 24 có hằng STOP_FOREGROUND_REMOVE; bản cũ dùng tham số true.
        if (Build.VERSION.SDK_INT >= 24) {
            stopForeground(STOP_FOREGROUND_REMOVE);
        } else {
            stopForeground(true);
        }
        // Yêu cầu hệ thống hủy Service.
        stopSelf();
    }

    /** Gỡ observer vị trí để GPS tự tắt. */
    private void removeLocationObserver() {
        if (locationSource != null) {
            locationSource.removeObserver(locationObserver);
            locationSource = null;
        }
        isObserving = false;
    }

    /** Đưa việc vào luồng đơn nếu còn hoạt động; Service đang bị hủy thì bỏ qua. */
    private void submit(Runnable task) {
        if (executor == null || executor.isShutdown()) return;
        try {
            executor.execute(task);
        // Executor đã đóng: bình thường khi Service đang tắt.
        } catch (RejectedExecutionException ignored) {
            // Service đang bị hủy.
        }
    }

    /** Có quyền vị trí chính xác không. */
    private boolean hasFineLocationPermission() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    // Dọn dẹp: hạ cờ running, dừng luồng xử lý, hủy mọi việc hẹn giờ.
    @Override
    public void onDestroy() {
        running = false;
        if (executor != null) executor.shutdownNow();
        mainHandler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
