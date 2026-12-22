package ru.okei.habittracker.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import ru.okei.habittracker.R;
import ru.okei.habittracker.data.HabitRepository;
import ru.okei.habittracker.data.SessionManager;
import ru.okei.habittracker.model.Habit;
import ru.okei.habittracker.model.HabitStats;
import ru.okei.habittracker.ui.widgets.WeeklyChartView;

/** Аналитика: активность за 7 дней, серии, рекорд, процент выполнения и сильные привычки. */
public class StatisticsFragment extends Fragment {
    private HabitRepository repo;
    private String userId;
    private final Runnable dataListener = () -> { if (getView() != null) refresh(); };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_statistics, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        repo = HabitRepository.getInstance(requireContext());
        getParentFragmentManager().setFragmentResultListener("data_changed", getViewLifecycleOwner(), (k, b) -> refresh());
        repo.addListener(dataListener);
        refresh();
    }

    @Override
    public void onDestroyView() {
        if (repo != null) repo.removeListener(dataListener);
        super.onDestroyView();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (repo != null) refresh();
    }

    private void refresh() {
        View view = getView();
        if (view == null) return;
        userId = SessionManager.getUserId(requireContext());
        LocalDate today = LocalDate.now();
        List<Habit> habits = repo.getActiveHabits(userId);
        List<HabitAdapter.Entry> entries = new ArrayList<>();
        int bestCurrent = 0, bestRecord = 0, doneToday = 0;
        double sumPercent = 0;
        Map<LocalDate, Integer> weeklyMap = new HashMap<>();
        for (int i = 0; i < 7; i++) weeklyMap.put(today.minusDays(6L - i), 0);

        for (Habit h : habits) {
            List<LocalDate> dates = repo.getLogDates(userId, h.id);
            HabitStats stats = repo.calculateStats(userId, h, today);
            entries.add(new HabitAdapter.Entry(h, stats));
            bestCurrent = Math.max(bestCurrent, stats.currentStreak);
            bestRecord = Math.max(bestRecord, stats.maxStreak);
            sumPercent += stats.completionPercent;
            if (stats.completedToday) doneToday++;
            for (Map.Entry<LocalDate, Integer> day : weeklyMap.entrySet()) {
                if (dates.contains(day.getKey())) day.setValue(day.getValue() + 1);
            }
        }

        int[] counts = new int[7];
        String[] labels = new String[7];
        int weekTotal = 0;
        Locale ru = new Locale("ru");
        for (int i = 0; i < 7; i++) {
            LocalDate d = today.minusDays(6L - i);
            counts[i] = weeklyMap.getOrDefault(d, 0);
            weekTotal += counts[i];
            String shortName = d.getDayOfWeek().getDisplayName(TextStyle.SHORT, ru).replace(".", "");
            if (!shortName.isEmpty()) shortName = shortName.substring(0, 1).toUpperCase(ru) + shortName.substring(1);
            labels[i] = shortName;
        }
        ((WeeklyChartView) view.findViewById(R.id.weekly_chart)).setData(counts, labels, 6);
        ((TextView) view.findViewById(R.id.tv_week_total)).setText(getString(R.string.stats_week_total, weekTotal));
        view.findViewById(R.id.tv_week_empty).setVisibility(weekTotal == 0 ? View.VISIBLE : View.GONE);
        ((TextView) view.findViewById(R.id.tv_kpi_streak)).setText(String.valueOf(bestCurrent));
        ((TextView) view.findViewById(R.id.tv_kpi_record)).setText(String.valueOf(bestRecord));
        double avg = habits.isEmpty() ? 0 : sumPercent / habits.size();
        ((TextView) view.findViewById(R.id.tv_kpi_percent)).setText(HabitAdapter.formatPercent(Math.round(avg * 10) / 10.0) + "%");
        TextView overall = view.findViewById(R.id.tv_stats_overall);
        overall.setText(habits.isEmpty() ? "" : getString(R.string.today_done_short, doneToday, habits.size())
                + " · " + getString(R.string.stats_overall).toLowerCase(ru));

        LinearLayout topList = view.findViewById(R.id.top_list);
        topList.removeAllViews();
        TextView empty = view.findViewById(R.id.stats_empty);
        if (entries.isEmpty()) {
            topList.setVisibility(View.GONE);
            empty.setVisibility(View.VISIBLE);
            return;
        }
        topList.setVisibility(View.VISIBLE);
        empty.setVisibility(View.GONE);
        Collections.sort(entries, (a, b) -> {
            int c = Integer.compare(b.stats.currentStreak, a.stats.currentStreak);
            if (c != 0) return c;
            c = Integer.compare(b.stats.maxStreak, a.stats.maxStreak);
            if (c != 0) return c;
            return Double.compare(b.stats.completionPercent, a.stats.completionPercent);
        });
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        int maxRows = Math.min(entries.size(), 5);
        for (int i = 0; i < maxRows; i++) {
            HabitAdapter.Entry entry = entries.get(i);
            Habit habit = entry.habit;
            HabitStats stats = entry.stats;
            View row = inflater.inflate(R.layout.item_stat_habit, topList, false);
            View iconWrap = row.findViewById(R.id.stat_icon_wrap);
            ImageView icon = row.findViewById(R.id.stat_icon);
            int fallback = ContextCompat.getColor(requireContext(), R.color.primary);
            int color = CategoryVisuals.parseColor(habit.categoryColor, fallback);
            iconWrap.getBackground().mutate().setTint((color & 0x00FFFFFF) | (0x2A << 24));
            icon.setImageResource(habit.categoryId == null ? R.drawable.ic_auto_awesome : CategoryVisuals.iconRes(habit.categoryIcon));
            icon.setImageTintList(ColorStateList.valueOf(color));
            ((TextView) row.findViewById(R.id.stat_name)).setText(habit.name);
            ((TextView) row.findViewById(R.id.stat_meta)).setText(getString(R.string.stats_habit_meta, stats.currentStreak, stats.maxStreak));
            ((TextView) row.findViewById(R.id.stat_percent)).setText(HabitAdapter.formatPercent(stats.completionPercent) + "%");
            LinearProgressIndicator indicator = row.findViewById(R.id.stat_progress);
            indicator.setTrackStopIndicatorSize(0);
            indicator.setProgressCompat((int) Math.round(stats.completionPercent), false);
            row.setOnClickListener(v -> new HistoryDialogFragment(habit.id).show(getParentFragmentManager(), "history"));
            topList.addView(row);
        }
    }
}
