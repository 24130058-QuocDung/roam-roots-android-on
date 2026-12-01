package com.roamroots.app.planner.data.generator;

import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;
import com.roamroots.app.planner.data.llm.JsonText;
import com.roamroots.app.planner.domain.model.GenerationException;
import com.roamroots.app.planner.domain.model.PlanError;

/** Parse JSON thô của AI thành {@link DraftPlanDto}. Sai cấu trúc thì lỗi INVALID_RESPONSE. */
// Bước nằm giữa "nhận chữ từ AI" và "kiểm tra nội dung": biến chuỗi JSON thành đối tượng DraftPlanDto.
// Chỉ kiểm cấu trúc, việc địa điểm có thật hay không do bước sau.
public class DraftPlanParser {
    // Bộ đọc JSON.
    private final Gson gson;

    public DraftPlanParser(Gson gson) {
        this.gson = gson;
    }

    /**
     * @param raw chuỗi AI trả về, có thể kèm rào markdown ```json
     * @return bản nháp đã đọc
     * @throws GenerationException khi rỗng, sai cú pháp JSON hoặc không có ngày nào (lỗi
     * INVALID_RESPONSE)
     */
    public DraftPlanDto parse(String raw) throws GenerationException {
        // AI hay bọc JSON trong ``` nên phải bóc ra.
        String json = JsonText.stripCodeFences(raw);
        // Rỗng: câu trả lời vô dụng.
        if (json.isEmpty()) {
            throw new GenerationException(PlanError.INVALID_RESPONSE);
        }
        // Kết quả sẽ trả về.
        DraftPlanDto dto;
        try {
            // Gson đọc JSON thành đối tượng.
            dto = gson.fromJson(json, DraftPlanDto.class);
        // Sai cú pháp: đổi thành lỗi của app kèm nguyên nhân gốc.
        } catch (JsonSyntaxException e) {
            throw new GenerationException(PlanError.INVALID_RESPONSE, e);
        }
        // Đọc được nhưng thiếu danh sách ngày hoặc ngày rỗng thì cũng vô dụng; fromJson trả null khi
        // chuỗi chỉ có "null".
        if (dto == null || dto.days == null || dto.days.isEmpty()) {
            throw new GenerationException(PlanError.INVALID_RESPONSE);
        }
        // Cấu trúc hợp lệ, chuyển sang bước kiểm tra nội dung.
        return dto;
    }
}
