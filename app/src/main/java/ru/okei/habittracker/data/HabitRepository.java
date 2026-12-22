package ru.okei.habittracker.data;

import android.content.Context;
import android.content.res.Resources;
import android.util.Log;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.firestore.WriteBatch;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CopyOnWriteArraySet;

import ru.okei.habittracker.R;
import ru.okei.habittracker.domain.StatisticsCalculator;
import ru.okei.habittracker.model.Category;
import ru.okei.habittracker.model.Habit;
import ru.okei.habittracker.model.HabitStats;
import ru.okei.habittracker.model.User;
import ru.okei.habittracker.model.UserSettings;

/**
 * Единый слой доступа к Firebase для всего приложения.
 *
 * Аутентификация: Firebase Authentication (Email/Password).
 * База данных: Cloud Firestore, структура users/{uid}/...
 * Для мгновенного интерфейса подписки Firestore держат актуальные снимки
 * categories и habits в памяти. Записи оптимистично применяются к кэшу и
 * отправляются в Firestore; SDK сам ставит их в очередь при отсутствии сети.
 *
 * NoSQL-модель: даты отметок хранятся массивом logDates внутри документа
 * привычки. Это заменяет отдельную таблицу HabitLogs и сокращает число чтений.
 */
public final class HabitRepository {
    private static final String TAG = "HabitRepository";
    private static volatile HabitRepository instance;

    public interface AuthCallback {
        void onSuccess(User user);
        /** Код ошибки: EMAIL_EXISTS, INVALID_CREDENTIALS, WEAK_PASSWORD, NETWORK, UNKNOWN. */
        void onError(String code);
    }

    private final Context appContext;
    private final FirebaseAuth auth = FirebaseAuth.getInstance();
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final CopyOnWriteArraySet<Runnable> listeners = new CopyOnWriteArraySet<>();
    private final List<Category> categories = new ArrayList<>();
    private final List<Habit> habits = new ArrayList<>();

    private String currentUid = "";
    private User currentUser;
    private UserSettings settings = new UserSettings();
    private boolean realtimeStarted = false;
    private ListenerRegistration profileRegistration, settingsRegistration, categoriesRegistration, habitsRegistration;

    private HabitRepository(Context context) {
        appContext = context.getApplicationContext();
    }

    public static HabitRepository getInstance(Context context) {
        if (instance == null) {
            synchronized (HabitRepository.class) {
                if (instance == null) instance = new HabitRepository(context);
            }
        }
        return instance;
    }

    // ---------------------------------------------------------------------
    // Подписки интерфейса на изменения кэша
    // ---------------------------------------------------------------------

    public void addListener(Runnable listener) {
        if (listener != null) listeners.add(listener);
    }

    public void removeListener(Runnable listener) {
        listeners.remove(listener);
    }

    private void notifyChanged() {
        for (Runnable r : new ArrayList<>(listeners)) {
            try { r.run(); } catch (Exception e) { Log.w(TAG, "listener", e); }
        }
    }

    // ---------------------------------------------------------------------
    // Firebase Authentication
    // ---------------------------------------------------------------------

    public boolean isLoggedIn() { return auth.getCurrentUser() != null; }

    public void registerUser(String username, String email, String password, AuthCallback callback) {
        String cleanName = username.trim();
        String cleanEmail = email.trim().toLowerCase();
        auth.createUserWithEmailAndPassword(cleanEmail, password)
                .addOnSuccessListener(result -> {
                    FirebaseUser firebaseUser = result.getUser();
                    if (firebaseUser == null) { callback.onError("UNKNOWN"); return; }
                    UserProfileChangeRequest profileUpdate = new UserProfileChangeRequest.Builder()
                            .setDisplayName(cleanName).build();
                    firebaseUser.updateProfile(profileUpdate).addOnCompleteListener(updateTask -> initializeNewAccount(firebaseUser, cleanName, cleanEmail, callback));
                })
                .addOnFailureListener(e -> callback.onError(mapAuthError(e)));
    }

