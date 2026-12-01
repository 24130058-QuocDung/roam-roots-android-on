package com.roamroots.app.feature.passport.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.roamroots.app.R;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Các trang của sổ hộ chiếu (ViewPager2). Mỗi trang là một lưới tối đa 6 ô. */
// Adapter của ViewPager2: mỗi trang chứa một RecyclerView lưới 2 cột (một StampCellAdapter).
final class StampPageAdapter extends RecyclerView.Adapter<StampPageAdapter.PageViewHolder> {
    // Số cột lưới trong mỗi trang.
    private static final int COLUMNS = 2;

    // Bộ điều phối animation chia sẻ cho mọi ô.
    private final StampRevealController controller;
    // Dữ liệu các trang hiện tại.
    private List<List<StampUiModel>> pages = Collections.emptyList();
    // Các adapter ô đang gắn vào trang nhìn thấy; dùng để vẽ lại đúng ô khi cần animation.
    private final Set<StampCellAdapter> boundCellAdapters = new HashSet<>();

    StampPageAdapter(StampRevealController controller) {
        this.controller = controller;
    }

    /** Bỏ qua nếu nội dung không đổi để không vẽ lại và không làm đứt animation. */
    // Mỗi lần gọi: nếu nội dung y hệt thì bỏ qua; khác thì thay trang và vẽ lại.
    void submit(List<List<StampUiModel>> newPages) {
        // Không đổi gì thì không vẽ lại, tránh cắt ngang animation đang chạy.
        if (pages.equals(newPages)) return;
        pages = new ArrayList<>(newPages);
        boundCellAdapters.clear();
        notifyDataSetChanged();
    }

    /**
     * Tìm trang chứa một địa điểm; -1 nếu không có. Dùng để lật tới trang cần animation.
     */
    int pageIndexOf(String placeId) {
        for (int i = 0; i < pages.size(); i++) {
            for (StampUiModel m : pages.get(i)) {
                if (m.getPlaceId().equals(placeId)) return i;
            }
        }
        return -1;
    }

    /** Vẽ lại ô của placeId (nếu trang đang được gắn) để ô hỏi controller có animation cần chạy không. */
    // Báo các trang đang gắn vẽ lại ô của địa điểm này.
    void rebind(String placeId) {
        // Duyệt bản sao vì trong lúc vẽ lại tập gốc có thể bị sửa.
        for (StampCellAdapter cells : new ArrayList<>(boundCellAdapters)) {
            int index = cells.indexOf(placeId);
            // Ô có trong trang này thì vẽ lại để hỏi controller xem có cần chạy animation.
            if (index >= 0) cells.notifyItemChanged(index);
        }
    }

    // Tạo một trang từ layout item_stamp_page.
    @NonNull
    @Override
    public PageViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_stamp_page, parent, false);
        return new PageViewHolder(view);
    }

    // Gắn dữ liệu vào trang thứ position.
    @Override
    public void onBindViewHolder(@NonNull PageViewHolder holder, int position) {
        // Trang này đang dùng adapter cũ: gỡ khỏi tập theo dõi.
        if (holder.cellAdapter != null) boundCellAdapters.remove(holder.cellAdapter);
        // Tạo adapter ô mới cho dữ liệu của trang.
        StampCellAdapter cells = new StampCellAdapter(pages.get(position), controller);
        holder.cellAdapter = cells;
        // Gắn vào RecyclerView của trang.
        holder.recyclerView.setAdapter(cells);
        // Ghi nhớ để rebind() tìm thấy.
        boundCellAdapters.add(cells);
    }

    // Trang bị tái sử dụng: gỡ adapter để không rò rỉ và không còn nhận cập nhật.
    @Override
    public void onViewRecycled(@NonNull PageViewHolder holder) {
        if (holder.cellAdapter != null) {
            boundCellAdapters.remove(holder.cellAdapter);
            holder.cellAdapter = null;
        }
        holder.recyclerView.setAdapter(null);
    }

    // Số trang.
    @Override
    public int getItemCount() {
        return pages.size();
    }

    // Giữ RecyclerView lưới của trang và adapter ô hiện tại.
    static final class PageViewHolder extends RecyclerView.ViewHolder {
        // Lưới ô của trang.
        final RecyclerView recyclerView;
        // Adapter ô đang gắn (null khi trang chưa gắn).
        StampCellAdapter cellAdapter;

        PageViewHolder(@NonNull View itemView) {
            super(itemView);
            recyclerView = itemView.findViewById(R.id.rvCells);
            // Bố cục lưới 2 cột, đặt một lần lúc tạo.
            recyclerView.setLayoutManager(new GridLayoutManager(itemView.getContext(), COLUMNS));
        }
    }
}
