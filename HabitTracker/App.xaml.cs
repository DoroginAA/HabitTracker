using HabitTracker.Data;
using HabitTracker.Facades;
using HabitTracker.Factories;
using HabitTracker.Models;
using HabitTracker.Repositories;
using HabitTracker.Services;
using HabitTracker.ViewModels;
using HabitTracker.Views;
using Microsoft.Extensions.DependencyInjection;
using System;
using System.Linq;
using System.Windows;

namespace HabitTracker
{
    public partial class App : Application
    {
        // Контейнер внедрения зависимостей: заполняется в OnStartup до создания любого окна
        public static ServiceProvider ServiceProvider { get; private set; } = null!;

        protected override void OnStartup(StartupEventArgs e)
        {
            base.OnStartup(e);

            // Инициализация базы данных и справочников
            if (!InitializeDatabase())
            {
                Shutdown();
                return;
            }

            // Настройка внедрения зависимостей
            var serviceCollection = new ServiceCollection();
            serviceCollection.AddTransient<IHabitRepository, HabitRepository>();
            serviceCollection.AddTransient<IHabitFactory, HabitFactory>();
            serviceCollection.AddTransient<HabitService>();
            serviceCollection.AddTransient<UserService>();
            serviceCollection.AddTransient<CategoryService>();
            serviceCollection.AddTransient<HabitLogService>();
            serviceCollection.AddTransient<ExportService>();
            serviceCollection.AddSingleton<ReminderService>();
            serviceCollection.AddSingleton<AppFacade>();
            serviceCollection.AddTransient<LoginViewModel>();
            serviceCollection.AddTransient<MainViewModel>();
            serviceCollection.AddTransient<AddHabitViewModel>();
            serviceCollection.AddTransient<ManageCategoriesViewModel>();

            ServiceProvider = serviceCollection.BuildServiceProvider();

            // Показываем окно входа (StartupUri убран, окно создаём сами)
            ShowLoginWindow();
        }

        /// <summary>
        /// Создаёт и инициализирует окно входа.
        /// </summary>
        public static void ShowLoginWindow()
        {
            var window = new LoginWindow();
            window.Show();
        }

        /// <summary>
        /// Открыть главное окно после успешного входа.
        /// </summary>
        public static void OpenMainWindow(User user)
        {
            // Сохраняем пользователя в глобальное состояние
            AppState.CurrentUser = user;

            var window = new MainWindow();
            window.Show();

            // Закрываем все окна входа
            foreach (var win in Current.Windows.OfType<LoginWindow>())
            {
                win.Close();
            }
        }

        /// <summary>
        /// Выход: закрыть главное окно и показать вход.
        /// </summary>
        public static void Logout()
        {
            foreach (var win in Current.Windows.OfType<MainWindow>().ToList())
            {
                win.Close();
            }

            ShowLoginWindow();
        }

        /// <summary>
        /// Инициализирует БД: создаёт файл при первом запуске,
        /// заполняет справочники и добавляет таблицу HABIT_LOG, если её нет.
        /// </summary>
        private static bool InitializeDatabase()
        {
            try
            {
                using (var context = new AppDbContext())
                {
                    if (context.Database.EnsureCreated())
                    {
                        context.HabitTypes.AddRange(
                            new HabitType { Code = "GOOD", Name = "Полезная" },
                            new HabitType { Code = "BAD", Name = "Вредная" }
                        );
                        context.HabitStatuses.AddRange(
                            new HabitStatus { Code = "ACTIVE", Name = "Активная" },
                            new HabitStatus { Code = "ARCHIVED", Name = "В архиве" }
                        );
                        context.FrequencyTypes.AddRange(
                            new FrequencyType { Code = "DAILY", Name = "Ежедневно" },
                            new FrequencyType { Code = "WEEKLY", Name = "Еженедельно" }
                        );
                        context.SaveChanges();
                    }
                }

                return true;
            }
            catch (Exception ex)
            {
                MessageBox.Show($"Ошибка инициализации БД:\n{ex.Message}", "Критическая ошибка");
                return false;
            }
        }

    }
}