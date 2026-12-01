package com.roamroots.app.planner.domain.validation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.roamroots.app.catalog.domain.Interest;
import com.roamroots.app.planner.domain.model.FormInput;
import com.roamroots.app.planner.domain.model.TravelStyle;
import com.roamroots.app.planner.domain.policy.BudgetPolicy;
import com.roamroots.app.planner.domain.policy.TravelPolicy;

import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Collections;

public class TripRequestValidatorTest {
    private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");
    // "Hôm nay" cố định: 03/11/2026, giữa trưa giờ Việt Nam.
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-03T05:00:00Z"), VN);
    private final TripRequestValidator validator = new TripRequestValidator(
            TravelPolicy.defaults(), BudgetPolicy.defaults(), clock);

    private static long utcMillis(int y, int m, int d) {
        return LocalDate.of(y, m, d).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
    }

    private FormInput form(Long start, Long end, int travelers, long budget) {
        return new FormInput(Collections.<String>emptyList(), start, end, travelers, budget,
                Collections.<Interest>emptySet(), TravelStyle.CAN_BANG, true);
    }

    @Test
    public void validForm_convertsUtcMillisToTheSameCalendarDay() {
        ValidationResult r = validator.validate(
                form(utcMillis(2026, 11, 10), utcMillis(2026, 11, 12), 2, 6_000_000L));
        assertTrue(r.isValid());
        assertEquals(LocalDate.of(2026, 11, 10), r.getRequest().getStartDate());
        assertEquals(3, r.getRequest().getDays());
        assertEquals(2, r.getRequest().getNights());
    }

    @Test
    public void emptyZonesMeansWholeCityAndIsValid() {
        assertTrue(validator.validate(
                form(utcMillis(2026, 11, 10), utcMillis(2026, 11, 10), 1, 1_000_000L)).isValid());
    }

    @Test
    public void todayIsAllowedButYesterdayIsNot() {
        assertTrue(validator.validate(
                form(utcMillis(2026, 11, 3), utcMillis(2026, 11, 3), 1, 1_000_000L)).isValid());
        ValidationResult r = validator.validate(
                form(utcMillis(2026, 11, 2), utcMillis(2026, 11, 3), 1, 1_000_000L));
        assertEquals(ValidationCode.DATE_IN_PAST, r.getFieldErrors().get(FormField.DATES));
    }

    @Test
    public void endBeforeStartIsRejected() {
        ValidationResult r = validator.validate(
                form(utcMillis(2026, 11, 12), utcMillis(2026, 11, 10), 1, 1_000_000L));
        assertEquals(ValidationCode.DATE_ORDER, r.getFieldErrors().get(FormField.DATES));
    }

    @Test
    public void tripLongerThanMaxDaysIsRejected() {
        ValidationResult ok = validator.validate(
                form(utcMillis(2026, 11, 10), utcMillis(2026, 11, 16), 1, 1_000_000L)); // 7 ngày
        assertTrue(ok.isValid());
        ValidationResult bad = validator.validate(
                form(utcMillis(2026, 11, 10), utcMillis(2026, 11, 17), 1, 1_000_000L)); // 8 ngày
        assertEquals(ValidationCode.TOO_MANY_DAYS, bad.getFieldErrors().get(FormField.DATES));
    }

    @Test
    public void missingDatesAreRequired() {
        ValidationResult r = validator.validate(form(null, null, 1, 1_000_000L));
        assertEquals(ValidationCode.REQUIRED, r.getFieldErrors().get(FormField.DATES));
    }

    @Test
    public void travelersAndBudgetRanges() {
        long s = utcMillis(2026, 11, 10);
        assertEquals(ValidationCode.REQUIRED,
                validator.validate(form(s, s, 0, 1_000_000L)).getFieldErrors().get(FormField.TRAVELERS));
        assertEquals(ValidationCode.OUT_OF_RANGE,
                validator.validate(form(s, s, 21, 1_000_000L)).getFieldErrors().get(FormField.TRAVELERS));
        assertTrue(validator.validate(form(s, s, 20, 1_000_000L)).isValid());
        assertEquals(ValidationCode.REQUIRED,
                validator.validate(form(s, s, 2, 0)).getFieldErrors().get(FormField.BUDGET));
    }

    @Test
    public void lowBudgetIsOnlyASoftWarning() {
        long s = utcMillis(2026, 11, 10);
        ValidationResult r = validator.validate(form(s, utcMillis(2026, 11, 12), 2, 300_000L));
        assertTrue(r.isValid());
        assertEquals(1, r.getSoftWarnings().size());
        assertEquals(SoftWarning.BUDGET_LOW, r.getSoftWarnings().get(0));
        assertNotNull(r.getRequest());
    }

    @Test
    public void enoughBudgetHasNoWarning() {
        long s = utcMillis(2026, 11, 10);
        ValidationResult r = validator.validate(form(s, s, 1, 2_000_000L));
        assertFalse(r.getSoftWarnings().contains(SoftWarning.BUDGET_LOW));
    }
}
