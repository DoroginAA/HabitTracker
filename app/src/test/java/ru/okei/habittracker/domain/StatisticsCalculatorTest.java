package ru.okei.habittracker.domain;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class StatisticsCalculatorTest {
    private final LocalDate today = LocalDate.of(2026, 12, 22);

    private List<LocalDate> days(int... offsets) {
        List<LocalDate> list = new ArrayList<>();
        for (int d : offsets) list.add(today.minusDays(d));
        return list;
    }

    @Test public void currentStreak_continuousDays() {
        assertEquals(3, StatisticsCalculator.currentStreak(days(0, 1, 2), today));
    }

    @Test public void currentStreak_latestYesterdayIsStillAlive() {
        assertEquals(2, StatisticsCalculator.currentStreak(days(1, 2), today));
    }

    @Test public void currentStreak_outdatedIsZero() {
        assertEquals(0, StatisticsCalculator.currentStreak(days(2, 3, 4), today));
    }

    @Test public void currentStreak_gapBreaksRun() {
        assertEquals(2, StatisticsCalculator.currentStreak(days(0, 1, 3, 4), today));
    }

    @Test public void currentStreak_duplicatesCountOnce() {
        assertEquals(2, StatisticsCalculator.currentStreak(days(0, 0, 1), today));
        assertEquals(0, StatisticsCalculator.currentStreak(Collections.emptyList(), today));
    }

    @Test public void maxStreak_picksLongestHistoricalRun() {
        assertEquals(4, StatisticsCalculator.maxStreak(days(0, 1, 3, 4, 5, 6, 10)));
    }

    @Test public void maxStreak_emptyAndSingle() {
        assertEquals(0, StatisticsCalculator.maxStreak(Collections.emptyList()));
        assertEquals(1, StatisticsCalculator.maxStreak(days(7)));
    }

    @Test public void maxStreak_ignoresDuplicates() {
        assertEquals(2, StatisticsCalculator.maxStreak(days(0, 0, 1, 1)));
    }

    @Test public void completionPercent_countsInclusivePeriod() {
        assertEquals(50.0, StatisticsCalculator.completionPercent(days(0, 2), today.minusDays(3), today), 0.0001);
    }

    @Test public void completionPercent_emptyIsZero() {
        assertEquals(0.0, StatisticsCalculator.completionPercent(Collections.emptyList(), today.minusDays(4), today), 0.0001);
    }

    @Test public void completionPercent_invalidPeriodIsZero() {
        assertEquals(0.0, StatisticsCalculator.completionPercent(days(0), today.plusDays(1), today), 0.0001);
    }

    @Test public void completionPercent_ignoresDatesOutsidePeriod() {
        assertEquals(66.7, StatisticsCalculator.completionPercent(Arrays.asList(today.minusDays(10), today.minusDays(2), today), today.minusDays(2), today), 0.05);
    }

    @Test public void completionPercent_duplicateDayCountedOnce() {
        assertEquals(100.0, StatisticsCalculator.completionPercent(days(0, 0, 1), today.minusDays(1), today), 0.0001);
    }

    @Test public void lastDays_includesWindowBoundary() {
        assertEquals(3, StatisticsCalculator.completionsForLastDays(days(0, 3, 6, 7, 9), 7, today));
    }

    @Test public void lastDays_handlesEmptyAndInvalidWindow() {
        assertEquals(0, StatisticsCalculator.completionsForLastDays(Collections.emptyList(), 7, today));
        assertEquals(0, StatisticsCalculator.completionsForLastDays(days(0), 0, today));
    }
}
