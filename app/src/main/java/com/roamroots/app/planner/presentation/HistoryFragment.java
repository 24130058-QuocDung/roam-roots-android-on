package com.roamroots.app.planner.presentation;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.roamroots.app.R;
import com.roamroots.app.planner.domain.model.ItinerarySummary;

import dagger.hilt.android.AndroidEntryPoint;

/** Tab "Lịch trình": các chuyến đã tạo. Bấm để xem, nhấn giữ để xóa. */
// Lấy danh sách tóm tắt từ HistoryViewModel (chỉ của tài khoản đang đăng nhập) và hiển thị bằng
// ItineraryCardAdapter.
@AndroidEntryPoint
public class HistoryFragment extends Fragment {
    // ViewModel cung cấp danh sách và xử lý xóa.
    private HistoryViewModel viewModel;
    // Adapter thẻ lịch trình.
    private ItineraryCardAdapter adapter;

    // Truyền layout fragment_history.
    public HistoryFragment() {
        super(R.layout.fragment_history);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        // Lấy ViewModel.
        viewModel = new ViewModelProvider(this).get(HistoryViewModel.class);

        // 0 = không giới hạn số thẻ; bấm thẻ thì gọi open().
        adapter = new ItineraryCardAdapter(0, this::open);
        adapter.setOnDeleteListener(this::confirmDelete);
        // Danh sách dọc.
        RecyclerView rv = view.findViewById(R.id.rvHistory);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        rv.setAdapter(adapter);

        // Dòng thông báo "chưa có lịch trình".
        View empty = view.findViewById(R.id.tvHistoryEmpty);
        // Mỗi khi danh sách đổi (tạo mới/xóa) thì cập nhật.
        viewModel.getItems().observe(getViewLifecycleOwner(), state -> {
            if (state == null) return;
            // Trạng thái rỗng thì hiện dòng thông báo.
            boolean isEmpty = state.status == HistoryUiState.Status.EMPTY;
            empty.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
            // Đưa danh sách mới cho adapter.
            adapter.submit(state.items);
        });
    }

    /** Mở màn kết quả của lịch trình được bấm. @param item lịch trình được chọn */
    private void open(ItinerarySummary item) {
        Bundle args = new Bundle();
        // Gửi mã lịch trình sang ResultFragment qua đối số điều hướng.
        args.putString("itineraryId", item.getId());
        // Đi theo action đã khai báo trong nav_graph.
        Navigation.findNavController(requireView()).navigate(R.id.action_history_to_result, args);
    }

    /** Dùng cho nhấn giữ nếu sau này adapter hỗ trợ; hiện xóa qua hộp thoại xác nhận. */
    // Hộp thoại xác nhận xóa; chỉ xóa khi người dùng bấm "Xóa". @param item lịch trình cần xóa
    void confirmDelete(ItinerarySummary item) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(item.getTitle())
                .setMessage("Xóa lịch trình này?")
                // Đồng ý: nhờ ViewModel xóa (ở luồng nền, đúng tài khoản).
                .setPositiveButton("Xóa", (d, w) -> viewModel.onDelete(item.getId()))
                .setNegativeButton("Hủy", null)
                .show();
    }
}