    private void initializeNewAccount(FirebaseUser firebaseUser, String username, String email, AuthCallback callback) {
        String uid = firebaseUser.getUid();
        long nowMillis = System.currentTimeMillis();
        String nowText = LocalDateTime.now().withNano(0).toString();
        DocumentReference profile = db.collection("users").document(uid);
        WriteBatch batch = db.batch();

        Map<String, Object> profileData = new HashMap<>();
        profileData.put("username", username);
        profileData.put("email", email);
        profileData.put("createdAt", nowText);
        profileData.put("createdAtMillis", nowMillis);
        profileData.put("lastLoginAt", nowText);
        batch.set(profile, profileData);

        Map<String, Object> settingsData = new HashMap<>();
        settingsData.put("theme", "system");
        settingsData.put("notificationsEnabled", true);
        settingsData.put("reminderMinutes", 20 * 60);
        batch.set(profile.collection("settings").document("app"), settingsData);

        // Стартовые категории нового пользователя.
        addSeedCategory(batch, profile, "Здоровье", "#E7827A", "favorite", nowMillis);
        addSeedCategory(batch, profile, "Учёба", "#6C83DD", "menu_book", nowMillis + 1);
        addSeedCategory(batch, profile, "Спорт", "#4E9B68", "fitness_center", nowMillis + 2);

        batch.commit()
                .addOnSuccessListener(unused -> {
                    currentUid = uid;
                    currentUser = new User();
                    currentUser.id = uid;
                    currentUser.username = username;
                    currentUser.email = email;
                    currentUser.createdAt = nowText;
                    currentUser.lastLoginAt = nowText;
                    settings = new UserSettings();
                    settings.userId = uid;
                    SessionManager.saveSession(appContext, uid, username, email, nowText, settings);
                    callback.onSuccess(currentUser);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Не удалось создать документы пользователя", e);
                    callback.onError("UNKNOWN");
                });
    }

    private void addSeedCategory(WriteBatch batch, DocumentReference profile, String name, String color, String icon, long createdAt) {
        Map<String, Object> data = new HashMap<>();
        data.put("name", name);
        data.put("color", color);
        data.put("icon", icon);
        data.put("createdAt", createdAt);
        DocumentReference ref = profile.collection("categories").document();
        batch.set(ref, data);
    }

    public void login(String email, String password, AuthCallback callback) {
        auth.signInWithEmailAndPassword(email.trim().toLowerCase(), password)
                .addOnSuccessListener(result -> {
                    FirebaseUser fu = result.getUser();
                    if (fu == null) { callback.onError("INVALID_CREDENTIALS"); return; }
                    String uid = fu.getUid();
                    DocumentReference profile = db.collection("users").document(uid);
                    profile.get()
                            .addOnSuccessListener(doc -> {
                                currentUid = uid;
                                settings = SessionManager.getCachedSettings(appContext, uid);
                                settings.userId = uid;
                                currentUser = buildUserFromAuth(fu);
                                if (doc.exists()) applyProfileDocument(doc);
                                SessionManager.saveSession(appContext, uid, currentUser.username, currentUser.email,
                                        currentUser.createdAt == null ? "" : currentUser.createdAt, settings);
                                LocalDateTime now = LocalDateTime.now().withNano(0);
                                currentUser.lastLoginAt = now.toString();
                                Map<String, Object> update = new HashMap<>();
                                update.put("lastLoginAt", now.toString());
                                profile.set(update, SetOptions.merge()).addOnFailureListener(e -> Log.w(TAG, "lastLoginAt", e));
                                callback.onSuccess(currentUser);
                            })
                            .addOnFailureListener(e -> {
                                // Профиль мог не успеть создаться при регистрации без сети.
                                currentUid = uid;
                                currentUser = buildUserFromAuth(fu);
                                settings = SessionManager.getCachedSettings(appContext, uid);
                                settings.userId = uid;
                                SessionManager.saveSession(appContext, uid, currentUser.username, currentUser.email,
                                        currentUser.createdAt == null ? "" : currentUser.createdAt, settings);
                                callback.onError("NETWORK");
                            });
                })
                .addOnFailureListener(e -> callback.onError(mapAuthError(e)));
    }

