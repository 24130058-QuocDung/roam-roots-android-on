package com.roamroots.app.feature.passport.ui;

import android.content.Context;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.roamroots.app.R;

import java.util.ArrayList;
import java.util.List;

/** Lưới huy hiệu: đã mở hiện màu, chưa mở hiện xám mờ. */
// Adapter của RecyclerView hiển thị lưới huy hiệu (xem GridLayoutManager 3 cột ở BadgeGalleryFragment).
final class BadgeAdapter extends RecyclerView.Adapter<BadgeAdapter.BadgeViewHolder> {
    // Cách Fragment nhận sự kiện bấm một huy hiệu mà Adapter không cần biết Fragment.
    interface OnBadgeClickListener {
        void onBadgeClicked(BadgeUiModel badge);
    }

    // Danh sách huy hiệu đang hiển thị (cả mở và chưa mở).
    private final List<BadgeUiModel> items = new ArrayList<>();
    // Nơi nhận sự kiện bấm.
    private final OnBadgeClickListener listener;

    BadgeAdapter(OnBadgeClickListener listener) {
        this.listener = listener;
    }

    /** Thay toàn bộ danh sách rồi vẽ lại (danh sách nhỏ nên không cần DiffUtil). */
    void submit(List<BadgeUiModel> badges) {
        items.clear();
        items.addAll(badges);
        notifyDataSetChanged();
    }

    // Tạo một ô từ layout item_badge, chỉ chạy khi cần thêm ô mới.
    @NonNull
    @Override
    public BadgeViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_badge, parent, false);
        return new BadgeViewHolder(view);
    }

    // Đổ dữ liệu huy hiệu thứ position vào ô.
    @Override
    public void onBindViewHolder(@NonNull BadgeViewHolder holder, int position) {
        holder.bind(items.get(position), listener);
    }

    // Số ô cần vẽ.
    @Override
    public int getItemCount() {
        return items.size();
    }

    // Giữ sẵn các View con để không phải findViewById mỗi lần cuộn.
    static final class BadgeViewHolder extends RecyclerView.ViewHolder {
        // Biểu tượng huy hiệu.
        private final ImageView ivBadge;
        // Tên huy hiệu.
        private final TextView tvName;

        BadgeViewHolder(@NonNull View itemView) {
            super(itemView);
            ivBadge = itemView.findViewById(R.id.ivBadge);
            tvName = itemView.findViewById(R.id.tvBadgeName);
        }

        /** Hiển thị một huy hiệu: đã mở thì đủ màu, chưa mở thì xám mờ. */
        void bind(final BadgeUiModel badge, final OnBadgeClickListener listener) {
            // Cần Context để tra tài nguyên ảnh theo tên.
            Context context = itemView.getContext();
            // Ghi tên.
            tvName.setText(badge.getName());
            // Tìm ảnh theo khóa chữ (iconKey) trong drawable; không có thì dùng ảnh giữ chỗ để app
            // không crash.
            ivBadge.setImageResource(ResourceKeys.drawable(context, badge.getIconKey(), R.drawable.ic_badge_placeholder));
            // Đã mở: bỏ bộ lọc màu, độ trong suốt đầy đủ.
            if (badge.isUnlocked()) {
                ivBadge.clearColorFilter();
                ivBadge.setAlpha(1f);
            } else {
                // Chưa mở: đặt độ bão hòa màu về 0 (ra ảnh xám) rồi làm mờ còn 35% để gợi ý "chưa đạt".
                ColorMatrix gray = new ColorMatrix();
                gray.setSaturation(0f);
                ivBadge.setColorFilter(new ColorMatrixColorFilter(gray));
                ivBadge.setAlpha(0.35f);
            }
            // Bấm ô: báo cho Fragment hiện hộp thoại chi tiết.
            itemView.setOnClickListener(v -> listener.onBadgeClicked(badge));
        }
    }
}
