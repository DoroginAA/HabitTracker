package ru.okei.habittracker.services;

import android.content.Context;
import android.net.Uri;

import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import ru.okei.habittracker.R;
import ru.okei.habittracker.data.HabitRepository;
import ru.okei.habittracker.model.Category;
import ru.okei.habittracker.model.Habit;
import ru.okei.habittracker.model.HabitStats;

/** Формирует CSV с разделителем «;» — подходит для русской локали Excel. */
public final class CsvExporter {
    private CsvExporter() {}

    public static String buildCsv(Context context, String userId, LocalDate today) {
        HabitRepository repo = HabitRepository.getInstance(context);
        List<Habit> habits = repo.getAllHabits(userId);
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd.MM.yyyy");
        StringBuilder sb = new StringBuilder("\uFEFF");
        sb.append("Название;Категория;Тип;Периодичность;Статус;Дата начала;Процент выполнения;")
                .append("Текущая серия;Максимальная серия;Выполнено всего;Даты отметок\n");
        for (Habit h : habits) {
            List<LocalDate> dates = repo.getLogDates(userId, h.id);
            HabitStats stats = repo.calculateStats(userId, h, today);
            StringBuilder dateList = new StringBuilder();
            for (int i = 0; i < dates.size(); i++) {
                if (i > 0) dateList.append(", ");
                dateList.append(dates.get(i).format(fmt));
            }
            sb.append(esc(h.name)).append(';')
                    .append(esc(h.categoryName == null ? context.getString(R.string.no_category) : h.categoryName)).append(';')
                    .append(esc(h.typeLabel())).append(';')
                    .append(esc(h.frequencyLabel())).append(';')
                    .append(h.statusId == Habit.STATUS_ACTIVE ? "Активна" : "В архиве").append(';')
                    .append(h.startDate.format(fmt)).append(';')
                    .append(String.format(Locale.US, "%.1f", stats.completionPercent)).append(';')
                    .append(stats.currentStreak).append(';')
                    .append(stats.maxStreak).append(';')
                    .append(dates.size()).append(';')
                    .append(esc(dateList.toString())).append('\n');
        }
        return sb.toString();
    }

    public static void exportToUri(Context context, Uri uri, String csv) throws IOException {
        try (OutputStreamWriter writer = new OutputStreamWriter(context.getContentResolver().openOutputStream(uri), StandardCharsets.UTF_8)) {
            writer.write(csv);
        }
    }

    private static String esc(String value) {
        if (value == null || value.isEmpty()) return "";
        if (value.contains(";") || value.contains("\"") || value.contains("\n") || value.contains("\r")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}
