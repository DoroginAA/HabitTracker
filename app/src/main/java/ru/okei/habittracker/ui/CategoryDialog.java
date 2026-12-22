package ru.okei.habittracker.ui;

import android.app.Dialog;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.DialogFragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import ru.okei.habittracker.R;
import ru.okei.habittracker.data.HabitRepository;
import ru.okei.habittracker.data.SessionManager;
import ru.okei.habittracker.model.Category;

/** Создание и редактирование категории: название, иконка и цвет. */
public class CategoryDialog extends DialogFragment {
    private static final String ARG_ID = "category_id";
    private HabitRepository repo;
    private String userId, categoryId;
    private Category existing;
    private String selectedIcon = "favorite";
    private String selectedColor = CategoryVisuals.COLOR_HEX[0];
    private TextInputLayout tilName;
    private TextInputEditText etName;
    private LinearLayout iconRow, colorRow;
    private float density;

    public CategoryDialog() {}

    public CategoryDialog(@Nullable Category category) {
        if (category != null) {
            Bundle b = new Bundle();
            b.putString(ARG_ID, category.id);
            setArguments(b);
        }
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        repo = HabitRepository.getInstance(requireContext());
        userId = SessionManager.getUserId(requireContext());
        categoryId = getArguments() == null ? "" : getArguments().getString(ARG_ID, "");
        if (!categoryId.isEmpty()) {
            for (Category c : repo.getCategories(userId)) if (c.id.equals(categoryId)) existing = c;
            if (existing == null) { dismiss(); return new MaterialAlertDialogBuilder(requireContext()).setMessage(R.string.err_unknown).create(); }
            selectedIcon = existing.icon;
            selectedColor = existing.color;
        }
        density = getResources().getDisplayMetrics().density;
        View view = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_category, null, false);
        tilName = view.findViewById(R.id.til_category_name);
        etName = view.findViewById(R.id.et_category_name);
        iconRow = view.findViewById(R.id.category_icon_row);
        colorRow = view.findViewById(R.id.category_color_row);
        if (existing != null) etName.setText(existing.name);
        renderIcons();
        renderColors();
        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(existing == null ? R.string.category_add : R.string.category_edit)
                .setView(view)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_save, null)
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setOnClickListener(v -> save()));
        return dialog;
    }

    private void renderIcons() {
        iconRow.removeAllViews();
        for (String key : CategoryVisuals.ICON_KEYS) {
            ImageButton button = new ImageButton(requireContext());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(46), dp(46));
            lp.setMarginEnd(dp(8));
            button.setLayoutParams(lp);
            button.setPadding(dp(11), dp(11), dp(11), dp(11));
            button.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
            button.setImageResource(CategoryVisuals.iconRes(key));
            boolean selected = key.equals(selectedIcon);
            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.RECTANGLE);
            bg.setCornerRadius(dp(15));
            bg.setColor(selected ? CategoryVisuals.parseColor(selectedColor, ContextCompat.getColor(requireContext(), R.color.primary))
                    : ContextCompat.getColor(requireContext(), R.color.surfaceVariant));
            button.setBackground(bg);
            button.setImageTintList(ColorStateList.valueOf(selected ? Color.WHITE : ContextCompat.getColor(requireContext(), R.color.onSurfaceVariant)));
            button.setContentDescription(key);
            button.setOnClickListener(v -> { selectedIcon = key; renderIcons(); });
            iconRow.addView(button);
        }
    }

    private void renderColors() {
        colorRow.removeAllViews();
        for (String hex : CategoryVisuals.COLOR_HEX) {
            View swatch = new View(requireContext());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(38), dp(38));
            lp.setMarginEnd(dp(10));
            swatch.setLayoutParams(lp);
            boolean selected = hex.equalsIgnoreCase(selectedColor);
            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.OVAL);
            bg.setColor(CategoryVisuals.parseColor(hex, 0xff888888));
            if (selected) {
                bg.setStroke(dp(3), ContextCompat.getColor(requireContext(), R.color.onSurface));
            }
            swatch.setBackground(bg);
            swatch.setContentDescription(hex);
            swatch.setOnClickListener(v -> { selectedColor = hex; renderColors(); renderIcons(); });
            colorRow.addView(swatch);
        }
    }

    private void save() {
        tilName.setError(null);
        String name = etName.getText() == null ? "" : etName.getText().toString().trim();
        if (name.length() < 2) {
            tilName.setError(getString(R.string.category_name_error));
            return;
        }
        if (repo.categoryNameExists(userId, name, categoryId)) {
            tilName.setError(getString(R.string.category_exists));
            return;
        }
        Category c = existing == null ? new Category() : existing;
        c.userId = userId;
        c.name = name;
        c.icon = selectedIcon;
        c.color = selectedColor;
        String id = repo.saveCategory(c);
        if (id == null) {
            tilName.setError(getString(R.string.category_exists));
            return;
        }
        Toast.makeText(requireContext(), R.string.category_saved, Toast.LENGTH_SHORT).show();
        getParentFragmentManager().setFragmentResult("data_changed", new Bundle());
        dismiss();
    }

    private int dp(int v) { return Math.round(v * density); }
}
