package ru.okei.habittracker.ui;

import android.app.Dialog;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.DialogFragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;

import ru.okei.habittracker.R;
import ru.okei.habittracker.data.HabitRepository;
import ru.okei.habittracker.data.SessionManager;
import ru.okei.habittracker.model.Habit;
import ru.okei.habittracker.model.HabitStats;
import ru.okei.habittracker.ui.widgets.HistoryGridView;

/** Подробная карточка привычки: статистика, описание, цель и интерактивная история 30 дней. */
public class HistoryDialogFragment extends DialogFragment {
    private static final String ARG_ID = "habit_id";
    private final DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private HabitRepository repo;
    private String userId, habitId;
    private Habit habit;
    private View root;
    private HistoryGridView grid;

    public HistoryDialogFragment() {}

    public HistoryDialogFragment(String habitId) {
        Bundle b = new Bundle();
        b.putString(ARG_ID, habitId);
        setArguments(b);
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        repo = HabitRepository.getInstance(requireContext());
        userId = SessionManager.getUserId(requireContext());
        habitId = getArguments() == null ? "" : getArguments().getString(ARG_ID, "");
        habit = repo.getHabit(userId, habitId);
        root = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_history, null, false);
        grid = root.findViewById(R.id.history_grid);
        if (habit == null) {
            return new MaterialAlertDialogBuilder(requireContext()).setMessage(R.string.err_unknown)
                    .setPositiveButton(R.string.action_ok, null).create();
        }
        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.history_title)
                .setView(root)
                .setNegativeButton(R.string.close, null)
                .setPositiveButton(R.string.habit_menu_edit, (d, w) ->
                        new HabitEditorDialog(habit).show(getParentFragmentManager(), "habit_editor"))
                .create();
        getParentFragmentManager().setFragmentResultListener("data_changed", this, (k, b) -> {
            Habit updated = repo.getHabit(userId, habitId);
            if (updated != null) {
                habit = updated;
                if (root != null) bind();
            }
        });
        bind();
        return dialog;
    }

    private void bind() {
        if (habit == null || root == null) return;
        int fallback = ContextCompat.getColor(requireContext(), R.color.primary);
        int color = CategoryVisuals.parseColor(habit.categoryColor, fallback);
        Drawable bg = root.findViewById(R.id.history_icon_wrap).getBackground().mutate();
        bg.setTint((color & 0x00FFFFFF) | (0x2A << 24));
        ImageView icon = root.findViewById(R.id.history_icon);
        icon.setImageResource(habit.categoryId == null ? R.drawable.ic_auto_awesome : CategoryVisuals.iconRes(habit.categoryIcon));
        icon.setImageTintList(ColorStateList.valueOf(color));
        ((TextView) root.findViewById(R.id.tv_history_name)).setText(habit.name);

        String category = habit.categoryName == null ? getString(R.string.no_category) : habit.categoryName;
        ((TextView) root.findViewById(R.id.tv_history_meta)).setText(category + " · " + habit.frequencyLabel() + " · " + habit.typeLabel());

        LocalDate today = LocalDate.now();
        List<LocalDate> dates = repo.getLogDates(userId, habit.id);
        HabitStats stats = repo.calculateStats(userId, habit, today);
        TextView status = root.findViewById(R.id.tv_history_status);
        status.setText(stats.completedToday ? R.string.history_today_marked : R.string.history_today_not);
        status.setBackgroundResource(stats.completedToday ? R.drawable.bg_pill_lime : R.drawable.bg_pill);
        status.setTextColor(ContextCompat.getColor(requireContext(), stats.completedToday ? R.color.onSecondary : R.color.onPrimaryContainer));
        ((TextView) root.findViewById(R.id.tv_hist_current)).setText(String.valueOf(stats.currentStreak));
        ((TextView) root.findViewById(R.id.tv_hist_max)).setText(String.valueOf(stats.maxStreak));
        ((TextView) root.findViewById(R.id.tv_hist_total)).setText(String.valueOf(stats.totalCompletions));
        ((TextView) root.findViewById(R.id.tv_hist_percent)).setText(HabitAdapter.formatPercent(stats.completionPercent) + "%");

        grid.setData(habit.startDate, habit.endDate, new HashSet<>(dates), this::toggleDay);

        TextView description = root.findViewById(R.id.tv_history_description);
        description.setText(habit.description == null || habit.description.trim().isEmpty()
                ? getString(R.string.history_no_description) : habit.description);
        TextView target = root.findViewById(R.id.tv_history_target);
        if (habit.targetValue == null) {
            target.setVisibility(View.GONE);
        } else {
            target.setVisibility(View.VISIBLE);
            String number = habit.targetValue == Math.rint(habit.targetValue)
                    ? String.valueOf(habit.targetValue.longValue()) : String.valueOf(habit.targetValue);
            target.setText(getString(R.string.history_details_target) + ": "
                    + getString(R.string.history_target_format, number, habit.targetUnit == null ? "" : habit.targetUnit).trim());
        }
        String end = habit.endDate == null ? getString(R.string.habit_form_end_none) : habit.endDate.format(fmt);
        ((TextView) root.findViewById(R.id.tv_history_period)).setText(
                getString(R.string.history_details_period) + ": " + getString(R.string.history_period_format, habit.startDate.format(fmt), end));
    }

    private void toggleDay(LocalDate date) {
        if (date.isAfter(LocalDate.now())) {
            Toast.makeText(requireContext(), R.string.history_not_today, Toast.LENGTH_SHORT).show();
            return;
        }
        boolean added = repo.toggleHabitLog(userId, habit.id, date);
        Toast.makeText(requireContext(), added ? R.string.history_log_added : R.string.history_log_removed, Toast.LENGTH_SHORT).show();
        bind();
        getParentFragmentManager().setFragmentResult("data_changed", new Bundle());
    }
}
