package com.roamroots.app.planner.data.generator;

import com.roamroots.app.catalog.domain.Place;
import com.roamroots.app.planner.domain.generator.ItineraryGenerator;
import com.roamroots.app.planner.domain.model.DraftPlan;
import com.roamroots.app.planner.domain.model.GenerationException;
import com.roamroots.app.planner.domain.model.PlanError;
import com.roamroots.app.planner.domain.model.TripRequest;

import java.util.List;
import java.util.concurrent.CancellationException;

/**
 * Bọc hai bộ sinh lịch: thử bộ chính (thường là Gemini), lỗi gì cũng chuyển sang bộ dự phòng
 * (thuật toán nội bộ) để lỗi AI không bao giờ làm hỏng lượt tạo.
 *
 * <p>NGOẠI LỆ QUAN TRỌNG: khi người dùng hủy (luồng bị ngắt) thì KHÔNG chuyển sang dự phòng mà
 * truyền tiếp việc hủy, nếu không ứng dụng sẽ tiếp tục chạy thuật toán sau khi đã bị hủy.</p>
 */
public class FallbackItineraryGenerator implements ItineraryGenerator {

    /** Điểm gắn log/thống kê: biết vì sao AI lỗi (chỉ để theo dõi, không chặn người dùng). */
    public interface Listener {
        void onPrimaryFailed(PlanError reason, Throwable cause);
    }

    private static final Listener NO_OP = new Listener() {
        @Override
        public void onPrimaryFailed(PlanError reason, Throwable cause) { }
    };

    private final ItineraryGenerator primary;
    private final ItineraryGenerator secondary;
    private final Listener listener;

    public FallbackItineraryGenerator(ItineraryGenerator primary, ItineraryGenerator secondary) {
        this(primary, secondary, NO_OP);
    }

    public FallbackItineraryGenerator(ItineraryGenerator primary, ItineraryGenerator secondary,
                                      Listener listener) {
        this.primary = primary;
        this.secondary = secondary;
        this.listener = listener;
    }

    @Override
    public DraftPlan generate(TripRequest request, List<Place> candidates) throws GenerationException {
        try {
            return primary.generate(request, candidates);
        } catch (CancellationException e) {
            throw e; // người dùng hủy: không dự phòng
        } catch (GenerationException e) {
            listener.onPrimaryFailed(e.getReason(), e);
        } catch (RuntimeException e) {
            listener.onPrimaryFailed(PlanError.UNKNOWN, e);
        }
        if (Thread.currentThread().isInterrupted()) {
            throw new CancellationException("Người dùng đã hủy");
        }
        return secondary.generate(request, candidates);
    }
}
