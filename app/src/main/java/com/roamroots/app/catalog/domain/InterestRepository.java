package com.roamroots.app.catalog.domain;

import androidx.lifecycle.LiveData;

import java.util.List;

/** Nguồn danh sách sở thích. Form dùng LiveData để dựng chip; bản đồng bộ dành cho luồng nền. */
public interface InterestRepository {
    LiveData<List<Interest>> observeAll();

    /** GỌI Ở LUỒNG NỀN. */
    List<Interest> getAll();
}
