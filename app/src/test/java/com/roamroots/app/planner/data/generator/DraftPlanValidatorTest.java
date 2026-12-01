package com.roamroots.app.planner.data.generator;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import com.roamroots.app.catalog.domain.Categories;
import com.roamroots.app.catalog.domain.Place;
import com.roamroots.app.planner.domain.model.DraftPlan;
import com.roamroots.app.planner.domain.model.GenerationException;
import com.roamroots.app.planner.domain.model.PlanError;
import com.roamroots.app.planner.domain.policy.TravelPolicy;
import com.roamroots.app.testutil.TestData;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class DraftPlanValidatorTest {
    private final TravelPolicy policy = TravelPolicy.defaults();
    private final DraftPlanValidator validator = new DraftPlanValidator(policy);

    private static DraftPlanDto.DayDto day(int number, String... ids) {
        DraftPlanDto.DayDto d = new DraftPlanDto.DayDto();
        d.dayNumber = number;
        d.placeIds = new ArrayList<>(Arrays.asList(ids));
        return d;
    }

    private static DraftPlanDto plan(DraftPlanDto.DayDto... days) {
        DraftPlanDto dto = new DraftPlanDto();
        dto.days = new ArrayList<>(Arrays.asList(days));
        return dto;
    }

    private static List<Place> candidates() {
        List<Place> list = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            list.add(TestData.place("p" + i, Categories.HERITAGE, "z", 10.77 + i * 0.001, 106.69));
        }
        return list;
    }

    private void assertInvalid(DraftPlanDto dto, int days) {
        try {
            validator.validate(dto, candidates(), TestData.request(days));
            fail("phải ném INVALID_RESPONSE");
        } catch (GenerationException e) {
            assertEquals(PlanError.INVALID_RESPONSE, e.getReason());
        }
    }

    @Test
    public void validPlanIsAccepted() throws Exception {
        DraftPlan p = validator.validate(plan(day(1, "p0", "p1", "p2"), day(2, "p3", "p4", "p5")),
                candidates(), TestData.request(2));
        assertEquals(2, p.getDays().size());
    }

    @Test
    public void dayNumbersMustBeConsecutiveFromOne() {
        assertInvalid(plan(day(1, "p0", "p1", "p2"), day(3, "p3", "p4", "p5")), 2);
        assertInvalid(plan(day(2, "p0", "p1", "p2"), day(3, "p3", "p4", "p5")), 2);
        assertInvalid(plan(day(1, "p0", "p1", "p2"), day(1, "p3", "p4", "p5")), 2);
    }

    @Test
    public void placesCutFromAnOverlongDayStayAvailableForLaterDays() throws Exception {
        // Ngày 1 có 8 điểm, tối đa 6: p6 và p7 bị cắt khỏi ngày 1 nhưng vẫn được dùng ở ngày 2.
        DraftPlan p = validator.validate(plan(
                day(1, "p0", "p1", "p2", "p3", "p4", "p5", "p6", "p7"), day(2, "p6", "p7", "p8")),
                candidates(), TestData.request(2));
        assertEquals(policy.maxPlacesPerDay, p.getDays().get(0).size());
        assertEquals(3, p.getDays().get(1).size());
    }

    @Test
    public void dayThatSpansTheWholeCityIsRejected() {
        List<Place> far = candidates();
        far.add(TestData.place("far", Categories.HERITAGE, "z", 11.20, 106.69)); // cách khoảng 47 km
        DraftPlanDto dto = plan(day(1, "p0", "p1", "far"));
        try {
            validator.validate(dto, far, TestData.request(1));
            fail("phải ném INVALID_RESPONSE");
        } catch (GenerationException e) {
            assertEquals(PlanError.INVALID_RESPONSE, e.getReason());
        }
    }
}