    private String mapAuthError(Exception e) {
        if (e instanceof FirebaseAuthException) {
            String code = ((FirebaseAuthException) e).getErrorCode();
            Log.w(TAG, "Firebase Auth error code: " + code, e);
            if ("ERROR_EMAIL_ALREADY_IN_USE".equals(code)) return "EMAIL_EXISTS";
            if ("ERROR_WEAK_PASSWORD".equals(code)) return "WEAK_PASSWORD";
            if (code != null && (code.contains("INVALID_CREDENTIAL") || code.contains("INVALID_LOGIN_CREDENTIALS")
                    || code.contains("WRONG_PASSWORD") || code.contains("USER_NOT_FOUND")
                    || code.contains("INVALID_EMAIL") || code.contains("INVALID_PASSWORD"))) return "INVALID_CREDENTIALS";
            if (code != null && code.contains("NETWORK")) return "NETWORK";
            return code == null ? "UNKNOWN" : code;
        }
        String name = e.getClass().getSimpleName();
        if (name.contains("Network")) return "NETWORK";
        return "UNKNOWN";
    }

    public void logout() {
        detachListeners();
        auth.signOut();
        currentUid = "";
        currentUser = null;
        categories.clear();
        habits.clear();
        settings = new UserSettings();
        SessionManager.logout(appContext);
    }

    // ---------------------------------------------------------------------
    // Профиль и настройки
    // ---------------------------------------------------------------------

    private User buildUserFromAuth(FirebaseUser fu) {
        User u = new User();
        u.id = fu.getUid();
        u.email = fu.getEmail() == null ? "" : fu.getEmail();
        u.username = fu.getDisplayName() != null && !fu.getDisplayName().isEmpty()
                ? fu.getDisplayName() : (u.email.contains("@") ? u.email.substring(0, u.email.indexOf('@')) : "Пользователь");
        String created = "";
        if (fu.getMetadata() != null && fu.getMetadata().getCreationTimestamp() > 0) {
            created = LocalDateTime.ofInstant(Instant.ofEpochMilli(fu.getMetadata().getCreationTimestamp()), ZoneId.systemDefault())
                    .withNano(0).toString();
        }
        u.createdAt = created;
        return u;
    }

    private void applyProfileDocument(DocumentSnapshot doc) {
        if (currentUser == null) return;
        String username = doc.getString("username");
        String email = doc.getString("email");
        String createdAt = doc.getString("createdAt");
        String lastLogin = doc.getString("lastLoginAt");
        if (username != null && !username.isEmpty()) currentUser.username = username;
        if (email != null && !email.isEmpty()) currentUser.email = email;
        if (createdAt != null) currentUser.createdAt = createdAt;
        if (lastLogin != null) currentUser.lastLoginAt = lastLogin;
    }

    public User getCachedUser() { return currentUser; }
    public User getUser(String userId) { return currentUid.equals(userId) ? currentUser : null; }
    public UserSettings getSettings(String userId) { return settings; }
    public UserSettings getCachedSettings() { return settings; }

    public void saveSettings(UserSettings s) {
        if (currentUid.isEmpty()) return;
        settings = s;
        settings.userId = currentUid;
        SessionManager.cacheSettings(appContext, s);
        Map<String, Object> data = new HashMap<>();
        data.put("theme", s.theme);
        data.put("notificationsEnabled", s.notificationsEnabled);
        data.put("reminderMinutes", s.reminderMinutes);
        db.collection("users").document(currentUid).collection("settings").document("app")
                .set(data, SetOptions.merge())
                .addOnFailureListener(e -> Log.e(TAG, "saveSettings", e));
        notifyChanged();
    }

