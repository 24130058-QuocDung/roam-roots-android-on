package com.roamroots.app.catalog.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.roamroots.app.testutil.TestData;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class CandidatePolicyTest {
    private final CandidatePolicy policy = new CandidatePolicy();

    private static boolean has(List<Place> l, String id) {
        for (Place p : l) {
            if (p.getId().equals(id)) {
                return true;
            }
        }
        return false;
    }

    @Test
    public void excludesStayAndInactive() {
        List<Place> in = new ArrayList<>();
        in.add(TestData.place("hotel", Categories.STAY, "z", 10, 106));
        in.add(Place.builder("closed").category(Categories.HERITAGE).active(false).build());
        in.add(TestData.place("ok", Categories.HERITAGE, "z", 10, 106));
        List<Place> out = policy.select(in, Collections.<Interest>emptySet());
        assertEquals(1, out.size());
        assertTrue(has(out, "ok"));
    }

    @Test
    public void alwaysKeepsFoodEvenWhenNotMatchingInterest() {
        Set<Interest> interests = new HashSet<>();
        interests.add(TestData.interest("history", Categories.HERITAGE));
        List<Place> in = new ArrayList<>();
        in.add(TestData.place("h", Categories.HERITAGE, "z", 10, 106));
        in.add(TestData.place("c", Categories.CHECKIN, "z", 10, 106));
        in.add(TestData.place("f", Categories.FOOD, "z", 10, 106));
        List<Place> out = policy.select(in, interests);
        assertTrue(has(out, "h"));
        assertTrue(has(out, "f"));
        assertFalse(has(out, "c"));
    }

    @Test
    public void matchesByTagToo() {
        Set<Interest> interests = new HashSet<>();
        interests.add(TestData.interest("nightlife"));
        List<Place> in = new ArrayList<>();
        in.add(Place.builder("bar").category(Categories.CHECKIN).tag("nightlife").build());
        in.add(TestData.place("museum", Categories.HERITAGE, "z", 10, 106));
        List<Place> out = policy.select(in, interests);
        assertTrue(has(out, "bar"));
        assertFalse(has(out, "museum"));
    }

    @Test
    public void removesDuplicates() {
        List<Place> in = new ArrayList<>();
        in.add(TestData.place("a", Categories.HERITAGE, "z", 10, 106));
        in.add(TestData.place("a", Categories.HERITAGE, "z", 10, 106));
        assertEquals(1, policy.select(in, Collections.<Interest>emptySet()).size());
    }
}
