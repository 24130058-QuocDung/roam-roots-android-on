package com.roamroots.app.planner.domain.usecase;

import com.roamroots.app.catalog.domain.Place;
import com.roamroots.app.catalog.domain.PlaceRepository;
import com.roamroots.app.planner.domain.generator.ItineraryGenerator;
import com.roamroots.app.planner.domain.model.DailySchedule;
import com.roamroots.app.planner.domain.model.DraftPlan;
import com.roamroots.app.planner.domain.model.GenerationException;
import com.roamroots.app.planner.domain.model.Itinerary;
import com.roamroots.app.planner.domain.model.PlanError;
import com.roamroots.app.planner.domain.model.PlanOutcome;
import com.roamroots.app.planner.domain.model.PlanSource;
import com.roamroots.app.planner.domain.model.ScheduleItem;
import com.roamroots.app.planner.domain.model.TripRequest;
import com.roamroots.app.planner.domain.policy.TravelPolicy;
import com.roamroots.app.planner.domain.route.RouteOptimizer;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CancellationException;
import java.util.function.Supplier;

/**
 * Điều phối nghiệp vụ tạo lịch trình: ứng viên từ DB, chọn địa điểm bằng generator, sắp tuyến, lập
 * Itinerary. KHÔNG LƯU: kết quả là danh sách phương án NHÁP để người dùng xem và chọn; chỉ phương
 * án được chọn mới được ghi vào DB (xem ResultViewModel).
 *
 * <p>Phương án chính do {@code generator} (AI, dự phòng bằng thuật toán) tạo. Các phương án thay thế
 * do {@code alternatives} tạo (thuật toán nội bộ với nhịp độ khác, chạy tức thì, không tốn thêm hạn
 * mức AI). Phương án trùng địa điểm với phương án đã có bị bỏ; lỗi ở phương án thay thế chỉ làm mất
 * phương án đó, không làm hỏng cả lượt.</p>
 *
 * <p>CHẠY Ở LUỒNG NỀN. Kiểm tra cờ ngắt giữa các bước để hủy ({@code Future.cancel(true)}) có hiệu lực
 * sớm.</p>
 */
public class PlanTripUseCase {
    /** Số phương án tối đa trả về. */
    public static final int MAX_OPTIONS = 3;

    /** Một cách tạo phương án thay thế: nhãn hiển thị (ví dụ "Thong thả") và bộ sinh dùng để tạo. */
    public static final class Alternative {
        final String label;
        final ItineraryGenerator generator;

        public Alternative(String label, ItineraryGenerator generator) {
            this.label = label;
            this.generator = generator;
        }
    }

    // Lấy danh sách ứng viên từ DB.
    private final PlaceRepository placeRepository;
    // Bộ sinh phương án chính (AI hoặc thuật toán).
    private final ItineraryGenerator generator;
    // Nhãn của phương án chính, ví dụ "Vừa phải".
    private final String mainLabel;
    // Các cách tạo phương án thay thế; rỗng thì chỉ có một phương án.
    private final List<Alternative> alternatives;
    // Sắp thứ tự đi, tính đoạn đường và giờ.
    private final RouteOptimizer routeOptimizer;
    // Tham số chính sách.
    private final TravelPolicy policy;
    // Tên thành phố dùng làm tiêu đề ("TP.HCM · 3 ngày").
    private final String cityLabel;
    // Đồng hồ; tách ra để test đặt được thời gian cố định.
    private final Clock clock;
    // Nguồn tạo mã lịch trình; test thay bằng mã cố định.
    private final Supplier<String> idSupplier;

    /** Hàm dựng đầy đủ. */
    public PlanTripUseCase(PlaceRepository placeRepository, ItineraryGenerator generator,
                           String mainLabel, List<Alternative> alternatives,
                           RouteOptimizer routeOptimizer, TravelPolicy policy, String cityLabel,
                           Clock clock, Supplier<String> idSupplier) {
        this.placeRepository = placeRepository;
        this.generator = generator;
        this.mainLabel = mainLabel;
        this.alternatives = Collections.unmodifiableList(new ArrayList<>(alternatives));
        this.routeOptimizer = routeOptimizer;
        this.policy = policy;
        this.cityLabel = cityLabel;
        this.clock = clock;
        this.idSupplier = idSupplier;
    }

    /** Hàm dựng thông thường: mã lịch trình là UUID ngẫu nhiên. */
    public PlanTripUseCase(PlaceRepository placeRepository, ItineraryGenerator generator,
                           String mainLabel, List<Alternative> alternatives,
                           RouteOptimizer routeOptimizer, TravelPolicy policy, String cityLabel,
                           Clock clock) {
        this(placeRepository, generator, mainLabel, alternatives, routeOptimizer, policy, cityLabel,
                clock, new Supplier<String>() {
                    @Override
                    public String get() {
                        return UUID.randomUUID().toString();
                    }
                });
    }

