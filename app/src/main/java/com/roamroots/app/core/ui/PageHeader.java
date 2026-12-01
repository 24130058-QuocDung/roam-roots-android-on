package com.roamroots.app.core.ui;

import android.view.View;

import androidx.navigation.Navigation;

import com.roamroots.app.R;

/** Nối các nút của đầu trang dùng chung. Gọi một dòng trong onViewCreated của mỗi màn con. */
public final class PageHeader {
    private PageHeader() {}

    /** Mũi tên quay lại: về màn trước trong ngăn xếp điều hướng. Không có nút thì bỏ qua. */
    public static void setupBack(View screenRoot) {
        View back = screenRoot.findViewById(R.id.btnBack);
        if (back != null) {
            back.setOnClickListener(v -> Navigation.findNavController(v).popBackStack());
        }
    }
}
