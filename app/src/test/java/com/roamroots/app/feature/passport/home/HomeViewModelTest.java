package com.roamroots.app.feature.passport.home;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class HomeViewModelTest {
    @Test public void nullOrZeroHidesTheDot() {
        assertFalse(HomeViewModel.toState(null).hasUnrevealed());
        assertFalse(HomeViewModel.toState(0).hasUnrevealed());
    }

    @Test public void positiveCountShowsTheDot() {
        assertTrue(HomeViewModel.toState(1).hasUnrevealed());
        assertTrue(HomeViewModel.toState(5).hasUnrevealed());
    }
}