    // ---------------------------------------------------------------------
    // Подписки Firestore и синхронизация кэша
    // ---------------------------------------------------------------------

    public void startRealtime() {
        FirebaseUser fu = auth.getCurrentUser();
        if (fu == null) return;
        String uid = fu.getUid();
        if (realtimeStarted && uid.equals(currentUid)) return;
        detachListeners();
        currentUid = uid;
        currentUser = buildUserFromAuth(fu);
        // Пока сетевой снимок не пришёл, показываем последний известный профиль.
        String cachedName = SessionManager.getUsername(appContext);
        if (!cachedName.isEmpty()) currentUser.username = cachedName;
        String cachedCreated = SessionManager.getCreatedAt(appContext);
        if (!cachedCreated.isEmpty()) currentUser.createdAt = cachedCreated;
        settings = SessionManager.getCachedSettings(appContext, uid);
        settings.userId = uid;
        categories.clear();
        habits.clear();
        realtimeStarted = true;

        DocumentReference profileRef = db.collection("users").document(uid);
        profileRegistration = profileRef.addSnapshotListener((snapshot, error) -> {
            if (error != null) { Log.w(TAG, "profile listener", error); return; }
            if (snapshot != null && snapshot.exists()) {
                applyProfileDocument(snapshot);
                SessionManager.saveSession(appContext, uid, currentUser.username, currentUser.email,
                        currentUser.createdAt == null ? "" : currentUser.createdAt, settings);
                notifyChanged();
            }
        });
        settingsRegistration = profileRef.collection("settings").document("app").addSnapshotListener((snapshot, error) -> {
            if (error != null) { Log.w(TAG, "settings listener", error); return; }
            if (snapshot != null && snapshot.exists()) {
                UserSettings loaded = new UserSettings();
                loaded.userId = uid;
                String theme = snapshot.getString("theme");
                loaded.theme = theme == null ? "system" : theme;
                Boolean enabled = snapshot.getBoolean("notificationsEnabled");
                loaded.notificationsEnabled = enabled == null ? true : enabled;
                Long minutes = snapshot.getLong("reminderMinutes");
                loaded.reminderMinutes = minutes == null ? 20 * 60 : minutes.intValue();
                settings = loaded;
                SessionManager.cacheSettings(appContext, settings);
                notifyChanged();
            }
        });
        categoriesRegistration = profileRef.collection("categories").addSnapshotListener((snapshot, error) -> {
            if (error != null) { Log.w(TAG, "categories listener", error); return; }
            if (snapshot == null) return;
            List<Category> loaded = new ArrayList<>();
            for (QueryDocumentSnapshot doc : snapshot) loaded.add(categoryFromDoc(doc));
            loaded.sort(Comparator.comparingLong((Category c) -> c.createdAt).thenComparing(c -> c.name == null ? "" : c.name));
            categories.clear();
            categories.addAll(loaded);
            applyCategoryInfo();
            notifyChanged();
        });
        habitsRegistration = profileRef.collection("habits").addSnapshotListener((snapshot, error) -> {
            if (error != null) { Log.w(TAG, "habits listener", error); return; }
            if (snapshot == null) return;
            List<Habit> loaded = new ArrayList<>();
            for (QueryDocumentSnapshot doc : snapshot) loaded.add(habitFromDoc(doc));
            loaded.sort(Comparator.comparingLong((Habit h) -> h.createdAt).thenComparing(h -> h.id == null ? "" : h.id));
            habits.clear();
            habits.addAll(loaded);
            applyCategoryInfo();
            notifyChanged();
        });
        notifyChanged();
    }

