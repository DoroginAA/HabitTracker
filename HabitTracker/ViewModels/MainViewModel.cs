using CommunityToolkit.Mvvm.ComponentModel;
using CommunityToolkit.Mvvm.Input;
using HabitTracker.Facades;
using HabitTracker.Helpers;
using HabitTracker.Models;
using HabitTracker.Services;
using System;
using System.Collections.Generic;
using System.Collections.ObjectModel;
using System.IO;
using System.Linq;
using System.Windows.Media;
using System.Windows.Media.Imaging;

namespace HabitTracker.ViewModels
{
    /// <summary>
    /// Модель представления главного окна:
    /// список привычек, фильтры, статистика, настройки и экспорт.
    /// </summary>
    public partial class MainViewModel : ObservableObject
    {
        private readonly AppFacade _facade;
        private readonly HabitLogService _habitLogService;
        private readonly HabitService _habitService;
        private readonly ReminderService _reminderService;
        private readonly UserSetting _settings;

        // Текущий пользователь — всегда берём из AppState (окно открывается только после входа)
        public User CurrentUser => AppState.CurrentUser!;

        // --- Коллекции для привязки ---

        /// <summary>Отфильтрованный список активных привычек.</summary>
        public ObservableCollection<HabitItemViewModel> ActiveHabits { get; } = new();

        /// <summary>Архивные привычки.</summary>
        public ObservableCollection<HabitItemViewModel> ArchivedHabits { get; } = new();

        /// <summary>Категории для фильтра.</summary>
        public ObservableCollection<string> FilterOptions { get; } = new();

        // --- Поля с уведомлениями ---

        [ObservableProperty]
        private string _selectedFilter = "Все";

        [ObservableProperty]
        private int _selectedTabIndex;

        [ObservableProperty]
        private bool _isDarkTheme;

        [ObservableProperty]
        private bool _notificationsEnabled;

        [ObservableProperty]
        private string _todayProgress = "0 / 0";

        [ObservableProperty]
        private string _bestStreak = "0";

        [ObservableProperty]
        private string _avgPercent = "0%";

        [ObservableProperty]
        private string _profileName = "";

        [ObservableProperty]
        private string _profileEmail = "";

        /// <summary>Статусная строка внизу окна (сообщения о напоминаниях и т.п.).</summary>
        [ObservableProperty]
        private string _statusText = "Готово";

        /// <summary>Текущая неделя: 7 столбиков для диаграммы.</summary>
        public ObservableCollection<WeeklyBarViewModel> WeeklyBars { get; } = new();

        public MainViewModel(
            AppFacade facade,
            HabitLogService habitLogService,
            HabitService habitService,
            ReminderService reminderService,
            UserService userService)
        {
            _facade = facade;
            _habitLogService = habitLogService;
            _habitService = habitService;
            _reminderService = reminderService;
            _settings = userService.GetSettings(CurrentUser.UserId);

            // Настройки из БД → VM
            _notificationsEnabled = _settings.NotificationsEnabled == true;
            _isDarkTheme = _settings.Theme == "dark";
            ThemeManager.Apply(_isDarkTheme);

            // Напоминания: подписываемся на событие сервиса и запускаем таймер
            _reminderService.RemindersRequested += OnRemindersRequested;
            _reminderService.Start();

            LoadCategories();
            LoadHabits();
            UpdateProfile();
        }

        // --- Загрузка данных ---

        /// <summary>Загружает категории пользователя в фильтр.</summary>
        private void LoadCategories()
        {
            var categories = _facade.GetUserCategories(CurrentUser.UserId);

            // Очистка списка сбрасывает SelectedItem у ComboBox — запоминаем выбор,
            // чтобы после перезагрузки фильтра он не оставался пустым
            var previous = SelectedFilter;
            FilterOptions.Clear();
            FilterOptions.Add("Все");
            foreach (var cat in categories)
                FilterOptions.Add(cat.Name);

            // Восстанавливаем выбор: если такой категории больше нет — возвращаемся к «Все»
            if (string.IsNullOrEmpty(previous) || !FilterOptions.Contains(previous))
                SelectedFilter = "Все";
        }

