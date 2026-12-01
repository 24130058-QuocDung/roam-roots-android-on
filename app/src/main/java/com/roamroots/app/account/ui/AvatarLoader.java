package com.roamroots.app.account.ui;

import android.widget.ImageView;

import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;

import com.bumptech.glide.Glide;
import com.roamroots.app.R;

import java.io.File;

/** Hiển thị ảnh đại diện tròn từ tệp trong bộ nhớ trong; chưa có ảnh thì dùng ảnh mặc định. */
// Lớp tiện ích (không tạo đối tượng): hai bản load, một cho Fragment và một cho Activity, vì Glide cần
// biết vòng đời nào để tự hủy yêu cầu tải ảnh.
final class AvatarLoader {
    private AvatarLoader() { }

    /**
     * @param fragment nơi hiển thị (Glide gắn vòng đời vào đây)
     * @param target ImageView sẽ chứa ảnh
     * @param path đường dẫn tệp ảnh trong bộ nhớ trong, có thể null hoặc rỗng
     */
    static void load(Fragment fragment, ImageView target, @Nullable String path) {
        // Chưa có ảnh hoặc tệp đã bị xóa: hiện ảnh mặc định và dừng, tránh Glide báo lỗi.
        if (path == null || path.isEmpty() || !new File(path).exists()) {
            target.setImageResource(R.drawable.ic_avatar_placeholder);
            return;
        }
        // Có ảnh: Glide đọc tệp, cắt tròn và gán vào ImageView (tự cache, tự hủy khi Fragment bị hủy).
        Glide.with(fragment).load(new File(path)).circleCrop().into(target);
    }

    /**
     * Bản dành cho Activity, cùng logic với bản Fragment.
     * @param activity nơi hiển thị
     * @param target ImageView sẽ chứa ảnh
     * @param path đường dẫn tệp ảnh
     */
    static void load(FragmentActivity activity, ImageView target, @Nullable String path) {
        // Chưa có ảnh hoặc tệp đã bị xóa: hiện ảnh mặc định.
        if (path == null || path.isEmpty() || !new File(path).exists()) {
            target.setImageResource(R.drawable.ic_avatar_placeholder);
            return;
        }
        // Có ảnh: đọc tệp, cắt tròn, gán vào ImageView.
        Glide.with(activity).load(new File(path)).circleCrop().into(target);
    }
}
