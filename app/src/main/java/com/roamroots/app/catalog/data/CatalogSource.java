package com.roamroots.app.catalog.data;

import java.io.IOException;

/**
 * Điểm mở rộng của DANH MỤC ĐỊA ĐIỂM THAY ĐỔI ĐƯỢC. Mỗi nguồn (file trong app, Firebase Realtime
 * Database, một tệp tải về, công cụ quản trị...) chỉ cần hiện thực interface này; CatalogSync lo phần
 * hợp nhất vào Room. Thêm nguồn mới KHÔNG phải sửa bảng, DAO hay Planner.
 */
public interface CatalogSource {
    /** Định danh ổn định của nguồn, ghi vào cột origin (ví dụ "seed", "remote"). */
    String id();

    /** Đọc toàn bộ nội dung nguồn cung cấp. Chạy ở luồng nền. */
    CatalogSnapshot load() throws IOException;
}