        /// <summary>
        /// Загружает привычки с учётом фильтра и пересчитывает статистику.
        /// </summary>
        public void LoadHabits()
        {
            var all = _facade.GetUserHabits(CurrentUser.UserId).ToList();
            var categories = _facade.GetUserCategories(CurrentUser.UserId).ToList();

            // Фильтрация: активные с учётом выбранной категории
            var active = all.Where(h => h.StatusId == 1 && MatchesFilter(h)).ToList();
            var archived = all.Where(h => h.StatusId != 1).ToList();

            ActiveHabits.Clear();
            foreach (var habit in active)
            {
                var item = new HabitItemViewModel(
                    habit, _habitLogService, _habitService,
                    OnListChanged, EditHabit);
                item.SetCategory(CategoryNameFor(categories, habit), CategoryColorFor(categories, habit));
                ActiveHabits.Add(item);
            }

            ArchivedHabits.Clear();
            foreach (var habit in archived)
            {
                var item = new HabitItemViewModel(
                    habit, _habitLogService, _habitService,
                    OnListChanged, EditHabit);
                item.SetCategory(CategoryNameFor(categories, habit), CategoryColorFor(categories, habit));
                ArchivedHabits.Add(item);
            }

            UpdateStats(active);
        }

        private bool MatchesFilter(Habit habit)
        {
            // Пустой фильтр (ничего не выбрано) показываем как «Все»,
            // иначе привычки с категорией скрываются до первого выбора в фильтре
            if (string.IsNullOrEmpty(SelectedFilter) || SelectedFilter == "Все") return true;
            var category = habit.CategoryId.HasValue
                ? _facade.GetUserCategories(CurrentUser.UserId)
                    .FirstOrDefault(c => c.CategoryId == habit.CategoryId)?.Name
                : null;
            return category == SelectedFilter;
        }

        /// <summary>Название категории привычки для отображения.</summary>
        private static string CategoryNameFor(List<Category> categories, Habit habit)
        {
            var cat = habit.CategoryId.HasValue
                ? categories.FirstOrDefault(c => c.CategoryId == habit.CategoryId)
                : null;
            return cat?.Name ?? "Без категории";
        }

        /// <summary>Цвет категории привычки (hex) для точки-маркера.</summary>
        private static string CategoryColorFor(List<Category> categories, Habit habit)
        {
            var cat = habit.CategoryId.HasValue
                ? categories.FirstOrDefault(c => c.CategoryId == habit.CategoryId)
                : null;
            return cat?.Color ?? "";
        }

        /// <summary>Callback: список изменился → перезагружаем.</summary>
        private void OnListChanged()
        {
            LoadHabits();
        }

        /// <summary>Открыть окно редактирования привычки (какая — во Flash-состоянии AppState.HabitToEdit).</summary>
        private void EditHabit()
        {
            var window = new Views.AddHabitWindow();
            window.Owner = System.Windows.Application.Current.Windows
                .OfType<System.Windows.Window>().FirstOrDefault(w => w is Views.MainWindow);
            window.ShowDialog();
            LoadHabits();
        }

        // --- Статистика ---

        private void UpdateStats(List<Habit> active)
        {
            var today = DateTime.Today;
            int completedToday = 0;
            int bestStreak = 0;
            double totalPercent = 0;

            foreach (var habit in active)
            {
                var dates = _habitLogService.GetCompletionDates(habit.HabitId);
                if (dates.Contains(today)) completedToday++;
                var streak = StatisticsService.CurrentStreak(dates, today);
                if (streak > bestStreak) bestStreak = streak;
                totalPercent += StatisticsService.CompletionPercent(dates, habit.StartDate, today);
            }

            TodayProgress = $"{completedToday} / {active.Count}";
            BestStreak = bestStreak.ToString();
            AvgPercent = active.Count > 0
                ? $"{(int)(totalPercent / active.Count)}%"
                : "0%";

            UpdateWeeklyBars(active);
        }

