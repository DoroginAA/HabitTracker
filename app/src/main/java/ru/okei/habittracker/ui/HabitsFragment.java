package ru.okei.habittracker.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import ru.okei.habittracker.R;
import ru.okei.habittracker.data.HabitRepository;
import ru.okei.habittracker.data.SessionManager;
import ru.okei.habittracker.model.Category;
import ru.okei.habittracker.model.Habit;
import ru.okei.habittracker.model.HabitStats;
import ru.okei.habittracker.model.User;
import ru.okei.habittracker.ui.widgets.ProgressRingView;

/** Главный экран «Сегодня»: сводка дня, фильтр и карточки привычек. */
public class HabitsFragment extends Fragment implements HabitAdapter.Listener {
    private static final String FILTER_ALL = "__all__";
    private static final String FILTER_NONE = "__none__";

    private HabitRepository repo;
    private HabitAdapter adapter;
    private ChipGroup chipGroup;
    private RecyclerView recycler;
    private View emptyState;
    private TextView tvEmptyTitle, tvEmptyText, tvHeroCount, tvHeroMessage, tvHabitCount;
    private ProgressRingView ring;
    private ExtendedFloatingActionButton fab;
    private final List<Habit> activeHabits = new ArrayList<>();
    private String selectedFilter = FILTER_ALL;
    private String userId;
    private final Runnable dataListener = () -> { if (getView() != null) refresh(); };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_habits, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        repo = HabitRepository.getInstance(requireContext());
        userId = SessionManager.getUserId(requireContext());
        chipGroup = view.findViewById(R.id.chip_group);
        recycler = view.findViewById(R.id.rv_habits);
        emptyState = view.findViewById(R.id.empty_state);
        tvEmptyTitle = view.findViewById(R.id.tv_empty_title);
        tvEmptyText = view.findViewById(R.id.tv_empty_text);
        tvHeroCount = view.findViewById(R.id.tv_hero_count);
        tvHeroMessage = view.findViewById(R.id.tv_hero_message);
        tvHabitCount = view.findViewById(R.id.tv_habit_count);
        ring = view.findViewById(R.id.progress_ring);
        fab = view.findViewById(R.id.fab_add);
        adapter = new HabitAdapter(requireContext(), this, false);
        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        recycler.setAdapter(adapter);
        view.findViewById(R.id.fab_add).setOnClickListener(v -> openEditor(null));
        view.findViewById(R.id.btn_empty_add).setOnClickListener(v -> openEditor(null));
        view.findViewById(R.id.tv_avatar).setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) ((MainActivity) getActivity()).openTab(R.id.nav_more);
        });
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
        userId = SessionManager.getUserId(requireContext());
        if (userId == null || userId.isEmpty() || getView() == null) return;
        User user = repo.getUser(userId);
        if (user == null) return;
        View root = getView();
        LocalDate today = LocalDate.now();
        String date = today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", new Locale("ru"))).toUpperCase(new Locale("ru"));
        ((TextView) root.findViewById(R.id.tv_date)).setText(date);
        ((TextView) root.findViewById(R.id.tv_greeting)).setText(greeting(java.time.LocalTime.now().getHour()) + ", " + user.username);
        ((TextView) root.findViewById(R.id.tv_avatar)).setText(user.username.trim().substring(0, 1).toUpperCase(new Locale("ru")));

        List<Category> categories = repo.getCategories(userId);
        activeHabits.clear();
        activeHabits.addAll(repo.getActiveHabits(userId));

        boolean filterStillExists = selectedFilter.equals(FILTER_ALL) || selectedFilter.equals(FILTER_NONE);
        for (Category c : categories) if (c.id.equals(selectedFilter)) filterStillExists = true;
        if (!filterStillExists) selectedFilter = FILTER_ALL;
        renderChips(categories);
        applyFilterAndBind(today, categories);
    }

    private String greeting(int hour) {
        if (hour >= 5 && hour < 12) return getString(R.string.greeting_morning);
        if (hour >= 12 && hour < 18) return getString(R.string.greeting_day);
        if (hour >= 18 && hour < 23) return getString(R.string.greeting_evening);
        return getString(R.string.greeting_night);
    }

    private void renderChips(List<Category> categories) {
        chipGroup.setOnCheckedChangeListener(null);
        chipGroup.removeAllViews();
        addFilterChip(getString(R.string.filter_all), FILTER_ALL);
        for (Category c : categories) addFilterChip(c.name, c.id);
        addFilterChip(getString(R.string.no_category), FILTER_NONE);
        // Отмечаем выбранный чип после добавления; слушатель пока отключён.
        for (int i = 0; i < chipGroup.getChildCount(); i++) {
            Chip chip = (Chip) chipGroup.getChildAt(i);
            if (selectedFilter.equals(chip.getTag())) {
                chipGroup.check(chip.getId());
                break;
            }
        }
        chipGroup.setOnCheckedChangeListener((group, checkedId) -> {
            Chip chip = group.findViewById(checkedId);
            if (chip != null && chip.getTag() instanceof String) {
                selectedFilter = (String) chip.getTag();
                applyFilterAndBind(LocalDate.now(), repo.getCategories(userId));
            }
        });
    }

    private void addFilterChip(String text, String value) {
        Context ctx = requireContext();
        Chip chip = new Chip(ctx);
        chip.setId(View.generateViewId());
        chip.setText(text);
        chip.setTag(value);
        chip.setCheckable(true);
        chip.setClickable(true);
        chip.setCheckedIconVisible(false);
        chip.setEnsureMinTouchTargetSize(false);
        chip.setChipBackgroundColor(AppCompatResources.getColorStateList(ctx, R.color.chip_bg));
        chip.setTextColor(AppCompatResources.getColorStateList(ctx, R.color.chip_text));
        chip.setChipStrokeWidth(0f);
        chip.setChipCornerRadius(dp(50));
        chip.setChipStartPadding(dp(15));
        chip.setChipEndPadding(dp(15));
        chip.setChipMinHeight(dp(40));
        chip.setTextSize(13);
        chip.setTypeface(ResourcesCompatFont.bold(ctx));
        chipGroup.addView(chip);
    }

    private float dp(float v) { return v * getResources().getDisplayMetrics().density; }

    /** Небольшая обёртка, чтобы не дублировать получение Manrope Bold по всему экрану. */
    private static final class ResourcesCompatFont {
        static android.graphics.Typeface bold(Context ctx) {
            android.graphics.Typeface base = androidx.core.content.res.ResourcesCompat.getFont(ctx, R.font.manrope);
            return base == null ? null : android.graphics.Typeface.create(base, android.graphics.Typeface.BOLD);
        }
    }

    private void applyFilterAndBind(LocalDate today, List<Category> categories) {
        List<HabitAdapter.Entry> entries = new ArrayList<>();
        for (Habit h : activeHabits) {
            boolean show;
            if (selectedFilter.equals(FILTER_ALL)) show = true;
            else if (selectedFilter.equals(FILTER_NONE)) show = h.categoryId == null;
            else show = h.categoryId != null && h.categoryId.equals(selectedFilter);
            if (show) entries.add(new HabitAdapter.Entry(h, repo.calculateStats(userId, h, today)));
        }
        adapter.submit(entries);

        int done = 0;
        for (Habit h : activeHabits) if (repo.getLogDates(userId, h.id).contains(today)) done++;
        int total = activeHabits.size();
        double percent = total == 0 ? 0 : done * 100.0 / total;
        ring.setProgress(percent);
        if (total == 0) {
            tvHeroCount.setText(R.string.hero_no_habits);
            tvHeroMessage.setText(R.string.hero_no_habits_msg);
        } else {
            tvHeroCount.setText(RussianPlurals.heroDone(done, total));
            tvHeroMessage.setText(done == 0 ? R.string.hero_done_none
                    : (done == total ? R.string.hero_done_all : R.string.hero_done_some));
        }
        tvHabitCount.setText(total == 0 ? "" : RussianPlurals.activeCount(total));
        boolean empty = entries.isEmpty();
        fab.setVisibility(total == 0 ? View.GONE : View.VISIBLE);
        emptyState.setVisibility(empty ? View.VISIBLE : View.GONE);
        recycler.setVisibility(empty ? View.GONE : View.VISIBLE);
        if (empty) {
            if (total == 0) {
                tvEmptyTitle.setText(R.string.empty_habits_title);
                tvEmptyText.setText(R.string.empty_habits_text);
            } else {
                tvEmptyTitle.setText(R.string.empty_filter_title);
                tvEmptyText.setText(R.string.empty_filter_text);
            }
        }
    }

    private void openEditor(@Nullable Habit habit) {
        new HabitEditorDialog(habit).show(getParentFragmentManager(), "habit_editor");
    }

    @Override
    public void onCompleteClick(Habit habit) {
        repo.toggleHabitLog(userId, habit.id, LocalDate.now());
        refresh();
    }

    @Override
    public void onRestoreClick(Habit habit) {
        repo.setHabitStatus(userId, habit.id, Habit.STATUS_ACTIVE);
        refresh();
    }

    @Override
    public void onOpen(Habit habit) {
        new HistoryDialogFragment(habit.id).show(getParentFragmentManager(), "history");
    }

    @Override
    public void onMenu(Habit habit, View anchor) {
        PopupMenu menu = new PopupMenu(requireContext(), anchor);
        menu.getMenu().add(0, 1, 0, R.string.habit_menu_edit);
        menu.getMenu().add(0, 2, 1, R.string.habit_menu_archive);
        menu.getMenu().add(0, 3, 2, R.string.habit_menu_delete);
        menu.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == 1) {
                openEditor(habit);
                return true;
            } else if (item.getItemId() == 2) {
                repo.setHabitStatus(userId, habit.id, Habit.STATUS_ARCHIVED);
                Toast.makeText(requireContext(), R.string.habit_archived, Toast.LENGTH_SHORT).show();
                refresh();
                return true;
            } else if (item.getItemId() == 3) {
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle(R.string.habit_delete_title)
                        .setMessage(getString(R.string.habit_delete_text, habit.name))
                        .setNegativeButton(R.string.action_cancel, null)
                        .setPositiveButton(R.string.action_delete, (d, w) -> {
                            repo.deleteHabit(userId, habit.id);
                            Toast.makeText(requireContext(), R.string.habit_deleted, Toast.LENGTH_SHORT).show();
                            refresh();
                        }).show();
                return true;
            }
            return false;
        });
        menu.show();
    }
}
