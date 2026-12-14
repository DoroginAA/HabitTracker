using System;
using System.Collections.Generic;
using System.Linq;
using System.Text;
using System.Threading.Tasks;
using HabitTracker.Factories;
using HabitTracker.Models;
using HabitTracker.Repositories;
using HabitTracker.States;

namespace HabitTracker.Services
{
    /// <summary>
    /// Сервис привычек: бизнес-логика CRUD и переключения статусов.
    /// Работает через репозиторий (паттерн Repository) и фабрику (паттерн Factory).
    /// </summary>
    public class HabitService
    {
        private readonly IHabitRepository _repository;
        private readonly IHabitFactory _factory;
        private readonly HabitStateContext _stateContext = new();

        public HabitService(IHabitRepository repository, IHabitFactory factory)
        {
            _repository = repository;
            _factory = factory;
        }

        /// <summary>
        /// Возвращает все привычки пользователя.
        /// </summary>
        public IEnumerable<Habit> GetUserHabits(long userId)
        {
            return _repository.GetByUserId(userId);
        }

        /// <summary>
        /// Создаёт новую привычку через фабрику.
        /// </summary>
        public void CreateHabit(string name, long userId, long? categoryId, int frequency, int type, string? desc, decimal? target, string? unit)
        {
            if (string.IsNullOrWhiteSpace(name))
                throw new ArgumentException("Название не может быть пустым");

            var habit = _factory.Create(name, userId, categoryId, frequency, type, desc, target, unit);
            _repository.Add(habit);
        }

        /// <summary>
        /// Переключает статус привычки (активная ↔ архив) через паттерн Состояние.
        /// </summary>
        public void ArchiveHabit(Habit habit)
        {
            // Контекст состояния сам решит, в какое состояние перейти
            _stateContext.Toggle(habit);
            _repository.Update(habit);
        }

        /// <summary>
        /// Удаляет привычку.
        /// </summary>
        public void DeleteHabit(long habitId)
        {
            _repository.Delete(habitId);
        }

        /// <summary>
        /// Обновляет существующую привычку.
        /// </summary>
        public void UpdateHabit(Habit habit)
        {
            if (habit == null)
                throw new ArgumentNullException(nameof(habit));

            _repository.Update(habit);
        }
    }
}