        /// <summary>Строит 7 столбиков за последние 7 дней.</summary>
        private void UpdateWeeklyBars(List<Habit> active)
        {
            var today = DateTime.Today;
            var counts = new int[7];
            foreach (var habit in active)
            {
                var dates = _habitLogService.GetCompletionDates(habit.HabitId);
                for (int i = 0; i < 7; i++)
                {
                    var day = today.AddDays(-6 + i);
                    if (dates.Contains(day)) counts[i]++;
                }
            }

            int max = Math.Max(1, counts.Max());
            WeeklyBars.Clear();
            string[] dayNames = { "Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс" };
            for (int i = 0; i < 7; i++)
            {
                var day = today.AddDays(-6 + i);
                // Понедельник = 0 в нашей нумерации (DayOfWeek.Sunday = 0)
                int dayIndex = (int)day.DayOfWeek == 0 ? 6 : (int)day.DayOfWeek - 1;
                WeeklyBars.Add(new WeeklyBarViewModel
                {
                    Label = dayNames[dayIndex],
                    Count = counts[i],
                    BarHeight = (int)(counts[i] * 160.0 / max)
                });
            }
        }

        // --- Профиль ---

        private void UpdateProfile()
        {
            ProfileName = CurrentUser.Username;
            ProfileEmail = CurrentUser.Email;
            LoadProfileVisual();
        }

        /// <summary>Аватар и инициал профиля: фото из БД либо первая буква ника.</summary>
        [ObservableProperty]
        private ImageSource? _profileAvatar;

        [ObservableProperty]
        private string _profileInitial = "?";

        private void LoadProfileVisual()
        {
            ProfileInitial = string.IsNullOrWhiteSpace(ProfileName)
                ? "?"
                : char.ToUpperInvariant(ProfileName[0]).ToString();
            ProfileAvatar = LoadAvatarImage(_settings.AvatarPath);
        }

        private static ImageSource? LoadAvatarImage(string? path)
        {
            if (string.IsNullOrEmpty(path) || !File.Exists(path)) return null;
            try
            {
                // CacheOption.OnLoad — bitmap читается сразу и отпускает файл,
                // иначе заменить аватар не получится (файл был бы занят)
                var image = new BitmapImage();
                image.BeginInit();
                image.CacheOption = BitmapCacheOption.OnLoad;
                image.UriSource = new Uri(path);
                image.EndInit();
                return image;
            }
            catch
            {
                // Битый файл аватара не должен ронять окно
                return null;
            }
        }

        /// <summary>Выбрать новый аватар из файла.</summary>
        [RelayCommand]
        private void ChangeAvatar()
        {
            var dialog = new Microsoft.Win32.OpenFileDialog
            {
                Filter = "Изображения (*.png;*.jpg;*.jpeg;*.bmp)|*.png;*.jpg;*.jpeg;*.bmp|Все файлы (*.*)|*.*",
                Title = "Выбор аватара"
            };

            if (dialog.ShowDialog() != true) return;

            try
            {
                var dir = Path.Combine(AppDomain.CurrentDomain.BaseDirectory, "avatars");
                Directory.CreateDirectory(dir);

                // Убираем старые аватары пользователя других форматов, чтобы не накапливался мусор
                foreach (var old in Directory.GetFiles(dir, $"avatar_{CurrentUser.UserId}.*"))
                {
                    try { File.Delete(old); } catch { /* файл занят — не страшно */ }
                }

                var target = Path.Combine(dir, $"avatar_{CurrentUser.UserId}{Path.GetExtension(dialog.FileName)}");
                File.Copy(dialog.FileName, target, true);
                _settings.AvatarPath = target;
                _facade.SaveSettings(_settings);
                LoadProfileVisual();
                StatusText = "Аватар обновлён";
            }
            catch (Exception ex)
            {
                StatusText = $"Не удалось сохранить аватар: {ex.Message}";
            }
        }

        /// <summary>Удалить аватар — возвращаем стандартную заглушку с инициалом.</summary>
        [RelayCommand]
        private void RemoveAvatar()
        {
            if (!string.IsNullOrEmpty(_settings.AvatarPath))
            {
                try
                {
                    if (File.Exists(_settings.AvatarPath)) File.Delete(_settings.AvatarPath);
                }
                catch
                {
                    // Файл мог быть удалён вручную — это не ошибка пользователя
                }
            }

            _settings.AvatarPath = null;
            _facade.SaveSettings(_settings);
            LoadProfileVisual();
            StatusText = "Аватар удалён";
        }

