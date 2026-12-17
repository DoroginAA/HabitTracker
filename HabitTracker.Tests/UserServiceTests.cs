using HabitTracker.Data;
using HabitTracker.Models;
using HabitTracker.Services;
using Microsoft.VisualStudio.TestTools.UnitTesting;

namespace HabitTracker.Tests
{
    /// <summary>
    /// Тесты сервиса пользователей: регистрация, вход, настройки.
    /// Контекст подменяется на тестовую базу PostgreSQL habit_tracker_test,
    /// чтобы тесты не трогали боевую базу приложения.
    /// </summary>
    [TestClass]
    public class UserServiceTests : IDisposable
    {
        private readonly UserService _userService = new();
        private const string TestConnectionString =
            "Host=localhost;Port=12345;Database=habit_tracker_test;Username=postgres;Password=postgres";

        public UserServiceTests()
        {
            // Все тесты работают в тестовой базе — переключая строку подключения
            AppDbContext.ConnectionString = TestConnectionString;

            // Сервис создаёт контекст сам, поэтому схему базы создаём здесь же.
            // EnsureCreated создаст все таблицы, если базы ещё нет.
            using (var context = new AppDbContext())
            {
                context.Database.EnsureCreated();
            }

            // Чистим данные перед каждым тестом — так тесты не зависят друг от друга
            using (var context = new AppDbContext())
            {
                context.Users.RemoveRange(context.Users);
                context.UserSettings.RemoveRange(context.UserSettings);
                context.SaveChanges();
            }
        }

        public void Dispose()
        {
            // После каждого теста тоже чистим — не засоряем выходную папку
            using (var context = new AppDbContext())
            {
                context.Users.RemoveRange(context.Users);
                context.UserSettings.RemoveRange(context.UserSettings);
                context.SaveChanges();
            }
        }

        [TestMethod]
        public void Register_NewUser_ReturnsTrue()
        {
            var success = _userService.Register("Андрей", "andrey@test.ru", "pass123", out var user);
            Assert.IsTrue(success);
            Assert.IsNotNull(user);
            Assert.IsTrue(user!.UserId > 0);
            Assert.AreEqual("andrey@test.ru", user.Email);
        }

        [TestMethod]
        public void Register_DuplicateEmail_ReturnsFalse()
        {
            _userService.Register("Андрей", "dup@test.ru", "pass123", out _);
            var success = _userService.Register("Другой", "dup@test.ru", "other", out var user);
            Assert.IsFalse(success);
            Assert.IsNull(user);
        }

        [TestMethod]
        public void Register_CreatesDefaultSettings()
        {
            _userService.Register("Андрей", "settings@test.ru", "pass123", out var user);
            var settings = _userService.GetSettings(user!.UserId);
            Assert.IsNotNull(settings);
            Assert.AreEqual("Light", settings.Theme);
            Assert.IsTrue(settings.NotificationsEnabled == true);
        }

        [TestMethod]
        public void Login_CorrectCredentials_ReturnsUser()
        {
            _userService.Register("Андрей", "login@test.ru", "pass123", out _);
            var user = _userService.Login("login@test.ru", "pass123");
            Assert.IsNotNull(user);
            Assert.AreEqual("login@test.ru", user!.Email);
            Assert.IsNotNull(user.LastLoginAt);
        }

        [TestMethod]
        public void Login_WrongPassword_ReturnsNull()
        {
            _userService.Register("Андрей", "wrong@test.ru", "pass123", out _);
            var user = _userService.Login("wrong@test.ru", "неверный");
            Assert.IsNull(user);
        }

        [TestMethod]
        public void Login_UnknownEmail_ReturnsNull()
        {
            var user = _userService.Login("ghost@test.ru", "pass123");
            Assert.IsNull(user);
        }

        [TestMethod]
        public void SaveSettings_UpdatesStoredValues()
        {
            _userService.Register("Андрей", "save@test.ru", "pass123", out var user);

            var settings = _userService.GetSettings(user!.UserId);
            settings.Theme = "dark";
            settings.NotificationsEnabled = false;
            _userService.SaveSettings(settings);

            // Перечитываем из базы — изменение должно сохраниться
            var reloaded = _userService.GetSettings(user.UserId);
            Assert.AreEqual("dark", reloaded.Theme);
            Assert.IsFalse(reloaded.NotificationsEnabled == true);
        }
    }
}