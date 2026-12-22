package ru.okei.habittracker.ui;

import android.content.Context;

import java.util.Locale;

import ru.okei.habittracker.R;

/** Русские формы множественного числа, не зависящие от системной локали телефона. */
public final class RussianPlurals {
    private RussianPlurals() {}
    private static final Locale RU = new Locale("ru");

    /** 0 — one, 1 — few, 2 — many. */
    private static int rule(int n) {
        int m100 = Math.abs(n) % 100, m10 = Math.abs(n) % 10;
        if (m10 == 1 && m100 != 11) return 0;
        if (m10 >= 2 && m10 <= 4 && (m100 < 12 || m100 > 14)) return 1;
        return 2;
    }

    public static String categoryHabits(Context c, int n) {
        if (n == 0) return c.getString(R.string.category_count_zero);
        int r = rule(n);
        return c.getString(r == 0 ? R.string.category_count_one : r == 1 ? R.string.category_count_few : R.string.category_count_many, n);
    }

    public static String activeCount(int n) {
        String[] forms = {"активная", "активные", "активных"};
        return String.format(RU, "%d %s", n, forms[rule(n)]);
    }

    public static String archiveCount(int n) {
        String[] forms = {"привычка в архиве", "привычки в архиве", "привычек в архиве"};
        return String.format(RU, "%d %s", n, forms[rule(n)]);
    }

    public static String heroDone(int done, int total) {
        String word = rule(total) == 0 ? "привычки" : "привычек";
        return String.format(RU, "%d из %d %s", done, total, word);
    }

    public static String percent(double value) {
        if (value == Math.rint(value)) return String.valueOf((int) Math.round(value));
        return String.format(Locale.getDefault(), "%.1f", value);
    }
}
