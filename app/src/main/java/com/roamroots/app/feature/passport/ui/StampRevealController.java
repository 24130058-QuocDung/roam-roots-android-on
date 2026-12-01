package com.roamroots.app.feature.passport.ui;

import android.os.Handler;
import android.os.Looper;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Điều phối animation tuần tự: với mỗi con dấu chưa xem chạy STAMP, rồi SHINE nếu có huy hiệu mới.
 * Chỉ báo "xong" (onAnimationsFinished) khi cả hàng đợi chạy hết; chỉ các dấu có animation STAMP hoàn tất
 * mới được đưa vào danh sách đã xem. Mọi lời gọi Host đều được đăng lên luồng chính để không chạy
 * giữa lúc RecyclerView đang tính layout.
 */
// Máy trạng thái của chuỗi animation. Với mỗi con dấu trong hàng đợi:
//   1) pha STAMP: Host lật tới trang chứa ô và gọi markReady(); ô được vẽ lại và gọi consume() để nhận
// pha STAMP rồi chạy hiệu ứng;
//   2) hiệu ứng kết thúc -> onPhaseEnd(); nếu dấu có huy hiệu mới thì sang pha SHINE (lặp lại tương
// tự), không thì sang dấu kế tiếp;
//   3) hết hàng đợi -> Host.onAnimationsFinished() với danh sách dấu đã hoàn tất.
final class StampRevealController {
    // Hai giai đoạn của mỗi dấu: STAMP (đóng mực) và SHINE (ánh kim khi mở huy hiệu).
    enum Phase { STAMP, SHINE }

    // Nơi thực sự chạy hiệu ứng (PassportFragment). Controller chỉ điều phối thứ tự, không đụng vào
    // View.
    interface Host {
        /** Chuyển tới trang chứa con dấu, rồi gọi markReady() và rebind khi trang đã hiện. */
        void playStampAnimation(StampUiModel stamp);

        /** Hiện thông báo huy hiệu, rồi gọi markReady() và rebind để chạy ánh kim. */
        void playBadgeShine(StampUiModel stamp);

        void onAnimationsFinished(List<String> stampIds);
    }

    // Nơi nhận yêu cầu chạy animation.
    private final Host host;
    // Handler của luồng chính, để mọi lời gọi Host đều đăng vào hàng đợi giao diện, không chạy giữa lúc
    // RecyclerView đang tính layout.
    private final Handler handler = new Handler(Looper.getMainLooper());
    // Hàng đợi các dấu chờ animation, lấy từ đầu.
    private final ArrayDeque<StampUiModel> queue = new ArrayDeque<>();
    // Mã các điểm đang chờ tới lượt; ô của chúng được vẽ ẩn cho tới khi chạy.
    private final Set<String> awaiting = new HashSet<>();
    // Mã các con dấu mà pha STAMP đã chạy xong thật (không bị hủy). Chỉ những dấu này mới được đánh dấu
    // "đã xem".
    private final List<String> completedStampIds = new ArrayList<>();

    // Dấu đang được xử lý.
    private StampUiModel current;
    // Pha hiện tại của dấu đó.
    private Phase phase;
    // Host đã báo trang hiện xong và ô sẵn sàng nhận animation chưa.
    private boolean ready;
    // Chuỗi có đang chạy không (false sau khi hủy hoặc hết hàng đợi).
    private boolean active;

    // Nhận Host.
    StampRevealController(Host host) {
        this.host = host;
    }

    /** Chuẩn bị hàng đợi và đánh dấu các dấu đang chờ (ô được vẽ ẩn). Gọi TRƯỚC khi nạp trang vào adapter. */
    // Lập hàng đợi mới, đánh dấu các dấu đang chờ để ô vẽ ẩn. Gọi TRƯỚC khi nạp trang vào adapter.
    // @param stamps các dấu cần animation, theo thứ tự trang
    void prepare(List<StampUiModel> stamps) {
        // Xóa trạng thái cũ để bắt đầu sạch.
        queue.clear();
        awaiting.clear();
        completedStampIds.clear();
        current = null;
        ready = false;
        // Đưa từng dấu vào hàng đợi và vào tập "đang chờ".
        for (StampUiModel s : stamps) {
            queue.add(s);
            awaiting.add(s.getPlaceId());
        }
        // Chỉ kích hoạt nếu có việc để làm.
        active = !queue.isEmpty();
    }

