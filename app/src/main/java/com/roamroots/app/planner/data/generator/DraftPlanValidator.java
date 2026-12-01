package com.roamroots.app.planner.data.generator;

import com.roamroots.app.catalog.domain.Place;
import com.roamroots.app.planner.domain.model.DraftPlan;
import com.roamroots.app.planner.domain.model.GenerationException;
import com.roamroots.app.planner.domain.model.PlanError;
import com.roamroots.app.planner.domain.model.PlanSource;
import com.roamroots.app.planner.domain.model.TripRequest;
import com.roamroots.app.planner.domain.policy.TravelPolicy;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Kiểm chứng đầu ra của AI: KHÔNG tin AI. Mọi id không có trong tập ứng viên bị loại, nên dù AI
 * "bịa" thì không địa điểm lạ nào lọt vào lịch trình.
 *
 * <p>Quy tắc: loại id lạ (tra bằng bảng băm), loại trùng giữa các ngày (giữ lần đầu), cắt ngày vượt
 * số điểm tối đa; số ngày phải đúng yêu cầu và dayNumber liên tục từ 1, mỗi ngày không trải rộng quá
 * {@code maxDaySpanMeters}, mỗi ngày còn ít nhất một điểm, và tổng số điểm hợp lệ
 * phải đạt tối thiểu {@code minAiCoverage} số điểm mục tiêu. Không đạt thì ném INVALID_RESPONSE để
 * Fallback chuyển sang thuật toán nội bộ.</p>
 */
public class DraftPlanValidator {
    private final TravelPolicy policy;

    public DraftPlanValidator(TravelPolicy policy) {
        this.policy = policy;
    }

    public DraftPlan validate(DraftPlanDto dto, List<Place> candidates, TripRequest request)
            throws GenerationException {
        Map<String, Place> byId = new HashMap<>();
        for (Place p : candidates) {
            byId.put(p.getId(), p);
        }

        List<DraftPlanDto.DayDto> dtoDays = new ArrayList<>(dto.days);
        Collections.sort(dtoDays, new Comparator<DraftPlanDto.DayDto>() {
            @Override
            public int compare(DraftPlanDto.DayDto a, DraftPlanDto.DayDto b) {
                return Integer.compare(a.dayNumber, b.dayNumber);
            }
        });
        if (dtoDays.size() != request.getDays()) {
            throw new GenerationException(PlanError.INVALID_RESPONSE);
        }
        for (int i = 0; i < dtoDays.size(); i++) {
            if (dtoDays.get(i).dayNumber != i + 1) {   // phải là 1, 2, 3... liên tục, không trùng, không thiếu
                throw new GenerationException(PlanError.INVALID_RESPONSE);
            }
        }

        Set<String> seen = new HashSet<>();
        List<List<Place>> days = new ArrayList<>();
        int total = 0;
        for (DraftPlanDto.DayDto day : dtoDays) {
            List<Place> cleaned = new ArrayList<>();
            if (day.placeIds != null) {
                for (String id : day.placeIds) {
                    Place p = id == null ? null : byId.get(id);
                    if (p == null) {
                        continue;                      // id lạ (AI bịa hoặc sai chính tả)
                    }
                    if (seen.contains(id)) {
                        continue;                      // trùng với ngày trước hoặc trong ngày
                    }
                    if (cleaned.size() >= policy.maxPlacesPerDay) {
                        break;                         // cắt ngày quá dài; điểm bị cắt KHÔNG bị đánh dấu đã dùng
                    }
                    seen.add(id);
                    cleaned.add(p);
                }
            }
            if (cleaned.isEmpty() || spanMeters(cleaned) > policy.maxDaySpanMeters) {
                // Rỗng, hoặc AI xếp xuyên thành phố trong một ngày: bỏ bản AI để dùng thuật toán nội bộ.
                throw new GenerationException(PlanError.INVALID_RESPONSE);
            }
            total += cleaned.size();
            days.add(cleaned);
        }

        int target = Math.min(request.getDays() * policy.targetPlacesPerDay, candidates.size());
        if (total < Math.ceil(policy.minAiCoverage * target)) {
            throw new GenerationException(PlanError.INVALID_RESPONSE);
        }
        return new DraftPlan(days, PlanSource.AI);
    }

    /** Khoảng cách lớn nhất giữa hai điểm bất kỳ trong ngày (đường chim bay, mét). */
    static double spanMeters(List<Place> day) {
        double max = 0;
        for (int i = 0; i < day.size(); i++) {
            for (int j = i + 1; j < day.size(); j++) {
                max = Math.max(max, haversine(day.get(i), day.get(j)));
            }
        }
        return max;
    }

    private static double haversine(Place a, Place b) {
        double r = 6_371_000.0;
        double dLat = Math.toRadians(b.getLatitude() - a.getLatitude());
        double dLng = Math.toRadians(b.getLongitude() - a.getLongitude());
        double h = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(a.getLatitude())) * Math.cos(Math.toRadians(b.getLatitude()))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 2 * r * Math.asin(Math.sqrt(h));
    }
}
