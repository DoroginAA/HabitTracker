using HabitTracker.Data;
using HabitTracker.Models;
using System;
using System.Collections.Generic;
using System.Linq;

namespace HabitTracker.Services
{
    /// <summary>
    /// Сервис для работы с журналом выполнения привычек (таблица HABIT_LOG).
    /// Хранит отметки о выполнении за каждый день.
    /// </summary>
    public class HabitLogService
    {
        /// <summary>
        /// Отмечает выполнение привычки за указанный день (или снимает отметку,
        /// если отметка уже стоит — повторный вызов работает как переключатель).
        /// </summary>
        public bool ToggleCompletion(long habitId, DateTime date)
        {
            using var context = new AppDbContext();
            var day = date.Date;

            var log = context.HabitLogs.FirstOrDefault(l => l.HabitId == habitId && l.LogDate == day);

            if (log != null)
            {
                // Отметка уже есть — убираем её
                context.HabitLogs.Remove(log);
                context.SaveChanges();
                return false;
            }

            // Ставим отметку о выполнении
            context.HabitLogs.Add(new HabitLog
            {
                HabitId = habitId,
                LogDate = day,
                CreatedAt = DateTime.Now
            });
            context.SaveChanges();
            return true;
        }

        /// <summary>
        /// Возвращает все даты выполнения привычки.
        /// </summary>
        public List<DateTime> GetCompletionDates(long habitId)
        {
            using var context = new AppDbContext();
            return context.HabitLogs
                .Where(l => l.HabitId == habitId)
                .Select(l => l.LogDate.Date)
                .ToList();
        }

        /// <summary>
        /// Проверяет, выполнена ли привычка за указанный день.
        /// </summary>
        public bool IsCompleted(long habitId, DateTime date)
        {
            using var context = new AppDbContext();
            return context.HabitLogs.Any(l => l.HabitId == habitId && l.LogDate == date.Date);
        }

        /// <summary>
        /// Удаляет все записи журнала за удалённую привычку.
        /// </summary>
        public void DeleteLogsForHabit(long habitId)
        {
            using var context = new AppDbContext();
            var logs = context.HabitLogs.Where(l => l.HabitId == habitId).ToList();
            if (logs.Count > 0)
            {
                context.HabitLogs.RemoveRange(logs);
                context.SaveChanges();
            }
        }

        /// <summary>
        /// Возвращает количество выполнений за все время по списку привычек пользователя.
        /// </summary>
        public int GetTotalCompletions(IEnumerable<long> habitIds)
        {
            using var context = new AppDbContext();
            var ids = habitIds.ToList();
            return context.HabitLogs.Count(l => ids.Contains(l.HabitId));
        }
    }
}