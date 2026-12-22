package ru.okei.habittracker.model;

/** Категория привычек: название, цвет и иконка. */
public class Category {
    /** Firestore document ID (auto-generated). */
    public String id;
    public String userId;
    public String name;
    public String color;
    public String icon;
    public long createdAt;
    /** Количество активных привычек — вычисляется запросом. */
    public int habitCount;
}
