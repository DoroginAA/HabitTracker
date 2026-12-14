using System;
using System.Linq;
using System.Windows.Threading;
using HabitTracker.Data;
using HabitTracker.Models;

namespace HabitTracker.Services
{
    /// <summary>
    /// Сервис локальных напоминаний о невыполненных привычках.
    /// Работает на DispatcherTimer: проверяет время и показывает уведомление,
    /// если включены напоминания и прошла их время.
    /// </summary>
    public class ReminderService
    {
        private readonly DispatcherTimer _timer;
        private DateTime _lastReminderDate = DateTime.MinValue; // Чтобы не спамить дважды за день
        private int _reminderHour = 20; // Время напоминания по умолчанию — 20:00

        public event Action<string>? RemindersRequested;

        public ReminderService()
        {
            _timer = new DispatcherTimer
            {
                Interval = TimeSpan.FromMinutes(1)
            };
            _timer.Tick += Timer_Tick;
            _timer.Start();
        }

        /// <summary>
        /// Устанавливает время ежедневного напоминания (час 0-23).
        /// </summary>
        public void SetReminderHour(int hour)
        {
            _reminderHour = Math.Clamp(hour, 0, 23);
        }

        /// <summary>
        /// Останавливает таймер напоминаний (при выходе из аккаунта).
        /// </summary>
        public void Stop()
        {
            _timer.Stop();
            _lastReminderDate = DateTime.MinValue; // сбрасываем, чтобы при следующем входе напомнило снова
        }

        /// <summary>
        /// Запускает таймер напоминаний (вызывается при открытии главного окна —
        /// сервис синглтон, поэтому после выхода его нужно запускать заново).
        /// </summary>
        public void Start()
        {
            _timer.Start();
        }

        /// <summary>
        /// Проверяет время: если наступил час напоминания и напоминание ещё не
        /// показывалось сегодня — собирает список невыполненных привычек и отправляет уведомление.
        /// </summary>
        private void Timer_Tick(object? sender, EventArgs e)
        {
            var now = DateTime.Now;

            // Срабатываем ровно один раз в день, когда настал час напоминания
            if (now.Hour < _reminderHour) return;
            if (_lastReminderDate.Date == now.Date) return;

            _lastReminderDate = now.Date;

            using var context = new AppDbContext();
            var currentUserId = AppState.CurrentUser?.UserId ?? 0;
            var user = context.Users.FirstOrDefault(u => u.UserId == currentUserId);

            // Проверяем, включены ли напоминания в настройках пользователя
            var settings = context.UserSettings.FirstOrDefault(s => s.UserId == currentUserId);
            if (settings?.NotificationsEnabled == false) return;
            if (user == null) return;

            var today = now.Date;
            var activeHabits = context.Habits.Where(h => h.UserId == user.UserId && h.StatusId == 1).ToList();
            var loggedToday = context.HabitLogs
                .Where(l => l.LogDate == today)
                .Select(l => l.HabitId)
                .ToList();

            // Невыполненные активные привычки
            var pending = activeHabits.Where(h => !loggedToday.Contains(h.HabitId)).ToList();

            if (pending.Count > 0)
            {
                var message = "Сегодня ещё не отмечены привычки:\n\n" +
                    string.Join("\n", pending.Select(h => "• " + h.Name));
                RemindersRequested?.Invoke(message);
            }
        }
    }
}