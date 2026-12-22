package ru.okei.habittracker.services;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.util.Calendar;

/** Планирует локальное ежедневное напоминание через AlarmManager. */
public final class ReminderScheduler {
    public static final String ACTION_REMINDER = "ru.okei.habittracker.ACTION_REMINDER";
    public static final String EXTRA_USER_ID = "user_id";
    private static final int REQUEST_CODE = 4107;

    private ReminderScheduler() {}

    private static PendingIntent pendingIntent(Context context, String userId) {
        Intent intent = new Intent(context, ReminderReceiver.class);
        intent.setAction(ACTION_REMINDER);
        intent.putExtra(EXTRA_USER_ID, userId == null ? "" : userId);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getBroadcast(context.getApplicationContext(), REQUEST_CODE, intent, flags);
    }

    public static void schedule(Context context, String userId, int hour, int minute) {
        if (userId == null || userId.isEmpty()) return;
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        Calendar next = Calendar.getInstance();
        next.set(Calendar.HOUR_OF_DAY, hour);
        next.set(Calendar.MINUTE, minute);
        next.set(Calendar.SECOND, 0);
        next.set(Calendar.MILLISECOND, 0);
        if (next.getTimeInMillis() <= System.currentTimeMillis()) next.add(Calendar.DAY_OF_YEAR, 1);
        // setAndAllowWhileIdle не требует разрешения на точные будильники и работает в Doze.
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.getTimeInMillis(), pendingIntent(context, userId));
    }

    public static void cancel(Context context, String userId) {
        if (userId == null || userId.isEmpty()) return;
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am != null) am.cancel(pendingIntent(context, userId));
    }
}
