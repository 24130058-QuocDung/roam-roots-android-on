package com.roamroots.app.core.ui;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class UiFormatTest {
    @Test public void moneyUsesDotGrouping() {
        assertEquals("1.500.000đ", UiFormat.money(1_500_000L));
        assertEquals("0đ", UiFormat.money(0L));
    }

    @Test public void compactMoneyMatchesMockup() {
        assertEquals("2.0Mđ", UiFormat.moneyCompact(2_000_000L));
        assertEquals("1.9Mđ", UiFormat.moneyCompact(1_900_000L));
        assertEquals("500Kđ", UiFormat.moneyCompact(500_000L));
        assertEquals("900đ", UiFormat.moneyCompact(900L));
    }

    @Test public void distanceSwitchesToKilometres() {
        assertEquals("120 m", UiFormat.distance(123));
        assertEquals("1,2 km", UiFormat.distance(1_234));
        assertEquals("18,4 km", UiFormat.distance(18_400));
    }

    @Test public void clockPadsZeros() {
        assertEquals("08:00", UiFormat.clock(480));
        assertEquals("13:05", UiFormat.clock(785));
    }

    @Test public void daysNights() {
        assertEquals("1 ngày", UiFormat.daysNights(1));
        assertEquals("3 ngày 2 đêm", UiFormat.daysNights(3));
    }

    @Test public void percentHandlesZeroTotal() {
        assertEquals(0, UiFormat.percent(5, 0));
        assertEquals(35, UiFormat.percent(7, 20));
    }
}
