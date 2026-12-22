package ru.okei.habittracker.model;

/** Персональные настройки пользователя. */
public class UserSettings {
    public String userId;
    public String theme = "system";
    public boolean notificationsEnabled = true;
    public int reminderMinutes = 20 * 60;

    public int reminderHour() { return reminderMinutes / 60; }
    public int reminderMinute() { return reminderMinutes % 60; }
}
