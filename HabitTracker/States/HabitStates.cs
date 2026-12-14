using HabitTracker.Models;

namespace HabitTracker.States
{
    /// <summary>
    /// Интерфейс состояния привычки (паттерн Состояние).
    /// Определяет, как привычка реагирует на переключение статуса.
    /// </summary>
    public interface IHabitState
    {
        /// <summary>Идентификатор состояния (совпадает со StatusId в БД).</summary>
        int StatusId { get; }

        /// <summary>Название состояния для отображения в интерфейсе.</summary>
        string Name { get; }

        /// <summary>Переключить состояние привычки (активная ↔ архив).</summary>
        void Toggle(Habit habit, HabitStateContext context);
    }

    /// <summary>
    /// Активная привычка — при переключении уходит в архив.
    /// </summary>
    public class ActiveHabitState : IHabitState
    {
        // Единый экземпляр состояния, чтобы не создавать его заново
        public static readonly ActiveHabitState Instance = new();

        public int StatusId => 1; // 1 = Активна
        public string Name => "Активная";

        public void Toggle(Habit habit, HabitStateContext context)
        {
            habit.StatusId = 2; // Переводим в архив
            context.Current = ArchivedHabitState.Instance;
        }
    }

    /// <summary>
    /// Привычка в архиве — при переключении возвращается в активные.
    /// </summary>
    public class ArchivedHabitState : IHabitState
    {
        // Единый экземпляр состояния
        public static readonly ArchivedHabitState Instance = new();

        public int StatusId => 2; // 2 = В архиве
        public string Name => "В архиве";

        public void Toggle(Habit habit, HabitStateContext context)
        {
            habit.StatusId = 1; // Возвращаем в активные
            context.Current = ActiveHabitState.Instance;
        }
    }

    /// <summary>
    /// Контекст состояния привычки (паттерн Состояние).
    /// Хранит текущее состояние и делегирует ему переключение.
    /// </summary>
    public class HabitStateContext
    {
        public IHabitState Current { get; set; }

        public HabitStateContext()
        {
            // По умолчанию привычка активна
            Current = ActiveHabitState.Instance;
        }

        /// <summary>
        /// Переключает статус привычки через текущее состояние.
        /// </summary>
        public void Toggle(Habit habit)
        {
            Current.Toggle(habit, this);
        }
    }
}