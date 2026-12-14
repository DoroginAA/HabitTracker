using HabitTracker.Models;
using HabitTracker.Services;
using System;
using System.Collections.Generic;

namespace HabitTracker.Facades
{
    /// <summary>
    /// Фасад приложения (паттерн Фасад) — единая точка доступа к бизнес-логике.
    /// Скрывает от View-слоя сложность взаимодействия сервисов и БД:
    /// вместо десятка сервисов окно вызывает один понятный объект.
    /// </summary>
    public class AppFacade
    {
        private readonly HabitService _habitService;
        private readonly UserService _userService;
        private readonly CategoryService _categoryService;
        private readonly HabitLogService _habitLogService;
        private readonly ExportService _exportService;
        private readonly ReminderService _reminderService;

        public AppFacade(
            HabitService habitService,
            UserService userService,
            CategoryService categoryService,
            HabitLogService habitLogService,
            ExportService exportService,
            ReminderService reminderService)
        {
            _habitService = habitService;
            _userService = userService;
            _categoryService = categoryService;
            _habitLogService = habitLogService;
            _exportService = exportService;
            _reminderService = reminderService;
        }

        // --- Пользователи ---

        /// <summary>Вход в приложение. Возвращает пользователя или null.</summary>
        public User? Login(string email, string password) => _userService.Login(email, password);

        /// <summary>Регистрация нового пользователя.</summary>
        public bool Register(string username, string email, string password, out User? newUser)
            => _userService.Register(username, email, password, out newUser);

        /// <summary>Получить настройки пользователя.</summary>
        public UserSetting GetSettings(long userId) => _userService.GetSettings(userId);

        /// <summary>Сохранить настройки пользователя.</summary>
        public void SaveSettings(UserSetting settings) => _userService.SaveSettings(settings);

        // --- Привычки ---

        /// <summary>Список привычек пользователя.</summary>
        public IEnumerable<Habit> GetUserHabits(long userId) => _habitService.GetUserHabits(userId);

        /// <summary>Создать привычку.</summary>
        public void CreateHabit(string name, long userId, long? categoryId, int frequencyTypeId, int habitTypeId, string? description, decimal? targetValue, string? targetUnit)
            => _habitService.CreateHabit(name, userId, categoryId, frequencyTypeId, habitTypeId, description, targetValue, targetUnit);

        /// <summary>Обновить привычку.</summary>
        public void UpdateHabit(Habit habit) => _habitService.UpdateHabit(habit);

        /// <summary>Переключить статус привычки (активная ↔ архив).</summary>
        public void ArchiveHabit(Habit habit) => _habitService.ArchiveHabit(habit);

        /// <summary>Удалить привычку вместе с журналом выполнения.</summary>
        public void DeleteHabit(long habitId)
        {
            _habitService.DeleteHabit(habitId);
            _habitLogService.DeleteLogsForHabit(habitId);
        }

        /// <summary>Отметить выполнение привычки за сегодня (переключатель).</summary>
        public bool ToggleTodayCompletion(long habitId) => _habitLogService.ToggleCompletion(habitId, DateTime.Today);

        // --- Категории ---

        /// <summary>Список категорий пользователя.</summary>
        public List<Category> GetUserCategories(long userId) => _categoryService.GetUserCategories(userId);

        /// <summary>Добавить категорию.</summary>
        public bool AddCategory(string name, string color, long userId) => _categoryService.AddCategory(name, color, userId);

        /// <summary>Удалить категорию.</summary>
        public bool DeleteCategory(long categoryId) => _categoryService.DeleteCategory(categoryId);

        // --- Экспорт ---

        /// <summary>Экспортировать привычки пользователя в CSV.</summary>
        public void ExportHabitsToCsv(string filePath, long userId) => _exportService.ExportHabitsToCsv(filePath, userId);
    }
}