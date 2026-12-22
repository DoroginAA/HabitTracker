package ru.okei.habittracker.ui;

import android.Manifest;
import android.app.TimePickerDialog;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import ru.okei.habittracker.R;
import ru.okei.habittracker.data.HabitRepository;
import ru.okei.habittracker.data.SessionManager;
import ru.okei.habittracker.model.User;
import ru.okei.habittracker.model.UserSettings;
import ru.okei.habittracker.services.CsvExporter;
import ru.okei.habittracker.services.ReminderScheduler;

/** Профиль, тема, напоминания, экспорт CSV, сведения о программе и выход. */
public class MoreFragment extends Fragment {
    private HabitRepository repo;
    private String userId;
    private UserSettings settings;
    private User user;
    private MaterialSwitch switchReminders;
    private TextView tvThemeValue, tvReminderSub, tvTimeValue;
    private boolean updatingSwitch = false;
    private ActivityResultLauncher<String> exportLauncher;
    private final Runnable dataListener = () -> { if (getView() != null) refresh(); };

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        exportLauncher = registerForActivityResult(new ActivityResultContracts.CreateDocument("text/csv"), uri -> {
            if (uri != null) writeExport(uri);
        });
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_more, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        repo = HabitRepository.getInstance(requireContext());
        userId = SessionManager.getUserId(requireContext());
        switchReminders = view.findViewById(R.id.switch_reminders);
        tvThemeValue = view.findViewById(R.id.tv_theme_value);
        tvReminderSub = view.findViewById(R.id.tv_reminder_sub);
        tvTimeValue = view.findViewById(R.id.tv_time_value);

        view.findViewById(R.id.row_theme).setOnClickListener(v -> chooseTheme());
        view.findViewById(R.id.row_time).setOnClickListener(v -> chooseTime());
        view.findViewById(R.id.row_export).setOnClickListener(v -> startExport());
        view.findViewById(R.id.row_about).setOnClickListener(v -> new AboutDialogFragment().show(getParentFragmentManager(), "about"));
        view.findViewById(R.id.btn_logout).setOnClickListener(v -> confirmLogout());
        switchReminders.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (updatingSwitch) return;
            updateReminderSwitch(isChecked);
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
        View view = getView();
        if (view == null) return;
        userId = SessionManager.getUserId(requireContext());
        user = repo.getUser(userId);
        if (user == null) return;
        settings = repo.getSettings(userId);
        ((TextView) view.findViewById(R.id.tv_profile_avatar)).setText(user.username.substring(0, 1).toUpperCase(new Locale("ru")));
        ((TextView) view.findViewById(R.id.tv_profile_name)).setText(user.username);
        ((TextView) view.findViewById(R.id.tv_profile_email)).setText(user.email);
        String since = "";
        try {
            LocalDate created = LocalDate.parse(user.createdAt.substring(0, 10));
            since = created.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"));
        } catch (Exception ignored) {}
        ((TextView) view.findViewById(R.id.tv_profile_since)).setText(getString(R.string.profile_since, since));
        tvThemeValue.setText(themeLabel(settings.theme));
        String time = timeLabel(settings.reminderHour(), settings.reminderMinute());
        tvTimeValue.setText(time);
        tvReminderSub.setText(settings.notificationsEnabled ? getString(R.string.setting_reminders_sub, time) : getString(R.string.setting_reminders_off));
        updatingSwitch = true;
        switchReminders.setChecked(settings.notificationsEnabled);
        updatingSwitch = false;
    }

    private String themeLabel(String theme) {
        if ("light".equals(theme)) return getString(R.string.theme_light);
        if ("dark".equals(theme)) return getString(R.string.theme_dark);
        return getString(R.string.theme_system);
    }

    private String timeLabel(int hour, int minute) {
        return String.format(Locale.getDefault(), "%02d:%02d", hour, minute);
    }

    private void chooseTheme() {
        final String[] values = {"light", "dark", "system"};
        String[] labels = {getString(R.string.theme_light), getString(R.string.theme_dark), getString(R.string.theme_system)};
        int checked = 2;
        for (int i = 0; i < values.length; i++) if (values[i].equals(settings.theme)) checked = i;
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.setting_theme)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    dialog.dismiss();
                    if (values[which].equals(settings.theme)) return;
                    settings.theme = values[which];
                    repo.saveSettings(settings);
                    SessionManager.saveTheme(requireContext(), settings.theme);
                    SessionManager.applyTheme(settings.theme);
                    requireActivity().recreate();
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private void updateReminderSwitch(boolean enabled) {
        settings.notificationsEnabled = enabled;
        repo.saveSettings(settings);
        if (enabled) {
            ReminderScheduler.schedule(requireContext(), userId, settings.reminderHour(), settings.reminderMinute());
            Toast.makeText(requireContext(), getString(R.string.reminders_enabled_toast,
                    timeLabel(settings.reminderHour(), settings.reminderMinute())), Toast.LENGTH_SHORT).show();
            if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(requireContext(),
                    Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(requireActivity(), new String[]{Manifest.permission.POST_NOTIFICATIONS}, 301);
            }
        } else {
            ReminderScheduler.cancel(requireContext(), userId);
            Toast.makeText(requireContext(), R.string.reminders_disabled_toast, Toast.LENGTH_SHORT).show();
        }
        tvReminderSub.setText(enabled ? getString(R.string.setting_reminders_sub,
                timeLabel(settings.reminderHour(), settings.reminderMinute())) : getString(R.string.setting_reminders_off));
    }

    private void chooseTime() {
        TimePickerDialog dialog = new TimePickerDialog(requireContext(), (view, hour, minute) -> {
            settings.reminderMinutes = hour * 60 + minute;
            repo.saveSettings(settings);
            if (settings.notificationsEnabled) {
                ReminderScheduler.schedule(requireContext(), userId, hour, minute);
                Toast.makeText(requireContext(), getString(R.string.reminders_enabled_toast,
                        timeLabel(hour, minute)), Toast.LENGTH_SHORT).show();
            }
            refresh();
        }, settings.reminderHour(), settings.reminderMinute(), true);
        dialog.show();
    }

    private void startExport() {
        if (repo.getAllHabits(userId).isEmpty()) {
            Toast.makeText(requireContext(), R.string.export_empty, Toast.LENGTH_SHORT).show();
            return;
        }
        String fileName = "habittracker_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmm")) + ".csv";
        exportLauncher.launch(fileName);
    }

    private void writeExport(Uri uri) {
        try {
            String csv = CsvExporter.buildCsv(requireContext(), userId, LocalDate.now());
            CsvExporter.exportToUri(requireContext(), uri, csv);
            Toast.makeText(requireContext(), R.string.export_success, Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(requireContext(), R.string.export_failed, Toast.LENGTH_SHORT).show();
        }
    }

    private void confirmLogout() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.logout_title)
                .setMessage(R.string.logout_text)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.setting_logout, (d, w) -> {
                    if (getActivity() instanceof MainActivity) ((MainActivity) getActivity()).logout();
                }).show();
    }
}
