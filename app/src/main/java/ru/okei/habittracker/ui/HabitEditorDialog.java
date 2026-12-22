package ru.okei.habittracker.ui;

import android.app.DatePickerDialog;
import android.app.Dialog;
import android.content.DialogInterface;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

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

/** Форма создания и редактирования привычки с валидацией всех полей. */
public class HabitEditorDialog extends DialogFragment {
    private static final String ARG_ID = "habit_id";
    private final DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private HabitRepository repo;
    private String userId, habitId;
    private Habit existing;
    private LocalDate selectedStart = LocalDate.now(), selectedEnd;
    private final List<String> categoryIds = new ArrayList<>();
    private final List<String> categoryNames = new ArrayList<>();
    private final String[] typeNames = {"Полезная", "Вредная"};
    private final String[] freqNames = {"Ежедневно", "Еженедельно"};
    private TextInputLayout tilName, tilDescription, tilTarget, tilUnit, tilEnd;
    private TextInputEditText etName, etDescription, etTarget, etUnit, etStart, etEnd;
    private MaterialAutoCompleteTextView actCategory, actType, actFrequency;

    public HabitEditorDialog() {}

    public HabitEditorDialog(@Nullable Habit habit) {
        if (habit != null) {
            Bundle b = new Bundle();
            b.putString(ARG_ID, habit.id);
            setArguments(b);
        }
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        repo = HabitRepository.getInstance(requireContext());
        userId = SessionManager.getUserId(requireContext());
        habitId = getArguments() == null ? "" : getArguments().getString(ARG_ID, "");
        existing = !habitId.isEmpty() ? repo.getHabit(userId, habitId) : null;
        if (!habitId.isEmpty() && existing == null) {
            dismiss();
            return new MaterialAlertDialogBuilder(requireContext()).setMessage(R.string.err_unknown).create();
        }

        View view = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_habit, null, false);
        tilName = view.findViewById(R.id.til_habit_name);
        tilDescription = view.findViewById(R.id.til_habit_description);
        tilTarget = view.findViewById(R.id.til_habit_target);
        tilUnit = view.findViewById(R.id.til_habit_unit);
        tilEnd = view.findViewById(R.id.til_habit_end);
        etName = view.findViewById(R.id.et_habit_name);
        etDescription = view.findViewById(R.id.et_habit_description);
        etTarget = view.findViewById(R.id.et_habit_target);
        etUnit = view.findViewById(R.id.et_habit_unit);
        etStart = view.findViewById(R.id.et_habit_start);
        etEnd = view.findViewById(R.id.et_habit_end);
        actCategory = view.findViewById(R.id.act_habit_category);
        actType = view.findViewById(R.id.act_habit_type);
        actFrequency = view.findViewById(R.id.act_habit_frequency);

