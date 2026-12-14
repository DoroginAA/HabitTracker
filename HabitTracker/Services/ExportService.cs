using System;
using System.Collections.Generic;
using System.Globalization;
using System.IO;
using System.Linq;
using System.Text;
using HabitTracker.Data;
using HabitTracker.Models;

namespace HabitTracker.Services
{
    /// <summary>
    /// Сервис экспорта данных пользователя (CSV).
    /// </summary>
    public class ExportService
    {
        /// <summary>
        /// Экспортирует список привычек пользователя в CSV-файл.
        /// Включает название, категорию, тип, периодичность, статус,
        /// процент выполнения, текущую и максимальную серу.
        /// </summary>
        public void ExportHabitsToCsv(string filePath, long userId)
        {
            using var context = new AppDbContext();
            var today = DateTime.Today;

            var habits = context.Habits.Where(h => h.UserId == userId).ToList();
            var categories = context.Categories.Where(c => c.UserId == userId).ToDictionary(c => c.CategoryId, c => c.Name);
            var types = context.HabitTypes.ToDictionary(t => t.HabitTypeId, t => t.Name);
            var statuses = context.HabitStatuses.ToDictionary(s => s.StatusId, s => s.Name);
            var frequencies = context.FrequencyTypes.ToDictionary(f => f.FrequencyTypeId, f => f.Name);
            var logs = context.HabitLogs.ToList();

            using var writer = new StreamWriter(filePath, false, Encoding.UTF8);

            // Заголовок CSV
            writer.WriteLine("Название;Категория;Тип;Периодичность;Статус;Дата начала;Процент выполнения;Текущая серия;Максимальная серия;Выполнено всего");

            foreach (var habit in habits)
            {
                var habitLogs = logs.Where(l => l.HabitId == habit.HabitId).Select(l => l.LogDate).ToList();

                var percent = StatisticsService.CompletionPercent(habitLogs, habit.StartDate, today);
                var current = StatisticsService.CurrentStreak(habitLogs, today);
                var max = StatisticsService.MaxStreak(habitLogs);

                var categoryName = habit.CategoryId.HasValue && categories.ContainsKey(habit.CategoryId.Value)
                    ? categories[habit.CategoryId.Value] : "Без категории";

                writer.WriteLine(string.Join(";",
                    EscapeCsv(habit.Name),
                    EscapeCsv(categoryName),
                    types.ContainsKey(habit.HabitTypeId) ? types[habit.HabitTypeId] : "",
                    frequencies.ContainsKey(habit.FrequencyTypeId) ? frequencies[habit.FrequencyTypeId] : "",
                    statuses.ContainsKey(habit.StatusId) ? statuses[habit.StatusId] : "",
                    habit.StartDate.ToString("dd.MM.yyyy"),
                    percent.ToString(CultureInfo.InvariantCulture),
                    current,
                    max,
                    habitLogs.Count));
            }
        }

        /// <summary>
        /// Экранирует значение для CSV (заключает в кавычки при наличии разделителя).
        /// </summary>
        private static string EscapeCsv(string value)
        {
            if (string.IsNullOrEmpty(value)) return "";
            if (value.Contains(';') || value.Contains('"') || value.Contains('\n'))
                return "\"" + value.Replace("\"", "\"\"") + "\"";
            return value;
        }
    }
}