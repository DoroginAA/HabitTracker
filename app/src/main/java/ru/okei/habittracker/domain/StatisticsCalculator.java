package ru.okei.habittracker.domain;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * Чистые функции аналитики — перенесены из StatisticsService курсового проекта.
 * Не зависят от Android, поэтому проверяются обычными JUnit-тестами.
 */
public final class StatisticsCalculator {
    private StatisticsCalculator() {}

    public static int currentStreak(List<LocalDate> completionDates, LocalDate today) {
        if (completionDates == null || completionDates.isEmpty()) return 0;
        TreeSet<LocalDate> unique = new TreeSet<>(Collections.reverseOrder());
        unique.addAll(completionDates);
        LocalDate anchor = unique.first();
        if (ChronoUnit.DAYS.between(anchor, today) > 1) return 0;
        int streak = 1;
        LocalDate previous = anchor;
        for (LocalDate d : unique) {
            if (d.equals(previous)) continue;
            if (ChronoUnit.DAYS.between(d, previous) == 1) {
                streak++;
                previous = d;
            } else {
                break;
            }
        }
        return streak;
    }

    public static int maxStreak(List<LocalDate> completionDates) {
        if (completionDates == null || completionDates.isEmpty()) return 0;
        TreeSet<LocalDate> unique = new TreeSet<>(completionDates);
        int best = 1, run = 1;
        LocalDate previous = null;
        for (LocalDate d : unique) {
            if (previous != null) {
                if (ChronoUnit.DAYS.between(previous, d) == 1) {
                    run++;
                    best = Math.max(best, run);
                } else {
                    run = 1;
                }
            }
            previous = d;
        }
        return best;
    }

    public static double completionPercent(List<LocalDate> completionDates, LocalDate startDate, LocalDate today) {
        if (completionDates == null || startDate == null || today == null || today.isBefore(startDate)) return 0;
        long totalDays = ChronoUnit.DAYS.between(startDate, today) + 1;
        if (totalDays <= 0) return 0;
        Set<LocalDate> done = new LinkedHashSet<>();
        for (LocalDate d : completionDates) {
            if (d != null && !d.isBefore(startDate) && !d.isAfter(today)) done.add(d);
        }
        return Math.round((done.size() * 10000.0 / totalDays)) / 100.0;
    }

    public static int completionsForLastDays(List<LocalDate> completionDates, int days, LocalDate today) {
        if (completionDates == null || days <= 0) return 0;
        LocalDate from = today.minusDays(days - 1L);
        Set<LocalDate> done = new LinkedHashSet<>();
        for (LocalDate d : completionDates) {
            if (d != null && !d.isBefore(from) && !d.isAfter(today)) done.add(d);
        }
        return done.size();
    }

    public static int countForDate(List<LocalDate> completionDates, LocalDate date) {
        if (completionDates == null) return 0;
        for (LocalDate d : completionDates) if (date.equals(d)) return 1;
        return 0;
    }
}
