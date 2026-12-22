package ru.okei.habittracker.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.PopupMenu;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.List;

import ru.okei.habittracker.R;
import ru.okei.habittracker.data.HabitRepository;
import ru.okei.habittracker.data.SessionManager;
import ru.okei.habittracker.model.Category;

/** Управление категориями: создание, переименование, смена цвета/иконки, удаление. */
public class CategoriesFragment extends Fragment implements CategoryAdapter.Listener {
    private HabitRepository repo;
    private CategoryAdapter adapter;
    private RecyclerView recycler;
    private View empty;
    private String userId;
    private final Runnable dataListener = () -> { if (getView() != null) refresh(); };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_categories, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        repo = HabitRepository.getInstance(requireContext());
        userId = SessionManager.getUserId(requireContext());
        recycler = view.findViewById(R.id.rv_categories);
        empty = view.findViewById(R.id.empty_state);
        adapter = new CategoryAdapter(requireContext(), this);
        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        recycler.setAdapter(adapter);
        view.findViewById(R.id.fab_add_category).setOnClickListener(v -> new CategoryDialog(null).show(getParentFragmentManager(), "category_editor"));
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
        List<Category> categories = repo.getCategories(userId);
        adapter.submit(categories);
        empty.setVisibility(categories.isEmpty() ? View.VISIBLE : View.GONE);
        recycler.setVisibility(categories.isEmpty() ? View.GONE : View.VISIBLE);
    }

    @Override
    public void onEdit(Category category) {
        new CategoryDialog(category).show(getParentFragmentManager(), "category_editor");
    }

    @Override
    public void onMenu(Category category, View anchor) {
        PopupMenu menu = new PopupMenu(requireContext(), anchor);
        menu.getMenu().add(0, 1, 0, R.string.habit_menu_edit);
        menu.getMenu().add(0, 2, 1, R.string.habit_menu_delete);
        menu.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == 1) {
                onEdit(category);
                return true;
            } else if (item.getItemId() == 2) {
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle(R.string.category_delete_title)
                        .setMessage(getString(R.string.category_delete_text, category.name))
                        .setNegativeButton(R.string.action_cancel, null)
                        .setPositiveButton(R.string.action_delete, (d, w) -> {
                            repo.deleteCategory(userId, category.id);
                            Toast.makeText(requireContext(), R.string.category_deleted, Toast.LENGTH_SHORT).show();
                            refresh();
                        }).show();
                return true;
            }
            return false;
        });
        menu.show();
    }
}