        // --- Команды ---

        /// <summary>Добавить новую привычку.</summary>
        [RelayCommand]
        private void AddHabit()
        {
            AppState.HabitToEdit = null;
            var window = new Views.AddHabitWindow();
            window.Owner = System.Windows.Application.Current.Windows
                .OfType<System.Windows.Window>().FirstOrDefault(w => w is Views.MainWindow);
            window.ShowDialog();
            LoadHabits();
        }

        /// <summary>Управление категориями.</summary>
        [RelayCommand]
        private void ManageCategories()
        {
            var window = new Views.ManageCategoriesWindow();
            window.Owner = System.Windows.Application.Current.Windows
                .OfType<System.Windows.Window>().FirstOrDefault(w => w is Views.MainWindow);
            window.ShowDialog();
            LoadCategories();
            LoadHabits();
        }

        /// <summary>Переход к привычкам (вкладка 0).</summary>
        [RelayCommand]
        private void GoToHabits() => SelectedTabIndex = 0;

        /// <summary>Переход к статистике (вкладка 1).</summary>
        [RelayCommand]
        private void GoToStats() => SelectedTabIndex = 1;

        /// <summary>Переход к архиву (вкладка 2).</summary>
        [RelayCommand]
        private void GoToArchive() => SelectedTabIndex = 2;

        /// <summary>Переход к настройкам (вкладка 3).</summary>
        [RelayCommand]
        private void GoToSettings() => SelectedTabIndex = 3;

        /// <summary>Переход к «О программе» (вкладка 4).</summary>
        [RelayCommand]
        private void GoToAbout() => SelectedTabIndex = 4;

        /// <summary>Переход к профилю (вкладка 5).</summary>
        [RelayCommand]
        private void GoToProfile() => SelectedTabIndex = 5;

        /// <summary>Выход из аккаунта.</summary>
        [RelayCommand]
        private void Logout()
        {
            // Отписываемся от напоминаний и останавливаем таймер —
            // иначе старое окно продолжало бы получать уведомления
            _reminderService.RemindersRequested -= OnRemindersRequested;
            _reminderService.Stop();
            App.Logout();
        }

        /// <summary>
        /// Вызывается при изменении галочки «Включить напоминания» —
        /// сохраняем настройку в базу, чтобы она жила между сеансами.
        /// </summary>
        partial void OnNotificationsEnabledChanged(bool value)
        {
            _settings.NotificationsEnabled = value;
            _facade.SaveSettings(_settings);
        }

        /// <summary>Смена фильтра перезагружает список привычек.</summary>
        partial void OnSelectedFilterChanged(string value) => LoadHabits();

        /// <summary>Тёмная тема: применяем ресурсы и сохраняем настройку в БД.</summary>
        partial void OnIsDarkThemeChanged(bool value)
        {
            ThemeManager.Apply(value);
            _settings.Theme = value ? "dark" : "light";
            _facade.SaveSettings(_settings);
        }

        /// <summary>Экспорт привычек в CSV.</summary>
        [RelayCommand]
        private void ExportCsv()
        {
            var dialog = new Microsoft.Win32.SaveFileDialog
            {
                Filter = "CSV файлы (*.csv)|*.csv",
                FileName = $"habits_{DateTime.Today:yyyy-MM-dd}.csv",
                Title = "Экспорт привычек"
            };

            if (dialog.ShowDialog() == true)
            {
                _facade.ExportHabitsToCsv(dialog.FileName, CurrentUser.UserId);
                StatusText = $"Экспорт выполнен: {dialog.FileName}";
            }
        }

        /// <summary>Обработчик напоминаний: показываем уведомление.</summary>
        private void OnRemindersRequested(string message)
        {
            StatusText = "Напоминание: есть невыполненные привычки";
            System.Windows.MessageBox.Show(
                message,
                "Напоминание",
                System.Windows.MessageBoxButton.OK,
                System.Windows.MessageBoxImage.Information);
        }
    }

    /// <summary>Столбик диаграммы за один день недели.</summary>
    public class WeeklyBarViewModel
    {
        public string Label { get; set; } = "";
        public int Count { get; set; }
        public int BarHeight { get; set; }
    }
}