    public void detachListeners() {
        if (profileRegistration != null) profileRegistration.remove();
        if (settingsRegistration != null) settingsRegistration.remove();
        if (categoriesRegistration != null) categoriesRegistration.remove();
        if (habitsRegistration != null) habitsRegistration.remove();
        profileRegistration = settingsRegistration = categoriesRegistration = habitsRegistration = null;
        realtimeStarted = false;
    }

    private Category categoryFromDoc(DocumentSnapshot doc) {
        Category c = new Category();
        c.id = doc.getId();
        c.userId = currentUid;
        c.name = doc.getString("name");
        c.color = doc.getString("color");
        c.icon = doc.getString("icon");
        c.createdAt = longValue(doc.get("createdAt"), 0L);
        return c;
    }

    private Habit habitFromDoc(DocumentSnapshot doc) {
        Habit h = new Habit();
        h.id = doc.getId();
        h.userId = currentUid;
        h.categoryId = doc.getString("categoryId");
        h.name = doc.getString("name");
        h.description = doc.getString("description");
        h.typeId = intValue(doc.get("typeId"), Habit.TYPE_GOOD);
        h.statusId = intValue(doc.get("statusId"), Habit.STATUS_ACTIVE);
        h.frequencyId = intValue(doc.get("frequencyId"), Habit.FREQ_DAILY);
        h.targetValue = doc.getDouble("targetValue");
        h.targetUnit = doc.getString("targetUnit");
        String start = doc.getString("startDate");
        if (start != null) {
            try { h.startDate = LocalDate.parse(start); } catch (Exception ignored) {}
        }
        String end = doc.getString("endDate");
        if (end != null) {
            try { h.endDate = LocalDate.parse(end); } catch (Exception ignored) {}
        }
        h.createdAt = longValue(doc.get("createdAt"), 0L);
        Object rawLogs = doc.get("logDates");
        Set<LocalDate> dates = new TreeSet<>();
        if (rawLogs instanceof List) {
            for (Object o : (List<?>) rawLogs) {
                if (o == null) continue;
                try { dates.add(LocalDate.parse(o.toString())); } catch (Exception ignored) {}
            }
        }
        h.logDates = new ArrayList<>(dates);
        return h;
    }

    private long longValue(Object value, long fallback) {
        if (value instanceof Number) return ((Number) value).longValue();
        if (value instanceof com.google.firebase.Timestamp) return ((com.google.firebase.Timestamp) value).toDate().getTime();
        return fallback;
    }

    private int intValue(Object value, int fallback) {
        if (value instanceof Number) return ((Number) value).intValue();
        return fallback;
    }

    private void applyCategoryInfo() {
        for (Habit h : habits) {
            Category c = findCategory(h.categoryId);
            h.categoryName = c == null ? null : c.name;
            h.categoryColor = c == null ? null : c.color;
            h.categoryIcon = c == null ? null : c.icon;
        }
        Map<String, Integer> counts = new HashMap<>();
        for (Habit h : habits) {
            if (h.statusId == Habit.STATUS_ACTIVE && h.categoryId != null) {
                counts.put(h.categoryId, counts.getOrDefault(h.categoryId, 0) + 1);
            }
        }
        for (Category c : categories) c.habitCount = counts.getOrDefault(c.id, 0);
    }

    private Category findCategory(String id) {
        if (id == null) return null;
        for (Category c : categories) if (id.equals(c.id)) return c;
        return null;
    }

    // ---------------------------------------------------------------------
    // Категории
    // ---------------------------------------------------------------------

    public List<Category> getCategories(String userId) {
        return new ArrayList<>(categories);
    }

    public boolean categoryNameExists(String userId, String name, String excludeId) {
        for (Category c : categories) {
            if (name.trim().equalsIgnoreCase(c.name) && !c.id.equals(excludeId)) return true;
        }
        return false;
    }