    /** Chỉ một phương án (không có phương án thay thế); tiêu đề không kèm nhãn. */
    public PlanTripUseCase(PlaceRepository placeRepository, ItineraryGenerator generator,
                           RouteOptimizer routeOptimizer, TravelPolicy policy, String cityLabel,
                           Clock clock, Supplier<String> idSupplier) {
        this(placeRepository, generator, null, Collections.<Alternative>emptyList(), routeOptimizer,
                policy, cityLabel, clock, idSupplier);
    }

    /** @throws CancellationException nếu luồng bị ngắt (người dùng bấm Hủy) */
    // Quy trình: kiểm tra hủy -> lấy ứng viên -> không đủ thì dừng sớm -> phương án chính ->
    // phương án thay thế -> trả danh sách nháp. Lỗi nghiệp vụ được đổi thành PlanOutcome.error.
    public PlanOutcome execute(TripRequest request) {
        try {
            throwIfCancelled();
            List<Place> candidates = placeRepository.getCandidates(
                    request.getZoneIds(), request.getInterests());

            // Không đủ ứng viên cho số ngày: dừng ngay, tiết kiệm một lần gọi AI tốn thời gian và hạn mức.
            if (candidates.size() < request.getDays() * policy.minCandidatesPerDay) {
                return PlanOutcome.error(PlanError.NOT_ENOUGH_PLACES);
            }

            List<Itinerary> options = new ArrayList<>();
            Set<String> seen = new HashSet<>();

            // Phương án chính: lỗi ở đây là lỗi của cả lượt (ném GenerationException ra ngoài).
            throwIfCancelled();
            DraftPlan mainDraft = generator.generate(request, candidates);
            String label = mainLabel != null ? mainLabel : (mainDraft.getSource() == PlanSource.AI ? "AI Gemini" : "Thuật toán");
            Itinerary main = build(request, mainDraft, label);
            seen.add(signature(main));
            options.add(main);

            // Phương án thay thế: lỗi hay trùng thì bỏ qua, không ảnh hưởng phương án đã có.
            for (Alternative alt : alternatives) {
                if (options.size() >= MAX_OPTIONS) {
                    break;
                }
                throwIfCancelled();
                try {
                    Itinerary option = build(request, alt.generator.generate(request, candidates), alt.label);
                    if (seen.add(signature(option))) {
                        options.add(option);
                    }
                } catch (GenerationException ignored) {
                    // phương án thay thế không tạo được: bỏ qua
                }
            }
            return PlanOutcome.success(options);
        } catch (GenerationException e) {
            return PlanOutcome.error(e.getReason());
        }
    }


    // Sắp tuyến rồi ghép thành một lịch trình nháp.
    private Itinerary build(TripRequest request, DraftPlan draft, String label) {
        throwIfCancelled();
        List<DailySchedule> days = routeOptimizer.optimize(draft);
        return assembleItinerary(request, days, draft.getSource(), label);
    }

    /**
     * Ghép yêu cầu, các ngày đã lập lịch và nguồn thành một Itinerary mới. Tiêu đề dạng "Thành phố ·
     * N ngày", có nhãn thì thêm " · nhãn" để người dùng phân biệt các phương án (và biết mình đã chọn
     * phương án nào khi xem lại trong Lịch sử).
     */
    Itinerary assembleItinerary(TripRequest request, List<DailySchedule> days, PlanSource source,
                                String label) {
        String title = String.format("%s · %d ngày", cityLabel, request.getDays());
        if (label != null && !alternatives.isEmpty()) {
            title = title + " · " + label;
        }
        return new Itinerary(idSupplier.get(), title, request.getZoneIds(), request.getStartDate(),
                request.getEndDate(), request.getTravelers(), request.getTotalBudget(),
                request.hasLodging(), request.getStyle(), source, clock.millis(), days);
    }

    // Chữ ký = các địa điểm theo từng ngày; hai phương án cùng chữ ký coi là trùng nhau.
    private static String signature(Itinerary it) {
        StringBuilder sb = new StringBuilder();
        for (DailySchedule d : it.getDays()) {
            List<String> ids = new ArrayList<>();
            for (ScheduleItem item : d.getItems()) {
                ids.add(item.getPlace().getId());
            }
            Collections.sort(ids);
            sb.append(ids).append('|');
        }
        return sb.toString();
    }

    /**
     * Nếu luồng đã bị ngắt (người dùng bấm Hủy) thì ném CancellationException để dừng sớm, không chạy
     * tiếp rồi mới bỏ kết quả.
     */
    private static void throwIfCancelled() {
        if (Thread.currentThread().isInterrupted()) {
            throw new CancellationException("Người dùng đã hủy");
        }
    }
}
