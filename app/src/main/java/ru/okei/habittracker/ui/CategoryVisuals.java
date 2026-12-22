package ru.okei.habittracker.ui;

import android.graphics.Color;

import ru.okei.habittracker.R;

/** Единый справочник иконок и цветов категорий (используется диалогом и списками). */
public final class CategoryVisuals {
    private CategoryVisuals() {}

    public static final String[] ICON_KEYS = {
            "favorite", "fitness_center", "menu_book", "self_improvement",
            "water_drop", "bedtime", "restaurant", "palette", "savings", "work", "spa", "directions_run"
    };
    public static final String[] COLOR_HEX = {
            "#E7827A", "#6C83DD", "#4E9B68", "#D69043",
            "#8B75D7", "#2F9A8B", "#D86B9B", "#C77A55"
    };
    public static final String[] COLOR_NAMES = {
            "Коралловый", "Синий", "Зелёный", "Янтарный",
            "Сиреневый", "Бирюзовый", "Розовый", "Терракотовый"
    };

    public static int iconRes(String key) {
        if (key == null) return R.drawable.ic_favorite;
        switch (key) {
            case "fitness_center": return R.drawable.ic_fitness_center;
            case "menu_book": return R.drawable.ic_menu_book;
            case "self_improvement": return R.drawable.ic_self_improvement;
            case "water_drop": return R.drawable.ic_water_drop;
            case "bedtime": return R.drawable.ic_bedtime;
            case "restaurant": return R.drawable.ic_restaurant;
            case "palette": return R.drawable.ic_palette;
            case "savings": return R.drawable.ic_savings;
            case "work": return R.drawable.ic_work;
            case "spa": return R.drawable.ic_spa;
            case "directions_run": return R.drawable.ic_directions_run;
            case "favorite":
            default: return R.drawable.ic_favorite;
        }
    }

    public static int parseColor(String hex, int fallback) {
        try {
            return Color.parseColor(hex);
        } catch (Exception e) {
            return fallback;
        }
    }
}
