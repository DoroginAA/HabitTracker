using HabitTracker.Data;
using HabitTracker.Helpers;
using HabitTracker.Models;
using System;
using System.Collections.Generic;
using System.Linq;
using System.Text;
using System.Threading.Tasks;

namespace HabitTracker.Services
{
    /// <summary>
    /// Сервис пользователей: регистрация, вход и работа с настройками.
    /// </summary>
    public class UserService
    {
        /// <summary>
        /// Проверка логина и пароля. При успехе обновляет время последнего входа.
        /// </summary>
        public User? Login(string email, string password)
        {
            using var context = new AppDbContext();
            var user = context.Users.FirstOrDefault(u => u.Email == email);

            if (user != null && user.PasswordHash == PasswordHasher.Hash(password))
            {
                user.IsActive = true;
                user.LastLoginAt = DateTime.Now;
                context.SaveChanges();
                return user;
            }
            return null;
        }

        /// <summary>
        /// Регистрация нового пользователя. Возвращает false, если email уже занят.
        /// </summary>
        public bool Register(string username, string email, string password, out User? newUser)
        {
            newUser = null;
            using var context = new AppDbContext();

            if (context.Users.Any(u => u.Email == email)) return false;

            newUser = new User { Username = username, Email = email, PasswordHash = PasswordHasher.Hash(password), CreatedAt = DateTime.Now };
            context.Users.Add(newUser);
            context.SaveChanges();

            // Создаём настройки по умолчанию для нового пользователя
            context.UserSettings.Add(new UserSetting { UserId = newUser.UserId, Theme = "Light", NotificationsEnabled = true });
            context.SaveChanges();

            return true;
        }

        /// <summary>
        /// Возвращает настройки пользователя (создаёт, если их нет).
        /// </summary>
        public UserSetting GetSettings(long userId)
        {
            using var context = new AppDbContext();
            var settings = context.UserSettings.FirstOrDefault(s => s.UserId == userId);

            if (settings == null)
            {
                settings = new UserSetting { UserId = userId, Theme = "Light", NotificationsEnabled = true };
                context.UserSettings.Add(settings);
                context.SaveChanges();
            }
            return settings;
        }

        /// <summary>
        /// Сохраняет изменения настроек пользователя.
        /// </summary>
        public void SaveSettings(UserSetting settings)
        {
            using var context = new AppDbContext();
            context.UserSettings.Update(settings);
            context.SaveChanges();
        }
    }
}