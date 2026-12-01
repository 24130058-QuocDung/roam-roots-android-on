package com.roamroots.app.catalog.domain;

/**
 * Mã nhóm danh mục của địa điểm. Dữ liệu trong DB là chuỗi tự do, nên thêm nhóm mới chỉ cần
 * thêm dòng dữ liệu; các hằng số này chỉ dành cho nhóm mà logic code có nhắc tới.
 */
public final class Categories {
    public static final String HERITAGE = "heritage"; // di tích
    public static final String FOOD = "food";         // ẩm thực
    public static final String STAY = "stay";         // lưu trú
    public static final String CHECKIN = "checkin";   // điểm check-in

    private Categories() { }
}
