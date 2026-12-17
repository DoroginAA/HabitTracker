using System;
using System.Globalization;
using System.Windows;
using System.Windows.Data;

namespace HabitTracker.Helpers
{
    /// <summary>
    /// Конвертер для переключения разделов главного окна:
    /// панель видна, только если номер вкладки (ConverterParameter)
    /// совпадает с SelectedTabIndex из модели представления.
    /// Заменяет TabControl — навигация идёт только через сайдбар.
    /// </summary>
    public class TabIndexToVisibilityConverter : IValueConverter
    {
        public object Convert(object value, Type targetType, object parameter, CultureInfo culture)
        {
            // SelectedTabIndex из привязки; parameter — номер панели ("0".."5")
            var current = value is int index ? index : -1;
            var target = parameter is string s && int.TryParse(s, out var n) ? n : -1;
            return current == target ? Visibility.Visible : Visibility.Collapsed;
        }

        public object ConvertBack(object value, Type targetType, object parameter, CultureInfo culture)
            => throw new NotSupportedException();
    }
}