package ru.okei.habittracker.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import ru.okei.habittracker.R;
import ru.okei.habittracker.data.HabitRepository;
import ru.okei.habittracker.data.SessionManager;
import ru.okei.habittracker.model.Habit;

/** Архив: приостановленные привычки можно вернуть или удалить. История сохраняется. */
public class ArchiveFragment extends Fragment implements HabitAdapter.Listener {
    private HabitRepository repo;
    private HabitAdapter adapter;
    private RecyclerView recycler;
    private View empty;
    private TextView tvBanner;
    private String userId;
    private final Runnable dataListener = () -> { if (getView() != null) refresh(); };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_archive, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        repo = HabitRepository.getInstance(requireContext());
        userId = SessionManager.getUserId(requireContext());
        recycler = view.findViewById(R.id.rv_archive);
        empty = view.findViewById(R.id.empty_state);
        tvBanner = view.findViewById(R.id.tv_archive_banner);
        adapter = new HabitAdapter(requireContext(), this, true);
        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        recycler.setAdapter(adapter);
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
        if (getView() == null) return;
        userId = SessionManager.getUserId(requireContext());
        List<Habit> archived = repo.getArchivedHabits(userId);
        LocalDate today = LocalDate.now();
        List<HabitAdapter.Entry> entries = new ArrayList<>();
        for (Habit h : archived) entries.add(new HabitAdapter.Entry(h, repo.calculateStats(userId, h, today)));
        adapter.submit(entries);
        tvBanner.setText(RussianPlurals.archiveCount(archived.size()));
        boolean isEmpty = archived.isEmpty();
        empty.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        recycler.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
    }

    @Override
    public void onCompleteClick(Habit habit) { onRestoreClick(habit); }

    @Override
    public void onRestoreClick(Habit habit) {
        repo.setHabitStatus(userId, habit.id, Habit.STATUS_ACTIVE);
        Toast.makeText(requireContext(), R.string.habit_restored, Toast.LENGTH_SHORT).show();
        refresh();
    }

    @Override
    public void onOpen(Habit habit) {
        new HistoryDialogFragment(habit.id).show(getParentFragmentManager(), "history");
    }

    @Override
    public void onMenu(Habit habit, View anchor) {
        PopupMenu menu = new PopupMenu(requireContext(), anchor);
        menu.getMenu().add(0, 1, 0, R.string.habit_menu_restore);
        menu.getMenu().add(0, 2, 1, R.string.habit_menu_edit);
        menu.getMenu().add(0, 3, 2, R.string.habit_menu_delete);
        menu.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == 1) {
                onRestoreClick(habit);
                return true;
            } else if (item.getItemId() == 2) {
                new HabitEditorDialog(habit).show(getParentFragmentManager(), "habit_editor");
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
