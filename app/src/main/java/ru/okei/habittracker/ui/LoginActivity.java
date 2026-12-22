package ru.okei.habittracker.ui;

import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.Patterns;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import ru.okei.habittracker.R;
import ru.okei.habittracker.data.HabitRepository;
import ru.okei.habittracker.data.SessionManager;
import ru.okei.habittracker.model.User;
import ru.okei.habittracker.model.UserSettings;
import ru.okei.habittracker.services.ReminderScheduler;

/**
 * Вход и регистрация через Firebase Authentication (Email/Password).
 * Пароль передаётся только Firebase SDK и не сохраняется приложением.
 */
public class LoginActivity extends AppCompatActivity {
    private boolean registerMode = false;
    private boolean busy = false;
    private TextInputLayout tilName, tilEmail, tilPassword;
    private TextInputEditText etName, etEmail, etPassword;
    private TextView tvTitle, tvSubtitle, tvError, tabLogin, tabRegister;
    private MaterialButton btnSubmit;
    private HabitRepository repo;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        SessionManager.applyTheme(SessionManager.getTheme(this));
        super.onCreate(savedInstanceState);
        repo = HabitRepository.getInstance(this);

        // Firebase сам хранит и обновляет сессию пользователя.
        if (repo.isLoggedIn()) {
            repo.startRealtime();
            openMain();
            return;
        }
        setContentView(R.layout.activity_login);
        getWindow().setStatusBarColor(ContextCompat.getColor(this, R.color.forestDeep));
        new WindowInsetsControllerCompat(getWindow(), getWindow().getDecorView()).setAppearanceLightStatusBars(false);

        tilName = findViewById(R.id.til_name);
        tilEmail = findViewById(R.id.til_email);
        tilPassword = findViewById(R.id.til_password);
        etName = findViewById(R.id.et_name);
        etEmail = findViewById(R.id.et_email);
        etPassword = findViewById(R.id.et_password);
        tvTitle = findViewById(R.id.tv_auth_title);
        tvSubtitle = findViewById(R.id.tv_auth_subtitle);
        tvError = findViewById(R.id.tv_error);
        tabLogin = findViewById(R.id.tab_login);
        tabRegister = findViewById(R.id.tab_register);
        btnSubmit = findViewById(R.id.btn_submit);

        tabLogin.setOnClickListener(v -> { if (!busy) setMode(false); });
        tabRegister.setOnClickListener(v -> { if (!busy) setMode(true); });
        btnSubmit.setOnClickListener(v -> submit());
        etPassword.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) { submit(); return true; }
            return false;
        });
        setMode(false);
    }

    private void setMode(boolean register) {
        registerMode = register;
        tvError.setVisibility(TextView.GONE);
        tilName.setVisibility(register ? TextView.VISIBLE : TextView.GONE);
        tvTitle.setText(register ? R.string.register_welcome : R.string.login_welcome);
        tvSubtitle.setText(register ? R.string.register_welcome_sub : R.string.login_subtitle);
        btnSubmit.setText(register ? R.string.action_register : R.string.action_login);
        tabLogin.setBackgroundResource(register ? android.R.color.transparent : R.drawable.bg_toggle_selected);
        tabRegister.setBackgroundResource(register ? R.drawable.bg_toggle_selected : android.R.color.transparent);
        tabLogin.setTextColor(ContextCompat.getColor(this, register ? R.color.onSurfaceVariant : R.color.onSurface));
        tabRegister.setTextColor(ContextCompat.getColor(this, register ? R.color.onSurface : R.color.onSurfaceVariant));
        tabLogin.setTypeface(tabLogin.getTypeface(), register ? Typeface.NORMAL : Typeface.BOLD);
        tabRegister.setTypeface(tabRegister.getTypeface(), register ? Typeface.BOLD : Typeface.NORMAL);
        clearErrors();
    }

    private void clearErrors() {
        tilName.setError(null);
        tilEmail.setError(null);
        tilPassword.setError(null);
        tvError.setVisibility(TextView.GONE);
    }

    private void showError(String message) {
        tvError.setText(message);
        tvError.setVisibility(TextView.VISIBLE);
    }

    private void submit() {
        if (busy) return;
        clearErrors();
        String name = text(etName), email = text(etEmail), password = text(etPassword);
        boolean valid = true;
        if (registerMode && name.length() < 2) {
            tilName.setError(getString(R.string.err_name));
            valid = false;
        }
        if (email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            tilEmail.setError(getString(R.string.err_email));
            valid = false;
        }
        if (password.isEmpty()) {
            tilPassword.setError(getString(registerMode ? R.string.err_password_short : R.string.err_login_empty));
            valid = false;
        } else if (registerMode && password.length() < 6) {
            tilPassword.setError(getString(R.string.err_password_short));
            valid = false;
        }
        if (!valid) return;

        hideKeyboard();
        setBusy(true, registerMode ? R.string.auth_wait_register : R.string.auth_wait_login);
        HabitRepository.AuthCallback callback = new HabitRepository.AuthCallback() {
            @Override
            public void onSuccess(User user) {
                if (isFinishing() || isDestroyed()) return;
                setBusy(false, registerMode ? R.string.action_register : R.string.action_login);
                UserSettings settings = repo.getCachedSettings();
                if (settings.notificationsEnabled) {
                    ReminderScheduler.schedule(LoginActivity.this, user.id, settings.reminderHour(), settings.reminderMinute());
                }
                Toast.makeText(LoginActivity.this, registerMode ? R.string.register_success : R.string.login_success, Toast.LENGTH_SHORT).show();
                repo.startRealtime();
                openMain();
            }

            @Override
            public void onError(String code) {
                if (isFinishing() || isDestroyed()) return;
                setBusy(false, registerMode ? R.string.action_register : R.string.action_login);
                if ("EMAIL_EXISTS".equals(code)) showError(getString(R.string.err_user_exists));
                else if ("INVALID_CREDENTIALS".equals(code)) showError(getString(R.string.err_login_failed));
                else if ("WEAK_PASSWORD".equals(code)) showError(getString(R.string.err_password_short));
                else if ("NETWORK".equals(code)) showError(getString(R.string.err_network));
                else showError(getString(R.string.err_unknown));
            }
        };
        if (registerMode) repo.registerUser(name, email, password, callback);
        else repo.login(email, password, callback);
    }

    private void setBusy(boolean value, int label) {
        busy = value;
        btnSubmit.setEnabled(!value);
        btnSubmit.setAlpha(value ? 0.65f : 1f);
        btnSubmit.setText(label);
    }

    private String text(TextInputEditText edit) {
        return edit.getText() == null ? "" : edit.getText().toString().trim();
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null && getCurrentFocus() != null) imm.hideSoftInputFromWindow(getCurrentFocus().getWindowToken(), 0);
    }

    private void openMain() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
