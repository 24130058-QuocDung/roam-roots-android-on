package com.roamroots.app.planner.data.generator;

import com.roamroots.app.catalog.domain.Interest;
import com.roamroots.app.catalog.domain.Place;
import com.roamroots.app.planner.data.llm.LlmSchema;
import com.roamroots.app.planner.domain.model.TravelStyle;
import com.roamroots.app.planner.domain.model.TripRequest;
import com.roamroots.app.planner.domain.policy.TravelPolicy;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * Dựng prompt và schema trả về. Điểm chống "bịa" nằm ở đây: AI chỉ được CHỌN trong danh sách ứng
 * viên lấy từ DB (mỗi dòng có id), không được tự nghĩ địa điểm hay tọa độ.
 *
 * <p>Prompt chỉ chứa dữ liệu có cấu trúc (số ngày, nhãn sở thích, danh sách ứng viên), KHÔNG chứa
 * chữ người dùng tự gõ, nên không có đường để chèn lệnh vào prompt (prompt injection).</p>
 */
public class PromptBuilder {
    // Chính sách: lấy số điểm tối đa mỗi ngày để ghi vào prompt.
    private final TravelPolicy policy;

    // Nhận chính sách.
    public PromptBuilder(TravelPolicy policy) {
        this.policy = policy;
    }

    // Prompt gồm hai phần: (1) yêu cầu và quy tắc bằng chữ; (2) bảng ứng viên, mỗi dòng một địa điểm
    // (id | tên | loại | khu | nhãn | phút tham quan | mức giá). AI chỉ được trả về id nằm trong bảng.
    public String build(TripRequest request, List<Place> candidates) {
        // Bộ nối chuỗi (nhanh hơn dùng dấu + nhiều lần).
        StringBuilder sb = new StringBuilder();
        // Dòng vai trò mở đầu.
        sb.append("Bạn là chuyên gia lập lịch trình du lịch TP.HCM.\n");
        // Thông tin có cấu trúc: số ngày, số người, phong cách, sở thích. Không có chữ người dùng tự gõ
        // nên không thể chèn lệnh vào prompt.
        sb.append("YÊU CẦU: ").append(request.getDays()).append(" ngày, ")
                .append(request.getTravelers()).append(" người, phong cách ")
                .append(styleLabel(request.getStyle())).append(", sở thích: ")
                .append(interestLabels(request)).append(".\n");
        // Năm quy tắc ràng buộc AI: chỉ dùng id có sẵn; mỗi ngày đủ số địa điểm và có chỗ ăn; không
        // lặp; gom theo khu; chỉ trả JSON.
        sb.append("QUY TẮC:\n");
        sb.append("1. CHỈ dùng id trong DANH SÁCH ỨNG VIÊN bên dưới. Tuyệt đối không tự thêm địa điểm.\n");
        sb.append("2. Mỗi ngày từ 3 đến ").append(policy.maxPlacesPerDay)
                .append(" địa điểm, có ít nhất 1 địa điểm ẩm thực (loại food).\n");
        sb.append("3. Không lặp một địa điểm trong toàn chuyến.\n");
        sb.append("4. Gom các địa điểm gần nhau (cùng khu) vào cùng một ngày.\n");
        sb.append("5. Chỉ trả JSON đúng schema, không thêm chữ nào khác.\n");
        // Tiêu đề bảng ứng viên cùng ý nghĩa từng cột.
        sb.append("DANH SÁCH ỨNG VIÊN (id | tên | loại | khu | nhãn | phút tham quan | mức giá):\n");

        // Sao chép rồi sắp theo id để thứ tự luôn cố định (dễ kiểm thử, dễ so sánh log, và AI không bị
        // ảnh hưởng bởi thứ tự ngẫu nhiên).
        List<Place> sorted = new ArrayList<>(candidates);
        Collections.sort(sorted, new Comparator<Place>() {
            @Override
            public int compare(Place a, Place b) {
                return a.getId().compareTo(b.getId()); // thứ tự cố định: dễ test, dễ so sánh log
            }
        });
        // Mỗi địa điểm một dòng, các cột cách nhau bằng dấu " | ".
        for (Place p : sorted) {
            sb.append(p.getId()).append(" | ").append(p.getName()).append(" | ")
                    .append(p.getCategory()).append(" | ").append(p.getZoneId()).append(" | ")
                    .append(joinTags(p)).append(" | ").append(p.getVisitMinutes()).append(" | ")
                    .append(p.getPriceLevel()).append('\n');
        }
        // Chuỗi prompt hoàn chỉnh gửi cho AI.
        return sb.toString();
    }

    /** Schema: {"days":[{"dayNumber":int,"placeIds":[string]}]}. */
    // Cấu trúc JSON buộc AI tuân theo: {"days":[{"dayNumber":số,"placeIds":[chuỗi]}]}. Dùng
    // LinkedHashMap để thứ tự thuộc tính ổn định.
    public LlmSchema responseSchema() {
        // Mỗi ngày gồm số thứ tự và danh sách mã địa điểm.
        LinkedHashMap<String, LlmSchema> day = new LinkedHashMap<>();
        day.put("dayNumber", LlmSchema.integer());
        day.put("placeIds", LlmSchema.array(LlmSchema.string()));
        // Gốc: mảng các ngày.
        LinkedHashMap<String, LlmSchema> root = new LinkedHashMap<>();
        root.put("days", LlmSchema.array(LlmSchema.object(day)));
        return LlmSchema.object(root);
    }

    /**
     * Danh sách nhãn sở thích, sắp theo chữ cái cho ổn định; không chọn sở thích nào thì ghi "không
     * giới hạn".
     */
    private static String interestLabels(TripRequest request) {
        if (request.getInterests().isEmpty()) {
            return "không giới hạn";
        }
        List<String> labels = new ArrayList<>();
        for (Interest i : request.getInterests()) {
            labels.add(i.getLabel());
        }
        Collections.sort(labels);
        return join(labels);
    }

    /** Nối các thẻ của địa điểm (đã sắp theo chữ cái). */
    private static String joinTags(Place p) {
        List<String> tags = new ArrayList<>(p.getTags());
        Collections.sort(tags);
        return join(tags);
    }

    /** Nối danh sách thành chuỗi cách nhau ", ". */
    private static String join(List<String> items) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(items.get(i));
        }
        return sb.toString();
    }

    /** Phong cách -> nhãn tiếng Việt cho prompt; giá trị lạ rơi về "cân bằng". */
    private static String styleLabel(TravelStyle style) {
        switch (style) {
            case TIET_KIEM: return "tiết kiệm";
            case AM_THUC: return "ẩm thực";
            case NGHI_DUONG: return "nghỉ dưỡng";
            case CAN_BANG:
            default: return "cân bằng";
        }
    }
}
