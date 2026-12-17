using Microsoft.EntityFrameworkCore;
using HabitTracker.Models;

namespace HabitTracker.Data
{
    /// <summary>
    /// Контекст базы данных (EF Core + PostgreSQL).
    /// </summary>
    public class AppDbContext : DbContext
    {
        /// <summary>
        /// Строка подключения к PostgreSQL. Приложение работает в боевой базе,
        /// тесты подменяют её на habit_tracker_test.
        /// </summary>
        public static string ConnectionString { get; set; } =
            "Host=localhost;Port=12345;Database=habit_tracker;Username=postgres;Password=postgres";
        public DbSet<User> Users { get; set; }
        public DbSet<Habit> Habits { get; set; }
        public DbSet<UserSetting> UserSettings { get; set; }
        public DbSet<Category> Categories { get; set; }
        public DbSet<HabitType> HabitTypes { get; set; }
        public DbSet<HabitStatus> HabitStatuses { get; set; }
        public DbSet<FrequencyType> FrequencyTypes { get; set; }
        public DbSet<HabitLog> HabitLogs { get; set; }

        // Конструктор по умолчанию — используется приложением
        public AppDbContext()
        {
        }

        // Конструктор для передачи внешних настроек (используется в тестах)
        public AppDbContext(DbContextOptions<AppDbContext> options) : base(options)
        {
        }

        /// <summary>
        /// PostgreSQL хранит все DateTime как timestamp without time zone —
        /// иначе Npgsql требует от локального времени приведения к UTC и роняет SaveChanges.
        /// </summary>
        protected override void OnModelCreating(ModelBuilder modelBuilder)
        {
            foreach (var entityType in modelBuilder.Model.GetEntityTypes())
            {
                foreach (var property in entityType.GetProperties())
                {
                    if (property.ClrType == typeof(DateTime) || property.ClrType == typeof(DateTime?))
                    {
                        property.SetColumnType("timestamp without time zone");
                    }
                }
            }
        }

        protected override void OnConfiguring(DbContextOptionsBuilder optionsBuilder)
        {
            if (!optionsBuilder.IsConfigured)
            {
                optionsBuilder.UseNpgsql(ConnectionString);
            }
        }
    }
}