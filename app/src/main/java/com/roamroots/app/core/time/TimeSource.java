package com.roamroots.app.core.time;

/** Cấp giờ hiện tại để Domain không gọi SystemClock và test được bằng giờ giả. */
public interface TimeSource {
    /** Thời gian kể từ lúc máy khởi động (tính cả lúc ngủ), cùng hệ quy chiếu với Location.getElapsedRealtimeNanos. */
    long elapsedRealtimeMillis();
}