    /** Создаёт или обновляет категорию. Возвращает Firestore ID либо null при ошибке. */
    public String saveCategory(Category cat) {
        if (currentUid.isEmpty()) return null;
        DocumentReference ref;
        if (cat.id == null || cat.id.isEmpty()) {
            ref = db.collection("users").document(currentUid).collection("categories").document();
            cat.id = ref.getId();
            cat.createdAt = System.currentTimeMillis();
        } else {
            ref = db.collection("users").document(currentUid).collection("categories").document(cat.id);
            if (cat.createdAt == 0) cat.createdAt = System.currentTimeMillis();
        }
        cat.userId = currentUid;
        cat.name = cat.name.trim();
        Map<String, Object> data = new HashMap<>();
        data.put("name", cat.name);
        data.put("color", cat.color);
        data.put("icon", cat.icon);
        data.put("createdAt", cat.createdAt);
        boolean exists = false;
        for (Category c : categories) if (cat.id.equals(c.id)) { exists = true; break; }
        if (!exists) {
            categories.add(cat);
            categories.sort(Comparator.comparingLong((Category c) -> c.createdAt).thenComparing(c -> c.name));
        }
        applyCategoryInfo();
        ref.set(data).addOnFailureListener(e -> Log.e(TAG, "saveCategory", e));
        notifyChanged();
        return cat.id;
    }

    public boolean deleteCategory(String userId, String categoryId) {
        if (currentUid.isEmpty() || categoryId == null) return false;
        boolean removed = categories.removeIf(c -> categoryId.equals(c.id));
        DocumentReference profile = db.collection("users").document(currentUid);
        for (Habit h : habits) {
            if (categoryId.equals(h.categoryId)) {
                h.categoryId = null;
                profile.collection("habits").document(h.id).update("categoryId", null)
                        .addOnFailureListener(e -> Log.e(TAG, "clear category", e));
            }
        }
        if (removed) profile.collection("categories").document(categoryId).delete()
                .addOnFailureListener(e -> Log.e(TAG, "deleteCategory", e));
        applyCategoryInfo();
        notifyChanged();
        return removed;
    }

    // ---------------------------------------------------------------------
    // Привычки
    // ---------------------------------------------------------------------

    public List<Habit> getActiveHabits(String userId) {
        List<Habit> result = new ArrayList<>();
        for (Habit h : habits) if (h.statusId == Habit.STATUS_ACTIVE) result.add(h);
        return result;
    }

    public List<Habit> getArchivedHabits(String userId) {
        List<Habit> result = new ArrayList<>();
        for (Habit h : habits) if (h.statusId == Habit.STATUS_ARCHIVED) result.add(h);
        return result;
    }

    public List<Habit> getAllHabits(String userId) { return new ArrayList<>(habits); }

    public Habit getHabit(String userId, String habitId) {
        if (habitId == null) return null;
        for (Habit h : habits) if (habitId.equals(h.id)) return h;
        return null;
    }

    /** Создаёт или обновляет привычку. Возвращает Firestore ID либо null. */
    public String saveHabit(Habit h) {
        if (currentUid.isEmpty()) return null;
        DocumentReference ref;
        if (h.id == null || h.id.isEmpty()) {
            ref = db.collection("users").document(currentUid).collection("habits").document();
            h.id = ref.getId();
            h.createdAt = System.currentTimeMillis();
        } else {
            ref = db.collection("users").document(currentUid).collection("habits").document(h.id);
            if (h.createdAt == 0) h.createdAt = System.currentTimeMillis();
        }
        h.userId = currentUid;
        h.name = h.name.trim();
        boolean exists = false;
        for (Habit cached : habits) if (h.id.equals(cached.id)) { exists = true; break; }
        if (!exists) habits.add(h);
        applyCategoryInfo();
        habits.sort(Comparator.comparingLong((Habit x) -> x.createdAt).thenComparing(x -> x.id == null ? "" : x.id));
        Map<String, Object> data = habitToMap(h);
        ref.set(data).addOnFailureListener(e -> Log.e(TAG, "saveHabit", e));
        notifyChanged();
        return h.id;
    }

