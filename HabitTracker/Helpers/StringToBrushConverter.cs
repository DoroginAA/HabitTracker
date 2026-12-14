using System;
using System.Globalization;
using System.Windows.Data;
using System.Windows.Media;

namespace HabitTracker.Helpers
{
    /// <summary>
    /// Конвертер цвета категории: хранится в БД строкой (hex вида #28a745),
    /// а в интерфейсе нужен Brush. Пустое значение даём прозрачным.
    /// </summary>
    public class StringToBrushConverter : IValueConverter
    {
        public object Convert(object value, Type targetType, object parameter, CultureInfo culture)
        {
            var hex = value as string;
            if (string.IsNullOrWhiteSpace(hex)) return Brushes.Transparent;

            try
            {
                return new SolidColorBrush((Color)ColorConverter.ConvertFromString(hex));
            }
            catch
            {
                // Нераспознанный цвет не должен ронять интерфейс
                return Brushes.Transparent;
            }
        }

        public object ConvertBack(object value, Type targetType, object parameter, CultureInfo culture)
            => throw new NotSupportedException();
    }
}