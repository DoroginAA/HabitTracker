using CommunityToolkit.Mvvm.ComponentModel;
using CommunityToolkit.Mvvm.Input;
using HabitTracker.Models;
using HabitTracker.Services;
using System;
using System.Collections.Generic;
using System.Linq;

namespace HabitTracker.ViewModels
{
    /// <summary>
    /// Элемент списка привычек: одна строка в интерфейсе.
    /// Хранит данные привычки, отметку о выполнении за сегодня и команды управления.
    /// </summary>
    public partial class HabitItemViewModel : ObservableObject
    {
        private readonly HabitLogService _logService;
        private readonly HabitService _habitService;
        private readonly Action _onListChanged; // Callback для перезагрузки списка
        private readonly Action? _onEdit;

        public HabitItemViewModel(
            Habit habit,
            HabitLogService logService,
            HabitService habitService,
            Action onListChanged,
            Action? onEdit = null)
        {
            Habit = habit;
            _logService = logService;
            _habitService = habitService;
            _onListChanged = onListChanged;
            _onEdit = onEdit;

            RefreshState();
        }

        /// <summary>Исходная сущность привычки.</summary>
        public Habit Habit { get; }

        public string Name => Habit.Name;

        /// <summary>Название категории для отображения.</summary>
        [ObservableProperty]
        private string _categoryName = "Без категории";

        /// <summary>Цвет категории (hex-строка из БД) — для точки-маркера.</summary>
        [ObservableProperty]
        private string _categoryColor = "";

        /// <summary>Проставить категорию строке (название + цвет).</summary>
        public void SetCategory(string name, string color)
        {
            CategoryName = name;
            CategoryColor = color;
        }

        /// <summary>Тип привычки (Полезная/Вредная).</summary>
        public string TypeName => Habit.HabitTypeId == 2 ? "Вредная" : "Полезная";

        /// <summary>Периодичность привычки (справочник FREQUENCY_TYPES).</summary>
        public string FrequencyText => Habit.FrequencyTypeId == 2 ? "🔁 Еженедельно" : "🔁 Ежедневно";

        /// <summary>Отметка «выполнено сегодня».</summary>
        [ObservableProperty]
        private bool _isCompletedToday;

        /// <summary>Текст про текущую серу.</summary>
        [ObservableProperty]
        private string _streakText = "";

        /// <summary>Текст про процент выполнения.</summary>
        [ObservableProperty]
        private string _progressText = "";

        /// <summary>Значение прогресс-баракарточки (0–100).</summary>
        [ObservableProperty]
        private double _progressValue;

        /// <summary>Максимальная серия за всю историю привычки.</summary>
        [ObservableProperty]
        private string _maxStreakText = "🏆 Рекорд: 0";

        /// <summary>Общее количество отметок о выполнении.</summary>
        [ObservableProperty]
        private string _completionsText = "✔ Отметок: 0";

        /// <summary>Дата последней отметки о выполнении.</summary>
        [ObservableProperty]
        private string _lastLogText = "📅 Отметок пока нет";

        /// <summary>Надпись кнопки архивации зависит от текущего статуса.</summary>
        public string ArchiveButtonText => Habit.StatusId == 1 ? "🗄 В архив" : "↩ Вернуть";

        /// <summary>
        /// Пересчитывает состояние строки: отметку на сегодня, серу и процент.
        /// </summary>
        public void RefreshState()
        {
            var dates = _logService.GetCompletionDates(Habit.HabitId);
            var today = DateTime.Today;

            IsCompletedToday = dates.Contains(today);

            var currentStreak = StatisticsService.CurrentStreak(dates, today);
            StreakText = currentStreak > 0 ? $"🔥 Серия: {currentStreak} дн." : "Серии нет";

            var percent = StatisticsService.CompletionPercent(dates, Habit.StartDate, today);
            ProgressText = $"Выполнение: {percent}%";

            // Данные для информативной карточки: прогресс-бар и статистические чипы
            ProgressValue = percent;
            MaxStreakText = $"🏆 Рекорд: {StatisticsService.MaxStreak(dates)} дн.";
            CompletionsText = $"✔ Отметок: {dates.Count}";
            LastLogText = dates.Count > 0
                ? $"📅 Последняя: {dates.Max():dd.MM.yyyy}"
                : "📅 Отметок пока нет";
        }

        /// <summary>Отметить/снять выполнение за сегодня.</summary>
        [RelayCommand]
        private void ToggleComplete()
        {
            _logService.ToggleCompletion(Habit.HabitId, DateTime.Today);
            RefreshState();
            _onListChanged(); // Пересчитываем статистику на вкладке
        }

        /// <summary>Перевести привычку в архив или вернуть из архива.</summary>
        [RelayCommand]
        private void ToggleArchive()
        {
            _habitService.ArchiveHabit(Habit);
            _onListChanged();
        }

        /// <summary>Удалить привычку (после подтверждения).</summary>
        [RelayCommand]
        private void Delete()
        {
            var result = System.Windows.MessageBox.Show(
                $"Удалить привычку «{Habit.Name}»?", "Подтверждение",
                System.Windows.MessageBoxButton.YesNo, System.Windows.MessageBoxImage.Question);

            if (result == System.Windows.MessageBoxResult.Yes)
            {
                _logService.DeleteLogsForHabit(Habit.HabitId);
                _habitService.DeleteHabit(Habit.HabitId);
                _onListChanged();
            }
        }

        /// <summary>Редактировать привычку.</summary>
        [RelayCommand]
        private void Edit()
        {
            // Запоминаем, какую привычку редактируем, и просим окно открыть форму
            AppState.HabitToEdit = Habit;
            _onEdit?.Invoke();
        }
    }
}