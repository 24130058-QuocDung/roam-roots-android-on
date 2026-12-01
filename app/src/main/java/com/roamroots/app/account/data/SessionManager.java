package com.roamroots.app.account.data;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.security.crypto.EncryptedSharedPreferences;
import androidx.security.crypto.MasterKey;

import javax.inject.Inject;
import javax.inject.Singleton;

import dagger.hilt.android.qualifiers.ApplicationContext;

/**
 * Phiên đăng nhập: chỉ lưu mã người dùng (userId) đang đăng nhập, mã hóa bằng
 * EncryptedSharedPreferences. Nếu máy không tạo được khóa mã hóa thì dùng SharedPreferences thường.
 */
// Chỉ lưu mã người dùng, không lưu mật khẩu hay token. Đăng xuất = xóa mã này.
@Singleton
public class SessionManager {
    // Khóa lưu mã người dùng.
    private static final String KEY_USER_ID = "user_id";
    // -1 nghĩa là chưa đăng nhập (mã người dùng thật bắt đầu từ 1 nên không trùng).
    private static final int NO_USER = -1;

    // Kho lưu trữ (mã hóa nếu được).
    private final SharedPreferences prefs;

    // Cố tạo kho mã hóa: khóa chính AES-256-GCM trong Android Keystore; tên khóa mã hóa bằng
    // AES256-SIV, giá trị bằng AES256-GCM. Một số máy lỗi Keystore nên nếu thất bại thì dùng kho thường
    // (vẫn an toàn vì chỉ chứa mã số).
    @Inject
    public SessionManager(@ApplicationContext Context context) {
        // Biến tạm để gán trong cả hai nhánh.
        SharedPreferences p;
        try {
            MasterKey masterKey = new MasterKey.Builder(context)
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .build();
            p = EncryptedSharedPreferences.create(
                    context,
                    "secure_session_prefs",
                    masterKey,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM);
        } catch (Exception e) {
            p = context.getSharedPreferences("fallback_session_prefs", Context.MODE_PRIVATE);
        }
        // Gán kho đã chọn.
        this.prefs = p;
    }

    /**
     * Lưu mã người dùng sau khi đăng nhập đúng. apply() ghi bất đồng bộ nên không chặn giao diện.
     */
    public void saveSession(int userId) {
        prefs.edit().putInt(KEY_USER_ID, userId).apply();
    }

    /** @return mã người dùng đang đăng nhập, hoặc -1 nếu chưa đăng nhập. */
    // Mã người dùng hiện tại; -1 nếu chưa đăng nhập.
    public int getUserId() {
        return prefs.getInt(KEY_USER_ID, NO_USER);
    }

    // Đã đăng nhập khi mã khác -1.
    public boolean isLoggedIn() {
        return getUserId() != NO_USER;
    }

    /** Đăng xuất: xóa mọi dữ liệu phiên. */
    public void clear() {
        prefs.edit().clear().apply();
    }
}
