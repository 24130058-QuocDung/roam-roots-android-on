package com.roamroots.app.core;

/**
 * Bọc một nội dung chỉ cho phép đọc MỘT lần (dùng cho điều hướng, thông báo).
 *
 * <p>Vì sao cần: LiveData giữ giá trị cuối. Nếu điều hướng nằm trong state thì khi người dùng
 * bấm Back về màn nhập, Fragment quan sát lại và nhảy sang màn kết quả lần nữa. Với Event,
 * lần quan sát thứ hai nhận null.</p>
 *
 * @param <T> kiểu nội dung (ví dụ itineraryId)
 */
public class Event<T> {
    private final T content;
    private boolean handled = false;

    public Event(T content) {
        this.content = content;
    }

    /** Trả nội dung đúng một lần, những lần sau trả null. */
    public synchronized T getContentIfNotHandled() {
        if (handled) {
            return null;
        }
        handled = true;
        return content;
    }

    /** Xem nội dung mà không đánh dấu đã xử lý. */
    public T peekContent() {
        return content;
    }
}
