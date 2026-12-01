package com.roamroots.app.planner.data.generator;

import java.util.List;

/**
 * Đối tượng trung gian để Gson parse JSON thô của AI. KHÔNG đi lên Domain.
 * Trường để public và không đổi tên: Gson đọc bằng reflection (nếu bật ProGuard/R8 phải giữ lớp này).
 */
public class DraftPlanDto {
    public List<DayDto> days;

    public static class DayDto {
        public int dayNumber;
        public List<String> placeIds;
    }
}
