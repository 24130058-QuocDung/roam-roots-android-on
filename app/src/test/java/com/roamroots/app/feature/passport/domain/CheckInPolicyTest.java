package com.roamroots.app.feature.passport.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.roamroots.app.core.time.TimeSource;
import com.roamroots.app.feature.passport.domain.model.IgnoreReason;

import org.junit.Test;

public class CheckInPolicyTest {
    private final TimeSource clock = () -> TestData.NOW_MS;
    private final CheckInPolicy policy = new CheckInPolicy(clock);

    @Test public void validSampleHasNoIgnoreReason() {
        assertNull(policy.ignoreReason(TestData.sample(20f, false, TestData.NOW_MS)));
        assertTrue(policy.isSampleValid(TestData.sample(20f, false, TestData.NOW_MS)));
    }

    @Test public void mockLocationIsIgnored() {
        assertEquals(IgnoreReason.MOCK_LOCATION, policy.ignoreReason(TestData.sample(20f, true, TestData.NOW_MS)));
    }

    @Test public void poorOrMissingAccuracyIsIgnored() {
        assertEquals(IgnoreReason.LOW_ACCURACY, policy.ignoreReason(TestData.sample(150f, false, TestData.NOW_MS)));
        assertEquals(IgnoreReason.LOW_ACCURACY, policy.ignoreReason(TestData.sample(0f, false, TestData.NOW_MS)));
        assertEquals(IgnoreReason.LOW_ACCURACY,
                policy.ignoreReason(TestData.sample(Float.MAX_VALUE, false, TestData.NOW_MS)));
    }

    @Test public void accuracyExactlyAtLimitIsAccepted() {
        assertNull(policy.ignoreReason(TestData.sample(CheckInPolicy.MAX_ACCURACY_METERS, false, TestData.NOW_MS)));
    }

    @Test public void staleSampleIsIgnored() {
        long old = TestData.NOW_MS - CheckInPolicy.MAX_SAMPLE_AGE_MS - 1;
        assertEquals(IgnoreReason.STALE, policy.ignoreReason(TestData.sample(20f, false, old)));
    }

    @Test public void sampleExactlyAtMaxAgeIsAccepted() {
        long edge = TestData.NOW_MS - CheckInPolicy.MAX_SAMPLE_AGE_MS;
        assertNull(policy.ignoreReason(TestData.sample(20f, false, edge)));
    }

    @Test public void mockIsCheckedBeforeAccuracy() {
        assertEquals(IgnoreReason.MOCK_LOCATION, policy.ignoreReason(TestData.sample(500f, true, 0L)));
    }

    @Test public void radiusBoundary() {
        assertTrue(policy.isWithinRadius(200.0));
        assertFalse(policy.isWithinRadius(200.1));
        assertTrue(policy.isWithinRadius(0.0));
    }

    @Test public void distanceToPlace() {
        double d = policy.distanceMeters(TestData.sampleNorth(100), TestData.place("a", TestData.BASE_LAT, TestData.BASE_LNG));
        assertEquals(100.0, d, 1.0);
    }
}