    /** Bắt đầu chạy sau khi trang đã được vẽ. */
    // Bắt đầu chạy sau khi các trang đã được vẽ.
    void begin() {
        if (active) next();
    }

    /**
     * Ô của địa điểm này có đang chờ tới lượt animation không (nếu có thì phải vẽ ẩn).
     */
    boolean isAwaiting(String placeId) {
        return awaiting.contains(placeId);
    }

    /** Host báo trang đã hiện và ô sẵn sàng để chạy animation. */
    // Host báo trang đã hiện, ô sẵn sàng chạy animation.
    void markReady() {
        ready = true;
    }

    /** Ô được vẽ hỏi: có animation nào chờ chạy cho placeId không? Trả về nhiều nhất một lần mỗi giai đoạn. */
    // Ô vừa được vẽ lại hỏi "có animation nào chờ tôi không?". Chỉ trả về pha khi đúng ô đang xử lý và
    // Host đã báo sẵn sàng; sau khi trả thì hạ cờ ready để mỗi pha chỉ chạy đúng một lần.
    Phase consume(String placeId) {
        // Không phải lượt của ô này (hoặc chưa sẵn sàng): không có animation.
        if (!active || current == null || !ready || !current.getPlaceId().equals(placeId)) return null;
        // Đã giao animation, hạ cờ.
        ready = false;
        awaiting.remove(placeId);
        return phase;
    }

    // Host báo một pha đã kết thúc. @param completed true nếu chạy hết, false nếu bị hủy giữa chừng (ô
    // bị tái sử dụng, rời màn...).
    void onPhaseEnd(String placeId, boolean completed) {
        // Báo cáo từ ô không phải dấu đang xử lý (đến muộn): bỏ qua.
        if (!active || current == null || !current.getPlaceId().equals(placeId)) return;
        awaiting.remove(placeId);

        // Vừa xong pha đóng mực.
        if (phase == Phase.STAMP) {
            // Chỉ ghi nhận dấu hoàn tất thật.
            if (completed) completedStampIds.add(current.getStampId());
            // Có huy hiệu mới mở nhờ dấu này: sang pha SHINE thay vì chuyển dấu kế.
            if (completed && current.getNewBadgeKey() != null) {
                // Chuyển pha và hạ cờ ready để chờ Host báo sẵn sàng cho pha mới.
                phase = Phase.SHINE;
                ready = false;
                // Chụp dấu hiện tại để kiểm tra lại trước khi chạy (đề phòng trạng thái đã đổi lúc chờ
                // trong hàng đợi giao diện).
                final StampUiModel c = current;
                // Đăng lên luồng chính; chỉ chạy nếu chuỗi còn hoạt động và vẫn đang ở đúng dấu đó.
                handler.post(() -> {
                    if (active && current == c) host.playBadgeShine(c);
                });
                return;
            }
        }
        // Pha SHINE xong (hoặc không có huy hiệu, hoặc STAMP bị hủy): sang dấu kế tiếp.
        next();
    }

    /**
     * Hủy toàn bộ khi rời màn: dừng chuỗi, xóa hàng đợi và mọi việc đã hẹn. Các dấu chưa hoàn tất không
     * bị đánh dấu đã xem nên lần sau mở lại animation chạy lại.
     */
    void cancelAll() {
        active = false;
        queue.clear();
        awaiting.clear();
        current = null;
        ready = false;
        handler.removeCallbacksAndMessages(null);
    }

    /**
     * Lấy dấu kế tiếp để chạy pha STAMP; hết hàng đợi thì kết thúc chuỗi và báo Host kèm danh sách dấu
     * đã hoàn tất.
     */
    private void next() {
        // Hết hàng đợi: tắt chuỗi, sao chép danh sách dấu hoàn tất và báo Host qua luồng chính.
        if (queue.isEmpty()) {
            active = false;
            current = null;
            ready = false;
            final List<String> ids = new ArrayList<>(completedStampIds);
            handler.post(() -> host.onAnimationsFinished(ids));
            return;
        }
        // Lấy dấu đầu hàng đợi làm dấu hiện tại, bắt đầu từ pha STAMP.
        current = queue.poll();
        phase = Phase.STAMP;
        ready = false;
        final StampUiModel c = current;
        handler.post(() -> {
            if (active && current == c) host.playStampAnimation(c);
        });
    }
}
