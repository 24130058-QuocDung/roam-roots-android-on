package com.roamroots.app.map;

import android.location.Location;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.roamroots.app.R;
import com.roamroots.app.catalog.data.PlaceEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Danh sách địa điểm trong BottomSheet: bấm dòng để xem trên bản đồ, bấm "Chỉ đường" để mở Google Maps. */
// Adapter của RecyclerView: biến mỗi PlaceEntity thành một dòng item_place. Chỉ tạo đủ số dòng vừa màn
// hình và tái sử dụng khi cuộn.
class PlaceListAdapter extends RecyclerView.Adapter<PlaceListAdapter.Holder> {
    // Cách Fragment nhận sự kiện bấm mà Adapter không cần biết Fragment là gì.
    interface Listener {
        // Bấm vào dòng: xem địa điểm trên bản đồ.
        void onPlaceClick(PlaceEntity place);

        // Bấm "Chỉ đường": mở Google Maps.
        void onDirectionsClick(PlaceEntity place);
    }

    // Nơi nhận sự kiện bấm.
    private final Listener listener;
    // Danh sách địa điểm đang hiển thị.
    private final List<PlaceEntity> items = new ArrayList<>();
    // Vĩ độ điểm gốc (vị trí người dùng hoặc tâm bản đồ) để tính khoảng cách.
    private double originLat;
    // Kinh độ điểm gốc.
    private double originLng;

    // Nhận listener và điểm gốc ban đầu.
    PlaceListAdapter(Listener listener, double originLat, double originLng) {
        this.listener = listener;
        this.originLat = originLat;
        this.originLng = originLng;
    }

    /**
     * Thay toàn bộ danh sách rồi vẽ lại (đơn giản vì danh sách nhỏ, khoảng vài chục dòng).
     */
    void submit(List<PlaceEntity> list) {
        items.clear();
        items.addAll(list);
        notifyDataSetChanged();
    }

    /** Đổi điểm gốc (khi có vị trí mới) để khoảng cách hiện lại cho đúng. */
    void setOrigin(double lat, double lng) {
        originLat = lat;
        originLng = lng;
        notifyDataSetChanged();
    }

    // Tạo một dòng mới từ layout item_place (chỉ chạy lúc cần thêm dòng).
    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_place, parent, false));
    }

    // Đổ dữ liệu của địa điểm thứ position vào dòng.
    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        // Địa điểm cần hiển thị.
        PlaceEntity p = items.get(position);
        // Mảng nhận kết quả của distanceBetween (API của Android trả kết quả qua mảng).
        float[] result = new float[1];
        // Tính khoảng cách mét giữa điểm gốc và địa điểm; kết quả nằm ở result[0].
        Location.distanceBetween(originLat, originLng, p.latitude, p.longitude, result);
        // Ghi tên địa điểm.
        h.name.setText(p.name);
        // Ghi mô tả; null thì để trống để khỏi hiện chữ "null".
        h.desc.setText(p.description == null ? "" : p.description);
        // Đổi mét ra km, một chữ số thập phân, dùng Locale.US để dấu thập phân luôn là dấu chấm.
        h.distance.setText(String.format(Locale.US, "%.1f km", result[0] / 1000f));
        // Bấm cả dòng: xem trên bản đồ.
        h.itemView.setOnClickListener(v -> listener.onPlaceClick(p));
        // Bấm nút chỉ đường.
        h.directions.setOnClickListener(v -> listener.onDirectionsClick(p));
    }

    // Số dòng RecyclerView cần.
    @Override
    public int getItemCount() {
        return items.size();
    }

    // Giữ sẵn các View con của một dòng để khỏi findViewById lặp lại mỗi lần cuộn.
    static class Holder extends RecyclerView.ViewHolder {
        final TextView name;
        final TextView desc;
        final TextView distance;
        final View directions;

        // Tìm các View con một lần khi tạo dòng.
        Holder(View v) {
            super(v);
            name = v.findViewById(R.id.tv_place_name);
            desc = v.findViewById(R.id.tv_place_desc);
            distance = v.findViewById(R.id.tv_place_distance);
            directions = v.findViewById(R.id.tv_place_directions);
        }
    }
}
