package ru.okei.habittracker.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import ru.okei.habittracker.R;
import ru.okei.habittracker.model.Habit;
import ru.okei.habittracker.model.HabitStats;

/** Карточки привычек: прогресс, серия, ежедневная отметка и меню действий. */
public class HabitAdapter extends RecyclerView.Adapter<HabitAdapter.HabitVH> {
    public static class Entry {
        public final Habit habit;
        public final HabitStats stats;
        public Entry(Habit habit, HabitStats stats) { this.habit = habit; this.stats = stats; }
    }

    public interface Listener {
        void onCompleteClick(Habit habit);
        void onRestoreClick(Habit habit);
        void onOpen(Habit habit);
        void onMenu(Habit habit, View anchor);
    }

    private final Context context;
    private final Listener listener;
    private final boolean archiveMode;
    private final List<Entry> items = new ArrayList<>();

    public HabitAdapter(Context context, Listener listener, boolean archiveMode) {
        this.context = context;
        this.listener = listener;
        this.archiveMode = archiveMode;
    }

    public void submit(List<Entry> entries) {
        items.clear();
        items.addAll(entries);
        notifyDataSetChanged();
    }

    public Habit habitAt(int position) { return items.get(position).habit; }
    public Entry entryAt(int position) { return items.get(position); }

    @NonNull
    @Override
    public HabitVH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(context).inflate(R.layout.item_habit, parent, false);
        return new HabitVH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull HabitVH h, int position) {
        Entry entry = items.get(position);
        Habit habit = entry.habit;
        HabitStats stats = entry.stats;
        int fallback = ContextCompat.getColor(context, R.color.primary);
        int color = CategoryVisuals.parseColor(habit.categoryColor, fallback);

        Drawable bg = h.iconWrap.getBackground().mutate();
        bg.setTint(withAlpha(color, isNight() ? 0x38 : 0x26));
        h.icon.setImageResource(habit.categoryId == null ? R.drawable.ic_auto_awesome : CategoryVisuals.iconRes(habit.categoryIcon));
        h.icon.setImageTintList(ColorStateList.valueOf(color));

        h.name.setText(habit.name);
        String cat = habit.categoryName == null ? context.getString(R.string.no_category) : habit.categoryName;
        String meta = context.getString(R.string.habit_meta, cat, habit.frequencyLabel());
        if (habit.typeId == Habit.TYPE_BAD) meta += " · " + habit.typeLabel();
        h.meta.setText(meta);

        String percent = formatPercent(stats.completionPercent) + "%";
        h.percent.setText(percent);
        h.progress.setIndicatorColor(stats.completionPercent > 0
                ? ContextCompat.getColor(context, R.color.primary) : Color.TRANSPARENT);
        h.progress.setProgressCompat((int) Math.round(stats.completionPercent), false);
        h.streak.setText(stats.currentStreak > 0
                ? context.getString(R.string.habit_streak_days, stats.currentStreak)
                : context.getString(R.string.habit_streak_none));

        if (archiveMode) {
            h.check.setImageResource(R.drawable.ic_unarchive);
            h.check.setBackgroundResource(R.drawable.bg_pill);
            h.check.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(context, R.color.primary)));
            h.check.setContentDescription(context.getString(R.string.habit_menu_restore));
            h.check.setOnClickListener(v -> listener.onRestoreClick(habit));
            h.card.setStrokeColor(ContextCompat.getColor(context, R.color.outlineSoft));
        } else {
            h.check.setBackgroundResource(stats.completedToday ? R.drawable.bg_check_done : R.drawable.bg_check_idle);
            h.check.setImageResource(R.drawable.ic_check);
            h.check.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(context,
                    stats.completedToday ? R.color.onSecondary : R.color.outline)));
            h.check.setContentDescription(context.getString(stats.completedToday
                    ? R.string.habit_mark_undone : R.string.habit_mark_done, habit.name));
            h.check.setOnClickListener(v -> listener.onCompleteClick(habit));
            h.card.setStrokeColor(ContextCompat.getColor(context,
                    stats.completedToday ? R.color.primary : R.color.outlineSoft));
        }
        h.more.setContentDescription(context.getString(R.string.habit_more, habit.name));
        h.more.setOnClickListener(v -> listener.onMenu(habit, v));
        h.itemView.setOnClickListener(v -> listener.onOpen(habit));
    }

    private boolean isNight() {
        return (context.getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }

    private static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | ((alpha & 0xff) << 24);
    }

    public static String formatPercent(double value) {
        if (value == Math.rint(value)) return String.valueOf((int) Math.round(value));
        return String.format(Locale.getDefault(), "%.1f", value);
    }

    @Override
    public int getItemCount() { return items.size(); }

    static class HabitVH extends RecyclerView.ViewHolder {
        final MaterialCardView card;
        final View iconWrap;
        final ImageView icon;
        final TextView name, meta, percent, streak;
        final LinearProgressIndicator progress;
        final ImageButton check, more;
        final LinearLayout streakWrap;

        HabitVH(@NonNull View itemView) {
            super(itemView);
            card = (MaterialCardView) itemView;
            iconWrap = itemView.findViewById(R.id.icon_wrap);
            icon = itemView.findViewById(R.id.iv_icon);
            name = itemView.findViewById(R.id.tv_name);
            meta = itemView.findViewById(R.id.tv_meta);
            percent = itemView.findViewById(R.id.tv_percent);
            streak = itemView.findViewById(R.id.tv_streak);
            progress = itemView.findViewById(R.id.progress);
            progress.setTrackStopIndicatorSize(0);
            check = itemView.findViewById(R.id.btn_check);
            more = itemView.findViewById(R.id.btn_more);
            streakWrap = itemView.findViewById(R.id.streak_wrap);
        }
    }
}
