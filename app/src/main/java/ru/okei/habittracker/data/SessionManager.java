package ru.okei.habittracker.data;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;

import ru.okei.habittracker.model.UserSettings;

/**
 * Локальный кэш интерфейса: uid для напоминаний, выбранная тема и последние
 * известные настройки. Источник истины — Firebase Authentication и Firestore;
 * кэш нужен только для мгновенного применения темы и восстановления будильника
 * после перезагрузки телефона ещё до ответа сети.
 */
public final class SessionManager {
    private static final String PREFS = "habittracker_firebase_cache";
    private static final String KEY_USER_ID = "user_id";
    private static final String KEY_THEME = "theme";
    private static final String KEY_NOTIFICATIONS = "notifications_enabled";
    private static final String KEY_REMINDER_MINUTES = "reminder_minutes";
    private static final String KEY_USERNAME = "username";
    private static final String KEY_EMAIL = "email";
    private static final String KEY_CREATED_AT = "created_at";

    private SessionManager() {}

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static String getUserId(Context c) { return prefs(c).getString(KEY_USER_ID, ""); }
    public static boolean isLoggedIn(Context c) { return !getUserId(c).isEmpty(); }
    public static String getTheme(Context c) { return prefs(c).getString(KEY_THEME, "system"); }
    public static String getUsername(Context c) { return prefs(c).getString(KEY_USERNAME, ""); }
    public static String getEmail(Context c) { return prefs(c).getString(KEY_EMAIL, ""); }
    public static String getCreatedAt(Context c) { return prefs(c).getString(KEY_CREATED_AT, ""); }

    public static void saveSession(Context c, String userId, String username, String email, String createdAt, UserSettings s) {
        prefs(c).edit()
                .putString(KEY_USER_ID, userId)
                .putString(KEY_USERNAME, username == null ? "" : username)
                .putString(KEY_EMAIL, email == null ? "" : email)
                .putString(KEY_CREATED_AT, createdAt == null ? "" : createdAt)
                .putString(KEY_THEME, s.theme)
                .putBoolean(KEY_NOTIFICATIONS, s.notificationsEnabled)
                .putInt(KEY_REMINDER_MINUTES, s.reminderMinutes)
                .apply();
    }

    public static UserSettings getCachedSettings(Context c, String userId) {
        UserSettings s = new UserSettings();
        if (userId == null || userId.isEmpty()) return s;
        s.userId = userId;
        s.theme = prefs(c).getString(KEY_THEME, "system");
        s.notificationsEnabled = prefs(c).getBoolean(KEY_NOTIFICATIONS, true);
        s.reminderMinutes = prefs(c).getInt(KEY_REMINDER_MINUTES, 20 * 60);
        return s;
    }

    public static void cacheSettings(Context c, UserSettings s) {
        prefs(c).edit()
                .putString(KEY_THEME, s.theme)
                .putBoolean(KEY_NOTIFICATIONS, s.notificationsEnabled)
                .putInt(KEY_REMINDER_MINUTES, s.reminderMinutes)
                .apply();
    }

    public static void saveTheme(Context c, String theme) {
        prefs(c).edit().putString(KEY_THEME, theme).apply();
    }

    public static void logout(Context c) { prefs(c).edit().clear().apply(); }

    /** Применяет светлую/тёмную/системную тему на уровне всего приложения. */
    public static void applyTheme(String theme) {
        if ("light".equals(theme)) AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        else if ("dark".equals(theme)) AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        else AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
    }
}
