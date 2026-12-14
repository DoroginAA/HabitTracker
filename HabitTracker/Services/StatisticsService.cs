using System;
using System.Collections.Generic;
using System.Linq;

namespace HabitTracker.Services
{
    /// <summary>
    /// Сервис расчёта статистики по привычкам (стррики, процент выполнения).
    /// Методы чистые (не обращаются к БД) — их легко покрыть юнит-тестами.
    /// </summary>
    public static class StatisticsService
    {
        /// <summary>
        /// Считает текущую серу (streak): максимальное количество подряд
        /// идущих дней с отметками, если самая свежая отметка — сегодня или вчера.
        /// </summary>
        public static int CurrentStreak(IEnumerable<DateTime> completionDates, DateTime today)
        {
            var dates = completionDates.Select(d => d.Date).Distinct().OrderByDescending(d => d).ToList();
            if (dates.Count == 0) return 0;

            // Если последней отметки нет сегодня и не вчера — серия сброшена
            var anchor = dates[0];
            if ((today.Date - anchor).TotalDays > 1) return 0;

            int streak = 1;
            for (int i = 1; i < dates.Count; i++)
            {
                if ((dates[i - 1] - dates[i]).TotalDays == 1)
                    streak++;
                else
                    break; // Пропуск — серия прервалась
            }
            return streak;
        }

        /// <summary>
        /// Считает максимальную серу за всю историю (самый длинный подряд идущий отрезок дней).
        /// </summary>
        public static int MaxStreak(IEnumerable<DateTime> completionDates)
        {
            var dates = completionDates.Select(d => d.Date).Distinct().OrderBy(d => d).ToList();
            if (dates.Count == 0) return 0;

            int maxStreak = 1;
            int currentStreak = 1;
            for (int i = 1; i < dates.Count; i++)
            {
                if ((dates[i] - dates[i - 1]).TotalDays == 1)
                {
                    currentStreak++;
                    if (currentStreak > maxStreak) maxStreak = currentStreak;
                }
                else
                {
                    currentStreak = 1; // Пропуск — начинаем считать заново
                }
            }
            return maxStreak;
        }

        /// <summary>
        /// Считает процент выполнения: доля дней с отметками среди всех пройденных дней
        /// (от даты начала привычки по сегодня включительно).
        /// </summary>
        public static double CompletionPercent(IEnumerable<DateTime> completionDates, DateTime startDate, DateTime today)
        {
            var start = startDate.Date;
            var end = today.Date;
            if (end < start) return 0;

            double totalDays = (end - start).TotalDays + 1; // включительно
            int doneDays = completionDates.Select(d => d.Date).Distinct().Count(d => d >= start && d <= end);

            if (totalDays <= 0) return 0;
            return Math.Round(doneDays / totalDays * 100, 1);
        }

        /// <summary>
        /// Считает количество выполнений за последние N дней (для графика активности).
        /// </summary>
        public static int CompletionsForLastDays(IEnumerable<DateTime> completionDates, int days, DateTime today)
        {
            var from = today.Date.AddDays(-(days - 1));
            return completionDates.Select(d => d.Date).Distinct().Count(d => d >= from && d <= today.Date);
        }
    }
}