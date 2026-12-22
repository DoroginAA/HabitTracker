package ru.okei.habittracker.services;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import ru.okei.habittracker.R;
import ru.okei.habittracker.data.SessionManager;
import ru.okei.habittracker.ui.MainActivity;

/**
 * Получает будильник, читает настройки и привычки из Firestore, показывает
 * уведомление о невыполненных привычках и планирует следующий день.
 */
public class ReminderReceiver extends BroadcastReceiver {
    public static final String CHANNEL_ID = "habit_reminders";
    private static final int NOTIFICATION_ID = 4107;

    @Override
    public void onReceive(Context context, Intent intent) {
        String userId = intent.getStringExtra(ReminderScheduler.EXTRA_USER_ID);
        if (userId == null || userId.isEmpty()) userId = SessionManager.getUserId(context);
        if (userId == null || userId.isEmpty()) return;

        final PendingResult pendingResult = goAsync();
        final Context app = context.getApplicationContext();
        final String uid = userId;
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        db.collection("users").document(uid).collection("settings").document("app").get()
                .addOnCompleteListener(settingsTask -> {
                    if (!settingsTask.isSuccessful() || settingsTask.getResult() == null || !settingsTask.getResult().exists()) {
                        pendingResult.finish();
                        return;
                    }
                    DocumentSnapshot settings = settingsTask.getResult();
                    Boolean enabled = settings.getBoolean("notificationsEnabled");
                    if (Boolean.FALSE.equals(enabled)) { pendingResult.finish(); return; }
                    Long minutes = settings.getLong("reminderMinutes");
                    int total = minutes == null ? 20 * 60 : minutes.intValue();
                    ReminderScheduler.schedule(app, uid, total / 60, total % 60);

                    if (FirebaseAuth.getInstance().getCurrentUser() == null || !uid.equals(SessionManager.getUserId(app))) {
                        pendingResult.finish();
                        return;
                    }
                    if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(app,
                            Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                        pendingResult.finish();
                        return;
                    }
                    db.collection("users").document(uid).collection("habits").get()
                            .addOnCompleteListener(habitsTask -> {
                                try {
                                    if (!habitsTask.isSuccessful() || habitsTask.getResult() == null) return;
                                    String today = LocalDate.now().toString();
                                    List<String> pending = new ArrayList<>();
                                    for (QueryDocumentSnapshot doc : habitsTask.getResult()) {
                                        Long status = doc.getLong("statusId");
                                        if (status == null || status != 1L) continue;
                                        boolean doneToday = false;
                                        Object raw = doc.get("logDates");
                                        if (raw instanceof List) {
                                            for (Object o : (List<?>) raw) {
                                                if (today.equals(String.valueOf(o))) { doneToday = true; break; }
                                            }
                                        }
                                        if (!doneToday) pending.add(doc.getString("name"));
                                    }
                                    if (!pending.isEmpty()) notifyPending(app, pending);
                                } finally {
                                    pendingResult.finish();
                                }
                            });
                });
    }

    private void notifyPending(Context context, List<String> pending) {
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                    context.getString(R.string.notification_channel_name), NotificationManager.IMPORTANCE_DEFAULT);
            channel.setDescription(context.getString(R.string.notification_channel_desc));
            nm.createNotificationChannel(channel);
        }
        Intent open = new Intent(context, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int piFlags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) piFlags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent contentIntent = PendingIntent.getActivity(context, 4107, open, piFlags);
        String message = context.getString(R.string.reminder_notification_text, String.join(", ", pending));
        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_task_alt)
                .setContentTitle(context.getString(R.string.reminder_notification_title))
                .setContentText(message)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(message))
                .setContentIntent(contentIntent)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT);
        nm.notify(NOTIFICATION_ID, builder.build());
    }
}
