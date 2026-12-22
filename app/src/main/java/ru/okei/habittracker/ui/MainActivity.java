package ru.okei.habittracker.ui;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.bottomnavigation.BottomNavigationView;

import ru.okei.habittracker.R;
import ru.okei.habittracker.data.HabitRepository;
import ru.okei.habittracker.data.SessionManager;
import ru.okei.habittracker.model.UserSettings;
import ru.okei.habittracker.services.ReminderScheduler;

/** Основная оболочка с нижней навигацией по пяти разделам. */
public class MainActivity extends AppCompatActivity {
    private static final int REQUEST_NOTIFICATIONS = 301;
    private BottomNavigationView bottomNav;
    private HabitRepository repo;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        SessionManager.applyTheme(SessionManager.getTheme(this));
        super.onCreate(savedInstanceState);
        repo = HabitRepository.getInstance(this);
        if (!repo.isLoggedIn()) {
            goLogin();
            return;
        }
        repo.startRealtime();
        setContentView(R.layout.activity_main);
        bottomNav = findViewById(R.id.bottom_nav);
        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_today) show(new HabitsFragment());
            else if (id == R.id.nav_stats) show(new StatisticsFragment());
            else if (id == R.id.nav_categories) show(new CategoriesFragment());
            else if (id == R.id.nav_archive) show(new ArchiveFragment());
            else if (id == R.id.nav_more) show(new MoreFragment());
            return true;
        });
        if (savedInstanceState == null) bottomNav.setSelectedItemId(R.id.nav_today);
        askNotificationPermissionIfNeeded();
    }

    private void askNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < 33) return;
        String userId = SessionManager.getUserId(this);
        UserSettings settings = repo.getSettings(userId);
        if (settings.notificationsEnabled && ContextCompat.checkSelfPermission(this,
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQUEST_NOTIFICATIONS);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_NOTIFICATIONS && grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            String userId = SessionManager.getUserId(this);
            UserSettings s = repo.getSettings(userId);
            if (s.notificationsEnabled) ReminderScheduler.schedule(this, userId, s.reminderHour(), s.reminderMinute());
        }
    }

    private void show(Fragment fragment) {
        getSupportFragmentManager().beginTransaction()
                .setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out)
                .replace(R.id.fragment_container, fragment)
                .commitAllowingStateLoss();
    }

    public void openTab(int menuId) {
        bottomNav.setSelectedItemId(menuId);
    }

    public void goLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    public void logout() {
        String userId = SessionManager.getUserId(this);
        ReminderScheduler.cancel(this, userId);
        repo.logout();
        goLogin();
    }
}