    private Map<String, Object> habitToMap(Habit h) {
        Map<String, Object> data = new HashMap<>();
        data.put("categoryId", h.categoryId);
        data.put("name", h.name);
        data.put("description", h.description == null ? "" : h.description);
        data.put("typeId", h.typeId);
        data.put("statusId", h.statusId);
        data.put("frequencyId", h.frequencyId);
        data.put("targetValue", h.targetValue);
        data.put("targetUnit", h.targetUnit == null ? "" : h.targetUnit);
        data.put("startDate", h.startDate == null ? LocalDate.now().toString() : h.startDate.toString());
        data.put("endDate", h.endDate == null ? null : h.endDate.toString());
        data.put("createdAt", h.createdAt);
        Set<LocalDate> sorted = new TreeSet<>(h.logDates == null ? Collections.emptyList() : h.logDates);
        List<String> logStrings = new ArrayList<>();
        for (LocalDate d : sorted) logStrings.add(d.toString());
        data.put("logDates", logStrings);
        return data;
    }

    public boolean setHabitStatus(String userId, String habitId, int statusId) {
        if (currentUid.isEmpty()) return false;
        Habit h = getHabit(userId, habitId);
        if (h == null) return false;
        h.statusId = statusId;
        db.collection("users").document(currentUid).collection("habits").document(habitId)
                .update("statusId", statusId).addOnFailureListener(e -> Log.e(TAG, "status", e));
        applyCategoryInfo();
        notifyChanged();
        return true;
    }

    public boolean deleteHabit(String userId, String habitId) {
        if (currentUid.isEmpty() || habitId == null) return false;
        boolean removed = habits.removeIf(h -> habitId.equals(h.id));
        if (removed) db.collection("users").document(currentUid).collection("habits").document(habitId).delete()
                .addOnFailureListener(e -> Log.e(TAG, "deleteHabit", e));
        applyCategoryInfo();
        notifyChanged();
        return removed;
    }

    // ---------------------------------------------------------------------
    // Отметки и аналитика (logDates — массив в документе привычки)
    // ---------------------------------------------------------------------

    public List<LocalDate> getLogDates(String userId, String habitId) {
        Habit h = getHabit(userId, habitId);
        return h == null || h.logDates == null ? new ArrayList<>() : new ArrayList<>(h.logDates);
    }

    /** Переключает отметку за день. Возвращает true, если отметка поставлена. */
    public boolean toggleHabitLog(String userId, String habitId, LocalDate date) {
        if (currentUid.isEmpty()) return false;
        Habit h = getHabit(userId, habitId);
        if (h == null) return false;
        Set<LocalDate> dates = new TreeSet<>(h.logDates == null ? Collections.emptyList() : h.logDates);
        boolean added;
        if (dates.contains(date)) { dates.remove(date); added = false; }
        else { dates.add(date); added = true; }
        h.logDates = new ArrayList<>(dates);
        List<String> strings = new ArrayList<>();
        for (LocalDate d : dates) strings.add(d.toString());
        db.collection("users").document(currentUid).collection("habits").document(habitId)
                .update("logDates", strings).addOnFailureListener(e -> Log.e(TAG, "toggleLog", e));
        notifyChanged();
        return added;
    }

    public HabitStats calculateStats(String userId, Habit habit, LocalDate today) {
        List<LocalDate> dates = getLogDates(userId, habit.id);
        HabitStats s = new HabitStats();
        s.currentStreak = StatisticsCalculator.currentStreak(dates, today);
        s.maxStreak = StatisticsCalculator.maxStreak(dates);
        s.totalCompletions = dates.size();
        s.completionPercent = StatisticsCalculator.completionPercent(dates, habit.startDate, today);
        s.completedToday = dates.contains(today);
        s.lastCompletion = dates.isEmpty() ? null : Collections.max(dates);
        return s;
    }
}
