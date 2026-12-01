package com.roamroots.app.app;

import android.app.Application;
import android.content.pm.ApplicationInfo;
import android.util.Log;

import com.google.firebase.FirebaseApp;
import com.google.firebase.appcheck.FirebaseAppCheck;
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory;
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory;
import com.roamroots.app.catalog.data.CatalogSource;
import com.roamroots.app.catalog.data.CatalogSync;
import com.roamroots.app.core.AppExecutors;
import com.roamroots.app.map.OsmConfig;
import com.roamroots.app.mascot.infrastructure.MascotSpeechService;

import javax.inject.Inject;

import dagger.hilt.android.HiltAndroidApp;

/**
 * Application: nạp/cập nhật danh mục địa điểm mỗi lần mở app (ở luồng nền). Khai báo trong
 * AndroidManifest: {@code android:name=".app.RoamApp"}.
 *
 * <p>Nhờ CatalogSync idempotent theo version, gọi mỗi lần mở app là an toàn và gần như miễn phí khi
 * danh mục không đổi. Trước khi seed xong, AI Planner sẽ báo NOT_ENOUGH_PLACES; thực tế seed chỉ mất
 * vài trăm mili giây lần đầu.</p>
 */
@HiltAndroidApp
public class RoamApp extends Application {
    @Inject AppExecutors executors;
    @Inject CatalogSync catalogSync;
    @Inject CatalogSource seedSource;

    /**
     * Bật Firebase App Check cho Firebase AI Logic. Máy debug dùng debug provider: lần chạy đầu xem
     * Logcat (lọc "DebugAppCheckProvider") để lấy mã debug và đăng ký trong Firebase console.
     */
    private void initAppCheck() {
        try {
            FirebaseApp.initializeApp(this);
            boolean debuggable = (getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0;
            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(debuggable
                    ? DebugAppCheckProviderFactory.getInstance()
                    : PlayIntegrityAppCheckProviderFactory.getInstance());
        } catch (Exception e) {
            Log.w("AppCheck", "Không bật được App Check", e);
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        initAppCheck(); // PHẢI chạy trước khi gọi Gemini, nếu không AI bị Firebase từ chối
        OsmConfig.init(this); // bản đồ (chức năng 1) phải cấu hình trước khi tạo MapView
        MascotSpeechService.getOrCreate(this); // khởi động sẵn giọng nói của Bé Méo
        executors.io().execute(new Runnable() {
            @Override
            public void run() {
                try {
                    CatalogSync.Result r = catalogSync.sync(seedSource);
                    Log.i("Catalog", "applied=" + r.applied + " upserted=" + r.upserted
                            + " deactivated=" + r.deactivated + " skipped=" + r.skippedInvalid);
                } catch (Exception e) {
                    Log.e("Catalog", "Không nạp được danh mục địa điểm", e);
                }
            }
        });
    }
}
