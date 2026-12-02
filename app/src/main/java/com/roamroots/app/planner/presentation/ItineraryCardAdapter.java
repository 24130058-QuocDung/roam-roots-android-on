package com.roamroots.app.planner.presentation;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.roamroots.app.R;
import com.roamroots.app.core.ui.UiFormat;
import com.roamroots.app.planner.domain.model.ItinerarySummary;
import com.roamroots.app.planner.domain.model.TravelStyle;

import java.util.ArrayList;
import java.util.List;

/** Danh sách thẻ lịch trình dùng chung cho Planner ("Các lựa chọn lịch trình") và màn Lịch trình. */
// Một thẻ cho mỗi lịch trình (tóm tắt: tên, số ngày, số người, ngân sách, nhãn). Dùng ở hai nơi: danh
// sách gợi ý ở màn Planner (giới hạn vài thẻ) và tab Lịch trình (không giới hạn).
public class ItineraryCardAdapter extends RecyclerView.Adapter<ItineraryCardAdapter.Holder> {

    // Cách nơi dùng nhận sự kiện bấm một thẻ.
    public interface OnClick {
        void onItineraryClicked(ItinerarySummary item);
    }
    public interface OnDelete {
        void onItineraryDelete(ItinerarySummary item);
    }

    private OnDelete deleteListener;

    public void setOnDeleteListener(OnDelete deleteListener) {
        this.deleteListener = deleteListener;
        notifyDataSetChanged();
    }
    // Các thẻ đang hiển thị (đã cắt theo maxItems).
    private final List<ItinerarySummary> items = new ArrayList<>();
    // Nơi nhận sự kiện bấm.
    private final OnClick listener;
    // Số thẻ tối đa; 0 nghĩa là không giới hạn.
    private final int maxItems;
    // true: danh sách các lịch trình đã lưu (thẻ đầu gắn "Mới nhất"); false: các phương án nháp để
    // chọn (thẻ gắn "Phương án 1, 2, 3").
    private final boolean savedList;

    /** Danh sách lịch trình đã lưu. @param maxItems giới hạn số thẻ hiển thị (0 = không giới hạn). */
    // Nhận giới hạn số thẻ và hàm xử lý bấm.
    public ItineraryCardAdapter(int maxItems, OnClick listener) {
        this(maxItems, true, listener);
    }

    /** @param savedList false nếu đây là danh sách phương án nháp (chưa lưu). */
    public ItineraryCardAdapter(int maxItems, boolean savedList, OnClick listener) {
        this.maxItems = maxItems;
        this.savedList = savedList;
        this.listener = listener;
    }

    /**
     * Nạp danh sách mới (cắt còn tối đa maxItems thẻ đầu) rồi vẽ lại. @param newItems danh sách tóm
     * tắt; null coi như rỗng
     */
    public void submit(List<ItinerarySummary> newItems) {
        // Xóa danh sách cũ.
        items.clear();
        if (newItems != null) {
            for (ItinerarySummary s : newItems) {
                // Đã đủ số thẻ cho phép thì dừng.
                if (maxItems > 0 && items.size() >= maxItems) break;
                items.add(s);
            }
        }
        notifyDataSetChanged();
    }

    // Tạo một thẻ từ layout item_itinerary_card.
    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_itinerary_card, parent, false);
        return new Holder(v);
    }

    // Đổ dữ liệu lịch trình thứ position vào thẻ.
    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        // Lịch trình cần hiển thị.
        ItinerarySummary s = items.get(position);
        // Tên chuyến đi.
        h.title.setText(s.getTitle());
        // Số ngày (ví dụ "3 ngày").
        h.days.setText(s.getDays() + " ngày");
        // Số người.
        h.travelers.setText(s.getTravelers() + " người");
        // Ngân sách dạng rút gọn (ví dụ 3,5 triệu).
        h.budget.setText(UiFormat.moneyCompact(s.getTotalBudget()));

        // Danh sách đã lưu xếp mới nhất lên đầu nên thẻ đầu tiên là lịch trình mới nhất. Danh sách
        // phương án nháp thì không có "mới nhất": các thẻ ngang hàng nhau.
        boolean newest = savedList && position == 0;
        if (!savedList) {
            // Phương án nháp: "Phương án N" (tên nhịp độ nằm trong tiêu đề thẻ).
            h.tag.setText(h.itemView.getContext().getString(R.string.itinerary_tag_option, position + 1));
        } else {
            // Nhãn: "Mới nhất" cho thẻ đầu, các thẻ khác hiện phong cách chuyến đi (tiết kiệm, ẩm thực...).
            h.tag.setText(newest ? R.string.itinerary_tag_newest : styleLabel(s.getStyle()));
        }
        // Nền nhãn: san hô cho thẻ mới nhất, vàng cho thẻ còn lại.
        h.tag.setBackgroundResource(newest ? R.drawable.bg_rr_tag_coral : R.drawable.bg_rr_tag_gold);
        // Chỉ thẻ mới nhất có biểu tượng ngôi sao đầu nhãn (0 nghĩa là không có hình).
        h.tag.setCompoundDrawablesRelativeWithIntrinsicBounds(newest ? R.drawable.ic_rr_star : 0, 0, 0, 0);
        // Khoảng cách giữa sao và chữ.
        h.tag.setCompoundDrawablePadding(newest ? 4 : 0);
        // Bấm thẻ: báo nơi dùng (mở màn kết quả).
        h.itemView.setOnClickListener(v -> listener.onItineraryClicked(s));
        boolean canDelete = savedList && deleteListener != null;
        h.delete.setVisibility(canDelete ? View.VISIBLE : View.GONE);
        if (canDelete) {
            h.delete.setOnClickListener(v -> deleteListener.onItineraryDelete(s));
            h.itemView.setOnLongClickListener(v -> {
                deleteListener.onItineraryDelete(s);
                return true;
            });
        } else {
            h.delete.setOnClickListener(null);
            h.itemView.setOnLongClickListener(null);
            h.itemView.setLongClickable(false);
        }
    }

    /** Đổi phong cách chuyến đi thành chuỗi tài nguyên; giá trị lạ rơi về "Cân bằng". */
    private static int styleLabel(TravelStyle style) {
        switch (style) {
            case TIET_KIEM: return R.string.style_tiet_kiem;
            case AM_THUC: return R.string.style_am_thuc;
            case NGHI_DUONG: return R.string.style_nghi_duong;
            case CAN_BANG:
            default: return R.string.style_can_bang;
        }
    }

    // Số thẻ.
    @Override
    public int getItemCount() {
        return items.size();
    }

    // Giữ các View con của thẻ để tái sử dụng khi cuộn.
    static class Holder extends RecyclerView.ViewHolder {
        // Nhãn, tên chuyến, số ngày, số người, ngân sách.
        final TextView tag, title, days, travelers, budget;
        final View delete;
        Holder(View v) {
            super(v);
            tag = v.findViewById(R.id.tvTag);
            title = v.findViewById(R.id.tvTitle);
            days = v.findViewById(R.id.tvDays);
            travelers = v.findViewById(R.id.tvTravelers);
            budget = v.findViewById(R.id.tvBudget);
            delete = v.findViewById(R.id.btnDelete);
        }
    }
}
