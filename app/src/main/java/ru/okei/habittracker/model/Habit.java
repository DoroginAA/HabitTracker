package ru.okei.habittracker.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Привычка пользователя. */
public class Habit {
    public static final int STATUS_ACTIVE = 1;
    public static final int STATUS_ARCHIVED = 2;
    public static final int TYPE_GOOD = 1;
    public static final int TYPE_BAD = 2;
    public static final int FREQ_DAILY = 1;
    public static final int FREQ_WEEKLY = 2;

    /** Firestore document ID (auto-generated). */
    public String id;
    public String userId;
    public String categoryId;
    public String name;
    public String description;
    public int typeId = TYPE_GOOD;
    public int statusId = STATUS_ACTIVE;
    public int frequencyId = FREQ_DAILY;
    public Double targetValue;
    public String targetUnit;
    public LocalDate startDate = LocalDate.now();
    public LocalDate endDate;
    public long createdAt;
    /** Даты отметок хранятся массивом ISO-строк в самом документе привычки (NoSQL-модель Firestore). */
    public List<LocalDate> logDates = new ArrayList<>();

    /** Поля JOIN-запроса — не хранятся в таблице habits. */
    public String categoryName;
    public String categoryColor;
    public String categoryIcon;

    public String typeLabel() { return typeId == TYPE_BAD ? "Вредная" : "Полезная"; }
    public String frequencyLabel() { return frequencyId == FREQ_WEEKLY ? "Еженедельно" : "Ежедневно"; }
}
