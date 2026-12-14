using System.Windows;
using System.Windows.Media;

namespace HabitTracker.Helpers
{
    /// <summary>
    /// Переключение светлой/тёмной темы.
    /// В разметке цвета берутся через DynamicResource, а этот класс
    /// подменяет нужные ресурсы приложения при смене темы.
    /// </summary>
    public static class ThemeManager
    {
        /// <summary>Применить тему: dark = true, light = false.</summary>
        public static void Apply(bool dark)
        {
            if (Application.Current == null) return;

            var resources = Application.Current.Resources;
            resources["SurfaceBrush"] = new SolidColorBrush(
                dark ? Color.FromRgb(0x2B, 0x2B, 0x33) : Colors.White);
            resources["WindowBgBrush"] = new SolidColorBrush(
                dark ? Color.FromRgb(0x1E, 0x1E, 0x24) : Color.FromRgb(0xF4, 0xF5, 0xF7));
            resources["TextBrush"] = new SolidColorBrush(
                dark ? Color.FromRgb(0xEE, 0xEE, 0xEE) : Color.FromRgb(0x22, 0x22, 0x22));
            resources["MutedBrush"] = new SolidColorBrush(
                dark ? Color.FromRgb(0xAA, 0xAA, 0xAA) : Colors.Gray);
        }
    }
}