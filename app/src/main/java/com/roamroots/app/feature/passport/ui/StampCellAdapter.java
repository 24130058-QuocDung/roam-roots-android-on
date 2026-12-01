package com.roamroots.app.feature.passport.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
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

import java.util.List;

/** Lưới các ô con dấu trong một trang (2 cột). */
// Một trang sổ là một lưới các ô con dấu. Adapter này vẽ lưới đó và phối hợp với StampRevealController
// để chạy animation đóng dấu đúng lúc, đúng ô.
final class StampCellAdapter extends RecyclerView.Adapter<StampCellAdapter.CellViewHolder> {
    // Các ô của trang này.
    private final List<StampUiModel> items;
    // Bộ điều phối animation: cho biết ô nào cần chạy và giai đoạn nào.
    private final StampRevealController controller;

    StampCellAdapter(List<StampUiModel> items, StampRevealController controller) {
        this.items = items;
        this.controller = controller;
    }

    /**
     * Vị trí ô của một địa điểm trong trang; -1 nếu không có. Dùng để vẽ lại đúng ô cần animation.
     */
    int indexOf(String placeId) {
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).getPlaceId().equals(placeId)) return i;
        }
        return -1;
    }

    // Tạo một ô từ layout item_stamp_cell.
    @NonNull
    @Override
    public CellViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_stamp_cell, parent, false);
        return new CellViewHolder(view);
    }

    // Đổ dữ liệu vào ô.
    @Override
    public void onBindViewHolder(@NonNull CellViewHolder holder, int position) {
        holder.bind(items.get(position), controller);
    }

    // Ô bị tái sử dụng cho dòng khác: hủy animation đang chạy để nó không vẽ lên nội dung mới.
    @Override
    public void onViewRecycled(@NonNull CellViewHolder holder) {
        holder.cancelRunning();
    }

    // Số ô.
    @Override
    public int getItemCount() {
        return items.size();
    }

    // Giữ các View của một ô và animation đang chạy.
    static final class CellViewHolder extends RecyclerView.ViewHolder {
        // Hình con dấu.
        private final ImageView ivStamp;
        // Tên địa điểm.
        private final TextView tvName;
        // Ngày đóng dấu hoặc "chưa ghé".
        private final TextView tvDate;
        // Lớp ánh sáng quét ngang khi dấu hiện ra.
        private final View viewShine;
        // Animation đang chạy trên ô này (null nếu không có), để hủy khi cần.
        private Animator running;

        CellViewHolder(@NonNull View itemView) {
            super(itemView);
            ivStamp = itemView.findViewById(R.id.ivStamp);
            tvName = itemView.findViewById(R.id.tvName);
            tvDate = itemView.findViewById(R.id.tvDate);
            viewShine = itemView.findViewById(R.id.viewShine);
        }

        /**
         * Hiển thị một ô. Luôn đặt lại trạng thái View trước vì ô có thể được tái sử dụng từ dòng khác.
         */
        void bind(StampUiModel model, StampRevealController controller) {
            // Hủy animation cũ trước khi đổ dữ liệu mới.
            cancelRunning();
            // Context để tra ảnh theo tên.
            Context context = itemView.getContext();
            tvName.setText(model.getPlaceName());
            // Ảnh con dấu theo khóa chữ; thiếu thì dùng ảnh giữ chỗ.
            ivStamp.setImageResource(ResourceKeys.drawable(context, model.getIconKey(), R.drawable.ic_stamp_placeholder));
            // Ẩn lớp ánh sáng, đặt lại tỉ lệ ảnh về 1 (đề phòng ô tái sử dụng đang dở animation).
            viewShine.setVisibility(View.INVISIBLE);
            ivStamp.setScaleX(1f);
            ivStamp.setScaleY(1f);

            // Chưa đến địa điểm này: ô xám mờ, góc xoay 0, dòng chữ "chưa ghé", rồi dừng.
            if (!model.isStamped()) {
                // Chưa đến: ô xám mờ.
                ColorMatrix gray = new ColorMatrix();
                gray.setSaturation(0f);
                ivStamp.setColorFilter(new ColorMatrixColorFilter(gray));
                ivStamp.setAlpha(0.35f);
                ivStamp.setRotation(0f);
                tvDate.setText(R.string.passport_not_visited);
                return;
            }

            // Đã đóng dấu: bỏ bộ lọc xám, xoay nhẹ như dấu đóng thật.
            ivStamp.clearColorFilter();
            ivStamp.setRotation(StampAnimator.RESTING_ROTATION);
            // Hiện ngày giờ đóng dấu.
            tvDate.setText(model.getStampedAtText());
            // Dấu mới đang chờ animation thì phải ẩn đi trước, nếu không nó hiện sẵn rồi mới "đóng" thì
            // mất hiệu ứng.
            boolean hidden = model.isUnrevealedStamp() && controller.isAwaiting(model.getPlaceId());
            // Ẩn (0) nếu đang chờ animation, ngược lại hiện đủ (1).
            ivStamp.setAlpha(hidden ? 0f : 1f);

            // Hỏi controller ô này cần chạy giai đoạn nào (STAMP hoặc SHINE) hay không cần. consume()
            // đồng thời đánh dấu giai đoạn đã nhận.
            StampRevealController.Phase phase =
                    model.isUnrevealedStamp() ? controller.consume(model.getPlaceId()) : null;
            // Giai đoạn 1: dấu "đóng" xuống (phóng to rồi thu về).
            if (phase == StampRevealController.Phase.STAMP) {
                play(StampAnimator.stampIn(ivStamp), model.getPlaceId(), controller);
            // Giai đoạn 2: ánh sáng quét qua ô.
            } else if (phase == StampRevealController.Phase.SHINE) {
                play(StampAnimator.shine(viewShine, itemView), model.getPlaceId(), controller);
            }
        }

        /**
         * Chạy animation, gắn listener để báo controller khi xong, và ghi nhớ để có thể hủy.
         */
        private void play(Animator animator, String placeId, StampRevealController controller) {
            animator.addListener(new PhaseListener(placeId, controller));
            running = animator;
            animator.start();
        }

        /** Hủy animation đang chạy (nếu có). */
        void cancelRunning() {
            if (running != null) {
                Animator a = running;
                running = null;
                // Hủy sẽ gọi onAnimationCancel rồi onAnimationEnd; PhaseListener dùng thứ tự đó để biết
                // giai đoạn bị hủy giữa chừng.
                a.cancel();   // gọi onAnimationCancel rồi onAnimationEnd
            }
        }
    }

    /** Báo cho controller khi một giai đoạn kết thúc; cancelled bằng true nếu bị hủy giữa chừng. */
    // Báo cho controller khi một giai đoạn animation kết thúc, kèm việc nó chạy hết hay bị hủy.
    private static final class PhaseListener extends AnimatorListenerAdapter {
        private final String placeId;
        private final StampRevealController controller;
        // true nếu animation bị hủy giữa chừng.
        private boolean cancelled;

        PhaseListener(String placeId, StampRevealController controller) {
            this.placeId = placeId;
            this.controller = controller;
        }

        // Ghi nhận là bị hủy (onAnimationEnd vẫn được gọi sau đó).
        @Override
        public void onAnimationCancel(Animator animation) {
            cancelled = true;
        }

        // Báo controller: hoàn thành thật (true) hay bị hủy (false) để nó quyết định có chuyển sang
        // giai đoạn kế tiếp không.
        @Override
        public void onAnimationEnd(Animator animation) {
            controller.onPhaseEnd(placeId, !cancelled);
        }
    }
}
