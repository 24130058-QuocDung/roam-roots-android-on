package com.roamroots.app.feature.passport.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.roamroots.app.R;
import com.roamroots.app.core.ui.PageHeader;

import dagger.hilt.android.AndroidEntryPoint;

/** Bộ sưu tập huy hiệu: mở thì sáng, chưa mở thì xám. Bấm để xem mô tả. */
// Màn bộ sưu tập huy hiệu. Dữ liệu từ BadgeViewModel (đã ghép huy hiệu đã mở với danh mục).
@AndroidEntryPoint
public class BadgeGalleryFragment extends Fragment {
    // Số cột của lưới.
    private static final int COLUMNS = 3;

    // Adapter của lưới.
    private BadgeAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
        // Nạp layout của màn.
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_badge_gallery, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        // Lấy ViewModel.
        // Nối mũi tên quay lại ở đầu trang (trước đây chưa được gắn nên bấm không có tác dụng).
        PageHeader.setupBack(view);
        BadgeViewModel viewModel = new ViewModelProvider(this).get(BadgeViewModel.class);

        // Lưới huy hiệu.
        RecyclerView recyclerView = view.findViewById(R.id.rvBadges);
        // Bố cục lưới 3 cột.
        recyclerView.setLayoutManager(new GridLayoutManager(requireContext(), COLUMNS));
        // Truyền hàm xử lý bấm vào một huy hiệu.
        adapter = new BadgeAdapter(this::showBadgeDetail);
        recyclerView.setAdapter(adapter);

        // Danh sách đổi (mở thêm huy hiệu) thì đưa vào adapter để vẽ lại.
        viewModel.getBadges().observe(getViewLifecycleOwner(), badges -> adapter.submit(badges));
    }

    /**
     * Hiện hộp thoại mô tả huy hiệu và trạng thái (mở lúc nào hoặc chưa mở). @param badge huy hiệu được
     * bấm
     */
    private void showBadgeDetail(BadgeUiModel badge) {
        // Nội dung: mô tả, dòng trống, rồi trạng thái mở khóa.
        String message = badge.getDescription() + "\n\n" + (badge.isUnlocked()
                ? getString(R.string.badge_unlocked_at, badge.getUnlockedAtText())
                : getString(R.string.badge_locked));
        // Dựng hộp thoại kiểu Material; nút OK không cần xử lý gì nên truyền null.
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(badge.getName())
                .setMessage(message)
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }
}
