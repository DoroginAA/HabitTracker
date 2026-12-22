# HabitTracker для Android — Firebase Edition

Нативное Android-приложение для учёта и анализа личных привычек. Перенос курсового проекта HabitTracker с WPF/.NET/PostgreSQL на Android: **Java, XML, Material Components, Firebase Authentication и Cloud Firestore**.

## Возможности

- регистрация и вход по email/паролю через Firebase Authentication;
- личный профиль и настройки в Firestore;
- категории с цветом и иконкой;
- создание, редактирование, архивирование и удаление привычек;
- ежедневные отметки, история за 30 дней;
- текущая и максимальная серия, процент выполнения, график за 7 дней;
- светлая, тёмная и системная тема;
- локальные напоминания через AlarmManager с чтением данных из Firestore;
- экспорт CSV через системный файл-диалог Android.

## Firebase

- Project ID: `habittracker-okei`
- Authentication: Email/Password
- Cloud Firestore: `(default)`, `europe-west3`, Standard edition
- Android package: `ru.okei.habittracker`
- Конфигурация: `app/google-services.json`
- Правила безопасности: `firestore.rules` — доступ только владельцу `users/{uid}`

### Структура Firestore

```
users/{uid}
  username, email, createdAt, createdAtMillis, lastLoginAt
  settings/app
    theme, notificationsEnabled, reminderMinutes
  categories/{categoryId}
    name, color, icon, createdAt
  habits/{habitId}
    name, description, categoryId, typeId, statusId, frequencyId,
    targetValue, targetUnit, startDate, endDate, createdAt,
    logDates: ["YYYY-MM-DD", ...]
```

История отметок хранится массивом `logDates` в документе привычки. Доступ к данным разных пользователей изолирован правилами Firestore.

## Структура проекта

```
app/src/main/java/ru/okei/habittracker/
  data/       HabitRepository (Firebase), SessionManager (локальный кэш UI)
  domain/     StatisticsCalculator (чистые функции, JUnit)
  model/      User, UserSettings, Category, Habit, HabitStats
  services/   CsvExporter, ReminderScheduler, ReminderReceiver, BootReceiver
  ui/         Activity, фрагменты, адаптеры, диалоги
  ui/widgets/ ProgressRingView, WeeklyChartView, HistoryGridView
app/src/test/ StatisticsCalculatorTest — 15 тестов
firestore.rules
```

## Сборка

Требования: JDK 17, Android SDK с платформами 35/34 (compileSdk 35, targetSdk 34, minSdk 26), Android Studio/Gradle 8.9.

```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
```

APK: `app/build/outputs/apk/debug/app-debug.apk`.

## Дизайн и готовый APK

- Figma: https://www.figma.com/design/IQt5kmzdt0kagTxyHsje5J/HabitTracker-%E2%80%94-Android-UI-Kit?node-id=0-1&t=pu8QLcnUr1FTd4iD-1
- APK: [`dist/HabitTracker_Firebase_v2.0.apk`](dist/HabitTracker_Firebase_v2.0.apk)

## Автор

Дорогин Андрей Александрович, группа 3Пк1, ОКЭИ, Оренбург, 2026.

МДК 01.03 «Разработка мобильных приложений».
