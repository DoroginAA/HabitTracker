package ru.okei.habittracker.services;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import ru.okei.habittracker.data.HabitRepository;
import ru.okei.habittracker.data.SessionManager;
import ru.okei.habittracker.model.UserSettings;

/** После перезагрузки телефона восстанавливает запланированное напоминание. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (!Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) return;
        String userId = SessionManager.getUserId(context);
        if (userId == null || userId.isEmpty()) return;
        if (com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser() == null) return;
        UserSettings s = HabitRepository.getInstance(context).getSettings(userId);
        if (s.notificationsEnabled) {
            ReminderScheduler.schedule(context, userId, s.reminderHour(), s.reminderMinute());
        }
    }
}
