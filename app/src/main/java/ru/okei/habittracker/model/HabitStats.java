package ru.okei.habittracker.model;

import java.time.LocalDate;

/** Рассчитанные показатели одной привычки. */
public class HabitStats {
    public int currentStreak;
    public int maxStreak;
    public int totalCompletions;
    public double completionPercent;
    public boolean completedToday;
    public LocalDate lastCompletion;
}
