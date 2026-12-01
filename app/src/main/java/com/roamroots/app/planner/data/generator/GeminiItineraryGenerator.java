package com.roamroots.app.planner.data.generator;

import com.roamroots.app.catalog.domain.Place;
import com.roamroots.app.planner.data.llm.LlmClient;
import com.roamroots.app.planner.domain.generator.ItineraryGenerator;
import com.roamroots.app.planner.domain.generator.PlaceScorer;
import com.roamroots.app.planner.domain.model.DraftPlan;
import com.roamroots.app.planner.domain.model.GenerationException;
import com.roamroots.app.planner.domain.model.TripRequest;
import com.roamroots.app.planner.domain.policy.TravelPolicy;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Bộ sinh lịch dùng mô hình ngôn ngữ: AI CHỌN và chia ngày trong danh sách ứng viên có thật,
 * rồi đầu ra bị kiểm chứng nghiêm ngặt. Dù tên là "Gemini", lớp này chỉ phụ thuộc interface
 * {@link LlmClient}, nên đổi sang nhà cung cấp khác chỉ cần cung cấp client khác.
 *
 * <p>Khi danh mục lớn (hàng trăm địa điểm), chỉ gửi {@code maxPromptCandidates} điểm tốt nhất để
 * prompt ngắn và rẻ; việc kiểm chứng cũng chỉ chấp nhận đúng tập đã gửi.</p>
 */
public class GeminiItineraryGenerator implements ItineraryGenerator {
    // Client gọi AI.
    private final LlmClient client;
    // Dựng prompt và schema.
    private final PromptBuilder promptBuilder;
    // Đọc JSON thô thành DTO.
    private final DraftPlanParser parser;
    // Kiểm chứng đầu ra: chỉ nhận địa điểm có thật trong tập đã gửi.
    private final DraftPlanValidator validator;
    // Chấm điểm để cắt bớt ứng viên khi quá nhiều.
    private final PlaceScorer scorer;
    // Chính sách (số ứng viên tối đa trong prompt...).
    private final TravelPolicy policy;

    // Nhận các thành phần.
    public GeminiItineraryGenerator(LlmClient client, PromptBuilder promptBuilder,
                                    DraftPlanParser parser, DraftPlanValidator validator,
                                    PlaceScorer scorer, TravelPolicy policy) {
        this.client = client;
        this.promptBuilder = promptBuilder;
        this.parser = parser;
        this.validator = validator;
        this.scorer = scorer;
        this.policy = policy;
    }

    // Quy trình 5 bước: cắt bớt ứng viên -> dựng prompt -> gọi AI -> đọc JSON -> kiểm chứng (loại địa
    // điểm bịa, trùng, thiếu). Lỗi ở bất kỳ bước nào ném GenerationException để bộ dự phòng tiếp quản.
    @Override
    public DraftPlan generate(TripRequest request, List<Place> candidates) throws GenerationException {
        // Tập ứng viên thực sự gửi cho AI; kiểm chứng cũng chỉ chấp nhận trong tập này.
        List<Place> sent = trimForPrompt(candidates, request);
        // Chuỗi prompt.
        String prompt = promptBuilder.build(request, sent);
        // Gọi AI, nhận chuỗi JSON thô (có thể kèm rào markdown).
        String raw = client.generateJson(prompt, promptBuilder.responseSchema());
        // Đọc thành đối tượng; sai cấu trúc thì ném lỗi.
        DraftPlanDto dto = parser.parse(raw);
        // Kiểm chứng nghiêm ngặt rồi đổi thành bản nháp.
        return validator.validate(dto, sent, request);
    }

    /** Giữ các điểm điểm cao nhất, và bổ sung điểm ẩm thực cho đủ mỗi ngày một điểm. */
    // Ít ứng viên thì giữ nguyên. Nhiều thì chỉ giữ các điểm tốt nhất theo điểm số (prompt ngắn, rẻ,
    // nhanh), rồi bổ sung điểm ẩm thực cho đủ ít nhất một điểm mỗi ngày.
    List<Place> trimForPrompt(List<Place> candidates, TripRequest request) {
        // Chưa vượt giới hạn: không cần cắt.
        if (candidates.size() <= policy.maxPromptCandidates) {
            return candidates;
        }
        // Xếp theo điểm số.
        List<Place> ranked = scorer.rank(candidates, request);
        // Tập điểm giữ lại; LinkedHashSet giữ thứ tự và loại trùng khi bổ sung.
        Set<Place> kept = new LinkedHashSet<>(ranked.subList(0, policy.maxPromptCandidates));
        // Số điểm ẩm thực đã có trong tập giữ lại.
        int foods = 0;
        // Đếm điểm ẩm thực đang có.
        for (Place p : kept) {
            if (p.isFood()) {
                foods++;
            }
        }
        // Bổ sung điểm ẩm thực điểm cao nhất còn lại cho tới khi đủ số ngày.
        for (Place p : ranked) {
            if (foods >= request.getDays()) {
                break;
            }
            // add trả true nếu điểm chưa có trong tập.
            if (p.isFood() && kept.add(p)) {
                foods++;
            }
        }
        return new ArrayList<>(kept);
    }
}