        categoryNames.add(getString(R.string.no_category));
        categoryIds.add(null);
        for (Category c : repo.getCategories(userId)) {
            categoryNames.add(c.name);
            categoryIds.add(c.id);
        }
        actCategory.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, categoryNames));
        actType.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, typeNames));
        actFrequency.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, freqNames));
        actCategory.setOnClickListener(v -> actCategory.showDropDown());
        actType.setOnClickListener(v -> actType.showDropDown());
        actFrequency.setOnClickListener(v -> actFrequency.showDropDown());

        int categoryIndex = 0;
        if (existing != null) {
            etName.setText(existing.name);
            etDescription.setText(existing.description == null ? "" : existing.description);
            etTarget.setText(existing.targetValue == null ? "" : trimNumber(existing.targetValue));
            etUnit.setText(existing.targetUnit == null ? "" : existing.targetUnit);
            actType.setText(typeNames[existing.typeId == Habit.TYPE_BAD ? 1 : 0], false);
            actFrequency.setText(freqNames[existing.frequencyId == Habit.FREQ_WEEKLY ? 1 : 0], false);
            selectedStart = existing.startDate;
            selectedEnd = existing.endDate;
            if (existing.categoryId != null) {
                int idx = categoryIds.indexOf(existing.categoryId);
                if (idx >= 0) categoryIndex = idx;
            }
        } else {
            actType.setText(typeNames[0], false);
            actFrequency.setText(freqNames[0], false);
        }
        actCategory.setText(categoryNames.get(categoryIndex), false);
        updateDateFields();
        etStart.setOnClickListener(v -> pickStart());
        etEnd.setOnClickListener(v -> pickEnd());

        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(existing == null ? R.string.habit_form_new : R.string.habit_form_edit)
                .setView(view)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_save, null)
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v -> save()));
        return dialog;
    }

    private void updateDateFields() {
        etStart.setText(selectedStart.format(fmt));
        etEnd.setText(selectedEnd == null ? "" : selectedEnd.format(fmt));
        tilEnd.setError(null);
    }

    private void pickStart() {
        DatePickerDialog dp = new DatePickerDialog(requireContext(), (v, y, m, d) -> {
            selectedStart = LocalDate.of(y, m + 1, d);
            updateDateFields();
        }, selectedStart.getYear(), selectedStart.getMonthValue() - 1, selectedStart.getDayOfMonth());
        dp.show();
    }

    private void pickEnd() {
        LocalDate initial = selectedEnd == null ? selectedStart : selectedEnd;
        DatePickerDialog dp = new DatePickerDialog(requireContext(), (v, y, m, d) -> {
            selectedEnd = LocalDate.of(y, m + 1, d);
            updateDateFields();
        }, initial.getYear(), initial.getMonthValue() - 1, initial.getDayOfMonth());
        dp.setButton(DialogInterface.BUTTON_NEUTRAL, getString(R.string.habit_form_end_clear), (d, w) -> {
            selectedEnd = null;
            updateDateFields();
        });
        dp.show();
    }

    private void save() {
        tilName.setError(null);
        tilTarget.setError(null);
        tilEnd.setError(null);
        String name = value(etName);
        if (name.length() < 2) {
            tilName.setError(getString(R.string.habit_form_name_error));
            etName.requestFocus();
            return;
        }
        Double target = null;
        String targetRaw = value(etTarget).replace(',', '.');
        if (!targetRaw.isEmpty()) {
            try {
                target = Double.parseDouble(targetRaw);
                if (target <= 0 || target > 1000000 || Double.isNaN(target) || Double.isInfinite(target)) throw new NumberFormatException();
            } catch (NumberFormatException ex) {
                tilTarget.setError(getString(R.string.habit_form_target_error));
                return;
            }
        }
        if (selectedEnd != null && selectedEnd.isBefore(selectedStart)) {
            tilEnd.setError(getString(R.string.habit_form_dates_error));
            return;
        }
        Habit h = existing == null ? new Habit() : existing;
        h.userId = userId;
        if (h.id == null || h.id.isEmpty()) {
            h.statusId = Habit.STATUS_ACTIVE;
        }
        h.name = name;
        h.description = value(etDescription);
        h.targetValue = target;
        h.targetUnit = target == null ? "" : value(etUnit);
        h.startDate = selectedStart;
        h.endDate = selectedEnd;
        int ci = categoryNames.indexOf(actCategory.getText().toString());
        h.categoryId = ci >= 0 ? categoryIds.get(ci) : null;
        int ti = indexOf(typeNames, actType.getText().toString());
        h.typeId = ti == 1 ? Habit.TYPE_BAD : Habit.TYPE_GOOD;
        int fi = indexOf(freqNames, actFrequency.getText().toString());
        h.frequencyId = fi == 1 ? Habit.FREQ_WEEKLY : Habit.FREQ_DAILY;
        String id = repo.saveHabit(h);
        if (id == null) {
            Toast.makeText(requireContext(), R.string.err_unknown, Toast.LENGTH_SHORT).show();
            return;
        }
        Toast.makeText(requireContext(), R.string.habit_saved, Toast.LENGTH_SHORT).show();
        getParentFragmentManager().setFragmentResult("data_changed", new Bundle());
        dismiss();
    }

    private int indexOf(String[] array, String value) {
        for (int i = 0; i < array.length; i++) if (array[i].equals(value)) return i;
        return -1;
    }

    private String value(TextInputEditText edit) {
        return edit.getText() == null ? "" : edit.getText().toString().trim();
    }

    private String trimNumber(double d) {
        if (d == Math.rint(d)) return String.valueOf((long) d);
        return String.format(Locale.US, "%.2f", d).replaceAll("0+$", "").replaceAll("\\.$", "");
    }
}
