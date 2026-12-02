package com.roamroots.app.feature.passport.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.roamroots.app.feature.passport.domain.model.StampStats;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class BadgePolicyTest {
    private final BadgePolicy policy = new BadgePolicy(new BadgeCatalog());

    private static StampStats stats(int total, int totalStampable, String[] zones, int[] zoneCounts,
                                    String[] cats, int[] catCounts) {
        Map<String, Integer> byZone = new HashMap<>();
        for (int i = 0; i < zones.length; i++) byZone.put(zones[i], zoneCounts[i]);
        Map<String, Integer> byCat = new HashMap<>();
        for (int i = 0; i < cats.length; i++) byCat.put(cats[i], catCounts[i]);
        return new StampStats(total, byZone, byCat, totalStampable);
    }

    private static final List<String> NONE = Collections.emptyList();

    @Test public void noStampsUnlocksNothing() {
        assertTrue(policy.evaluate(stats(0, 9, new String[0], new int[0], new String[0], new int[0]), NONE).isEmpty());
    }

    @Test public void firstStampUnlocksFirstStampBadge() {
        List<String> keys = policy.evaluate(stats(1, 9, new String[]{"trung-tam"}, new int[]{1},
                new String[]{"heritage"}, new int[]{1}), NONE);
        assertEquals(Arrays.asList("first-stamp"), keys);
    }

    @Test public void zoneBadgeNeedsThreshold() {
        List<String> two = policy.evaluate(stats(2, 9, new String[]{"trung-tam"}, new int[]{2},
                new String[]{"market"}, new int[]{2}), Arrays.asList("first-stamp"));
        assertFalse(two.contains("trung-tam-3"));
        List<String> three = policy.evaluate(stats(3, 9, new String[]{"trung-tam"}, new int[]{3},
                new String[]{"market"}, new int[]{3}), Arrays.asList("first-stamp"));
        assertTrue(three.contains("trung-tam-3"));
    }

    @Test public void categoryBadge() {
        List<String> keys = policy.evaluate(stats(3, 9, new String[]{"trung-tam"}, new int[]{3},
                new String[]{"heritage"}, new int[]{3}), Arrays.asList("first-stamp", "trung-tam-3"));
        assertEquals(Arrays.asList("heritage-3"), keys);
    }

    @Test public void alreadyUnlockedBadgesAreNeverReturnedAgain() {
        List<String> keys = policy.evaluate(stats(3, 9, new String[]{"trung-tam"}, new int[]{3},
                new String[]{"heritage"}, new int[]{3}),
                Arrays.asList("first-stamp", "trung-tam-3", "heritage-3"));
        assertTrue(keys.isEmpty());
    }

    @Test public void oneStampCanUnlockSeveralBadges() {
        List<String> keys = policy.evaluate(stats(3, 9, new String[]{"trung-tam"}, new int[]{3},
                new String[]{"heritage"}, new int[]{3}), NONE);
        assertEquals(Arrays.asList("first-stamp", "trung-tam-3", "heritage-3"), keys);
    }

    @Test public void allStampsNeedsEveryStampableAndMoreThanZero() {
        List<String> incomplete = policy.evaluate(stats(8, 9, new String[]{"trung-tam"}, new int[]{8},
                new String[]{"heritage"}, new int[]{8}), Arrays.asList("first-stamp", "trung-tam-3", "heritage-3"));
        assertFalse(incomplete.contains("all-stamps"));

        List<String> complete = policy.evaluate(stats(9, 9, new String[]{"trung-tam"}, new int[]{9},
                new String[]{"heritage"}, new int[]{9}), Arrays.asList("first-stamp", "trung-tam-3", "heritage-3"));
        assertTrue(complete.contains("all-stamps"));

        List<String> emptyWorld = policy.evaluate(stats(0, 0, new String[0], new int[0], new String[0], new int[0]), NONE);
        assertFalse(emptyWorld.contains("all-stamps"));
    }
    @Test public void stampingNongLamUnlocksItsPlaceBadgeOnly() {
        java.util.Set<String> placeIds = new java.util.HashSet<>(Arrays.asList("dai-hoc-nong-lam-tphcm"));
        StampStats withNongLam = new StampStats(1, Collections.singletonMap("thu-duc", 1),
                Collections.singletonMap("checkin", 1), 9, placeIds);
        assertEquals(Arrays.asList("dai-hoc-nong-lam"),
                policy.evaluate(withNongLam, Arrays.asList("first-stamp")));

        StampStats other = new StampStats(1, Collections.singletonMap("trung-tam", 1),
                Collections.singletonMap("heritage", 1), 9,
                new java.util.HashSet<>(Arrays.asList("cho-ben-thanh")));
        assertFalse(policy.evaluate(other, NONE).contains("dai-hoc-nong-lam"));
    }
}
